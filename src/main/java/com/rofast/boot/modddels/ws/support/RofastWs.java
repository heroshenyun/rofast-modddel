package com.rofast.boot.modddels.ws.support;

import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.tools.Tools;
import lombok.extern.log4j.Log4j2;

import java.nio.charset.StandardCharsets;

/**
 * Rofast WebSocket 自定义协议编解码工具
 * 协议格式：
 * rofast-ws &lt;content-type&gt; &lt;body-length&gt;\n
 * &lt;type&gt; &lt;msgId&gt; [pending|end]\n
 * &lt;event&gt;\n
 * &lt;body&gt;
 * content-type: json / string / binary / none
 * body-length: body 体的字符数（binary 时为字节数）
 * 第三行第三个字段: pending(默认) 或 end(最后一条)
 *
 * 二进制帧格式：
 * 头部为文本（3 行 \n 分隔），body 为原始二进制数据
 * rofast-ws binary <byte-length>\n
 * <type> <msgId> [pending|end]\n
 * <event>\n
 * <binary body>
 */
@Log4j2
public class RofastWs {

    private static final String PROTOCOL_PREFIX = "rofast-ws";
    private static final char LINE_SEP = '\n';

    /**
     * 编码：将 Frame 对象序列化为 Rofast WS 协议文本
     */
    public static String encode(RofastWsFrame frame) {
        if (frame == null) {
            throw new BusinessException("Frame 不能为 null");
        }
        if (Tools.anyEmpty(frame.getContentType(), frame.getType(), frame.getMsgId())) {
            throw new BusinessException(ModddelError.PARAM_INVALID, "contentType, type, msgId 不能为空");
        }

        StringBuilder sb = new StringBuilder();

        // 第一行：协议声明
        int bodyLength = frame.getBody() != null ? frame.getBody().length() : 0;
        sb.append(PROTOCOL_PREFIX).append(" ")
                .append(frame.getContentType()).append(" ")
                .append(bodyLength).append(LINE_SEP);

        // 第二行：type msgId [pending|end]
        boolean isPingPong = Tools.eq(frame.getType(), RofastWsMsgType.ping, RofastWsMsgType.pong);
        sb.append(frame.getType()).append(" ")
                .append(frame.getMsgId()).append(" ")
                .append(frame.getEndFlag() != null ? frame.getEndFlag().toString() : RofastWsEndFlag.pending.toString());


        // ping/pong 直接结束，不需要 event 和 body
        if (isPingPong) {
            return sb.toString();
        }
        sb.append(LINE_SEP);
        // 校验 event：非 ping/pong 必须有 event
        if (Tools.isEmpty(frame.getEvent())) {
            throw new BusinessException(ModddelError.PARAM_INVALID, frame.getType() + " 类型必须有 event 字段");
        }

        // 第三行：event
        sb.append(frame.getEvent()).append(LINE_SEP);

        // 第四行开始：body
        if (frame.getBody() != null && !frame.getBody().isEmpty()) {
            sb.append(frame.getBody());
        }

        return sb.toString();
    }

