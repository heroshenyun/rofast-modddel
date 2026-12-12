package com.rofast.boot.modddels.ws.support;

import com.rofast.boot.common.anno.Comment;
import lombok.Data;

@Comment("Rofast WebSocket 协议帧")
@Data
public class RofastWsFrame {

    @Comment("内容类型")
    private RofastWsCtnType contentType;

    @Comment("Body 体字符数")
    private int bodyLength;

    @Comment("事件路由，如 web-index-message.send")
    private String event;

    @Comment("消息类型：ask/answer/notice/ping/pong")
    private String type;

    @Comment("消息ID")
    private String msgId;

    @Comment("结束标记")
    private RofastWsEndFlag endFlag;

    @Comment("消息体内容（文本）")
    private String body;

    @Comment("消息体内容（二进制，contentType=binary 时使用）")
    private byte[] binaryBody;

    public RofastWsFrame() {
        this.endFlag = RofastWsEndFlag.end;
    }

    public boolean isEnd() {
        return this.endFlag == null || RofastWsEndFlag.end.equals(this.endFlag);
    }

    public void setEnd(boolean end) {
        this.endFlag = end ? RofastWsEndFlag.end : RofastWsEndFlag.pending;
    }
}