    /**
     * 解码：将原始文本解析为 Frame 对象
     */
    public static RofastWsFrame decode(String rawText) {
        if (rawText == null || rawText.isEmpty()) {
            throw new BusinessException("Rofast WS 协议文本不能为空");
        }

        try {
            String[] lines = splitLines(rawText);
            if (lines.length < 2) {
                throw new BusinessException("Rofast WS 协议格式错误：至少需要 2 行（协议头 + 控制行），实际 " + lines.length + " 行");
            }

            RofastWsFrame frame = new RofastWsFrame();

            // 第一行：rofast-ws <contentType> <bodyLength>
            String[] headerParts = lines[0].split(" ");
            if (headerParts.length != 3 || !PROTOCOL_PREFIX.equals(headerParts[0])) {
                throw new BusinessException("Rofast WS 协议头格式错误，应为 'rofast-ws <contentType> <bodyLength>'，实际: " + lines[0]);
            }
            frame.setContentType(RofastWsCtnType.valueOf(headerParts[1]));
            int declaredBodyLength = Integer.parseInt(headerParts[2]);
            frame.setBodyLength(declaredBodyLength);

            // 第二行：type msgId [pending|end]
            String[] controlParts = lines[1].split(" ");
            if (controlParts.length < 2 || controlParts.length > 3) {
                throw new BusinessException("Rofast WS 控制行格式错误，应为 '<type> <msgId> [pending|end]'，实际: " + lines[1]);
            }
            frame.setType(controlParts[0]);
            frame.setMsgId(controlParts[1]);
            frame.setEndFlag(controlParts.length == 3 ? RofastWsEndFlag.valueOf(controlParts[2]) : RofastWsEndFlag.end);

            // 提前判断：ping/pong 直接返回，不需要读后面的 event 和 body
            boolean isPingPong = Tools.eq(frame.getType(), RofastWsMsgType.ping, RofastWsMsgType.pong);
            if (isPingPong) {
                if (declaredBodyLength != 0) {
                    log.warn("Rofast WS ping/pong 不应有 body，但声明长度={}", declaredBodyLength);
                }
                frame.setEvent("");
                frame.setBody("");
                return frame;
            }

            // 非 ping/pong：至少需要 3 行（协议头 + 控制行 + event）
            if (lines.length < 3) {
                throw new BusinessException("Rofast WS 协议格式错误：" + frame.getType() + " 类型至少需要 3 行，实际 " + lines.length + " 行");
            }

            // 第三行：event（非 ping/pong 必须有）
            frame.setEvent(lines[2]);
            if (Tools.isEmpty(frame.getEvent())) {
                throw new BusinessException("Rofast WS 协议错误：" + frame.getType() + " 类型必须有 event 字段");
            }

            // 第四行开始：body（可能跨多行）
            String body = "";
            if (lines.length > 3) {
                StringBuilder bodyBuilder = new StringBuilder();
                for (int i = 3; i < lines.length; i++) {
                    if (i > 3) {
                        bodyBuilder.append(LINE_SEP);
                    }
                    bodyBuilder.append(lines[i]);
                }
                body = bodyBuilder.toString();
            }
            frame.setBody(body);

            // 校验 body 长度
            if (body.length() != declaredBodyLength) {
                log.warn("Rofast WS body 长度不匹配: 声明={}, 实际={}, msgId={}, type={}",
                        declaredBodyLength, body.length(), frame.getMsgId(), frame.getType());
                throw new BusinessException("Rofast WS 协议错误：body 长度不匹配，声明=" + declaredBodyLength + ", 实际=" + body.length());
            }

            return frame;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ModddelError.NOT_IMPLEMENTED, "Rofast WS 协议解析失败: " + e.getMessage());
        }
    }

    /**
     * 解码二进制帧：头部为文本协议（3 行 \n 分隔），body 为原始二进制数据
     */
    public static RofastWsFrame decodeBinary(byte[] data) {
        if (data == null || data.length == 0) {
            throw new BusinessException("Rofast WS 二进制帧不能为空");
        }

        try {
            // 找到第 3 个 \n 的位置，拆分文本头和二进制体
            int newlineCount = 0;
            int thirdNewlinePos = -1;
            for (int i = 0; i < data.length; i++) {
                if (data[i] == '\n') {
                    newlineCount++;
                    if (newlineCount == 3) {
                        thirdNewlinePos = i;
                        break;
                    }
                }
            }

            if (thirdNewlinePos < 0) {
                throw new BusinessException("Rofast WS 二进制帧格式错误：找不到 3 个 \\n 分隔的协议头");
            }

            // 解析文本头
            String headerText = new String(data, 0, thirdNewlinePos, StandardCharsets.UTF_8);
            String[] headerLines = headerText.split("\n", -1);
            if (headerLines.length != 3) {
                throw new BusinessException("Rofast WS 二进制帧协议头应为 3 行，实际 " + headerLines.length + " 行");
            }

            // 提取二进制体
            byte[] binaryBody = new byte[data.length - thirdNewlinePos - 1];
            System.arraycopy(data, thirdNewlinePos + 1, binaryBody, 0, binaryBody.length);

            RofastWsFrame frame = new RofastWsFrame();

            // 第一行：rofast-ws <contentType> <bodyLength>
            String[] headerParts = headerLines[0].split(" ");
            if (headerParts.length != 3 || !PROTOCOL_PREFIX.equals(headerParts[0])) {
                throw new BusinessException("Rofast WS 协议头格式错误，实际: " + headerLines[0]);
            }
            frame.setContentType(RofastWsCtnType.valueOf(headerParts[1]));
            int declaredBodyLength = Integer.parseInt(headerParts[2]);
            frame.setBodyLength(declaredBodyLength);

            // 第二行：type msgId [pending|end]
            String[] controlParts = headerLines[1].split(" ");
            if (controlParts.length < 2 || controlParts.length > 3) {
                throw new BusinessException("Rofast WS 控制行格式错误，实际: " + headerLines[1]);
            }
            frame.setType(controlParts[0]);
            frame.setMsgId(controlParts[1]);
            frame.setEndFlag(controlParts.length == 3 ? RofastWsEndFlag.valueOf(controlParts[2]) : RofastWsEndFlag.end);

            // 第三行：event
            frame.setEvent(headerLines[2]);
            if (Tools.isEmpty(frame.getEvent())) {
                throw new BusinessException("Rofast WS 二进制帧必须有 event 字段");
            }

            // 设置二进制 body
            frame.setBinaryBody(binaryBody);

            // 校验 body 长度
            if (binaryBody.length != declaredBodyLength) {
                log.warn("Rofast WS binary body 长度不匹配: 声明={}, 实际={}, msgId={}, event={}",
                        declaredBodyLength, binaryBody.length, frame.getMsgId(), frame.getEvent());
                throw new BusinessException("Rofast WS 协议错误：binary body 长度不匹配，声明=" + declaredBodyLength + ", 实际=" + binaryBody.length);
            }

            return frame;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ModddelError.NOT_IMPLEMENTED, "Rofast WS 二进制帧解析失败: " + e.getMessage());
        }
    }

    /**
     * 编码二进制帧：文本头 + 二进制体，返回 byte[]
     */
    public static byte[] encodeBinary(RofastWsFrame frame) {
        if (frame == null) {
            throw new BusinessException("Frame 不能为 null");
        }
        if (Tools.anyEmpty(frame.getContentType(), frame.getType(), frame.getMsgId())) {
            throw new BusinessException(ModddelError.PARAM_INVALID, "contentType, type, msgId 不能为空");
        }
        if (Tools.isEmpty(frame.getEvent())) {
            throw new BusinessException(ModddelError.PARAM_INVALID, "二进制帧必须有 event 字段");
        }

        byte[] binaryBody = frame.getBinaryBody();
        int bodyLength = binaryBody != null ? binaryBody.length : 0;

        // 构建文本头
        String header = PROTOCOL_PREFIX + " " + frame.getContentType() + " " + bodyLength + "\n"
                + frame.getType() + " " + frame.getMsgId() + " " + (frame.getEndFlag() != null ? frame.getEndFlag() : RofastWsEndFlag.pending) + "\n"
                + frame.getEvent() + "\n";

        byte[] headerBytes = header.getBytes(StandardCharsets.UTF_8);

        // 拼接：头部 + 二进制体
        byte[] result = new byte[headerBytes.length + bodyLength];
        System.arraycopy(headerBytes, 0, result, 0, headerBytes.length);
        if (binaryBody != null) {
            System.arraycopy(binaryBody, 0, result, headerBytes.length, bodyLength);
        }
        return result;
    }

    /**
     * 便捷方法：创建二进制类型的 ask 帧
     */
    public static RofastWsFrame createAskBinary(String event, String msgId, byte[] binaryBody) {
        RofastWsFrame frame = new RofastWsFrame();
        frame.setContentType(RofastWsCtnType.binary);
        frame.setEvent(event);
        frame.setType(RofastWsMsgType.ask.name());
        frame.setMsgId(msgId);
        frame.setEndFlag(RofastWsEndFlag.pending);
        frame.setBinaryBody(binaryBody);
        frame.setBodyLength(binaryBody != null ? binaryBody.length : 0);
        return frame;
    }

    /**
     * 便捷方法：创建二进制类型的 answer 帧
     */
    public static RofastWsFrame createAnswerBinary(String event, String msgId, byte[] binaryBody, boolean end) {
        RofastWsFrame frame = new RofastWsFrame();
        frame.setContentType(RofastWsCtnType.binary);
        frame.setEvent(event);
        frame.setType(RofastWsMsgType.answer.name());
        frame.setMsgId(msgId);
        frame.setEndFlag(end ? RofastWsEndFlag.end : RofastWsEndFlag.pending);
        frame.setBinaryBody(binaryBody);
        frame.setBodyLength(binaryBody != null ? binaryBody.length : 0);
        return frame;
    }

    /**
     * 按 \n 分割文本，保留空行
     */
    private static String[] splitLines(String text) {
        return text.split("\n", -1);
    }

    /**
     * 便捷方法：创建 JSON 类型的 ask 帧
     */
    public static RofastWsFrame createAskJson(String event, String msgId, String jsonBody) {
        RofastWsFrame frame = new RofastWsFrame();
        frame.setContentType(RofastWsCtnType.json);
        frame.setEvent(event);
        frame.setType(RofastWsMsgType.ask.name());
        frame.setMsgId(msgId);
        frame.setEndFlag(RofastWsEndFlag.pending);
        frame.setBody(jsonBody != null ? jsonBody : "");
        return frame;
    }

    /**
     * 便捷方法：创建 JSON 类型的 answer 帧
     */
    public static RofastWsFrame createAnswerJson(String event, String msgId, String jsonBody, boolean end) {
        RofastWsFrame frame = new RofastWsFrame();
        frame.setContentType(RofastWsCtnType.json);
        frame.setEvent(event);
        frame.setType(RofastWsMsgType.answer.name());
        frame.setMsgId(msgId);
        frame.setEndFlag(end ? RofastWsEndFlag.end : RofastWsEndFlag.pending);
        frame.setBody(jsonBody != null ? jsonBody : "");
        return frame;
    }

    /**
     * 便捷方法：创建 JSON 类型的 notice 帧
     */
    public static RofastWsFrame createNoticeJson(String event, String jsonBody) {
        RofastWsFrame frame = new RofastWsFrame();
        frame.setContentType(RofastWsCtnType.json);
        frame.setEvent(event);
        frame.setType(RofastWsMsgType.notice.name());
        frame.setMsgId("srv_" + System.nanoTime());
        frame.setEndFlag(RofastWsEndFlag.end);
        frame.setBody(jsonBody != null ? jsonBody : "");
        return frame;
    }

    /**
     * 便捷方法：创建二进制类型的 notice 帧
     */
    public static RofastWsFrame createNoticeBinary(String event, byte[] binaryBody) {
        return createNoticeBinary(event, "srv_" + System.nanoTime(), binaryBody, true);
    }

    /**
     * 便捷方法：创建二进制类型的 notice 帧（流式，可指定 msgId 和 endFlag）
     */
    public static RofastWsFrame createNoticeBinary(String event, String msgId, byte[] binaryBody, boolean end) {
        RofastWsFrame frame = new RofastWsFrame();
        frame.setContentType(RofastWsCtnType.binary);
        frame.setEvent(event);
        frame.setType(RofastWsMsgType.notice.name());
        frame.setMsgId(msgId);
        frame.setEndFlag(end ? RofastWsEndFlag.end : RofastWsEndFlag.pending);
        frame.setBinaryBody(binaryBody);
        frame.setBodyLength(binaryBody != null ? binaryBody.length : 0);
        return frame;
    }

    /**
     * 便捷方法：创建 ping 帧
     */
    public static RofastWsFrame createPing(String msgId) {
        RofastWsFrame frame = new RofastWsFrame();
        frame.setContentType(RofastWsCtnType.none);
        frame.setEvent("");
        frame.setType(RofastWsMsgType.ping.name());
        frame.setMsgId(msgId);
        frame.setEndFlag(RofastWsEndFlag.end);
        frame.setBody("");
        return frame;
    }

    /**
     * 便捷方法：创建 pong 帧
     */
    public static RofastWsFrame createPong(String msgId) {
        RofastWsFrame frame = new RofastWsFrame();
        frame.setContentType(RofastWsCtnType.none);
        frame.setEvent("");
        frame.setType(RofastWsMsgType.pong.name());
        frame.setMsgId(msgId);
        frame.setEndFlag(RofastWsEndFlag.end);
        frame.setBody("");
        return frame;
    }
}