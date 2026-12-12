package com.rofast.boot.tools;

import com.rofast.boot.common.exceptions.BusinessException;
import lombok.extern.log4j.Log4j2;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;


@Log4j2
public class SignAuthTools {

    private static final String ALGORITHM = "HmacSHA256";

    public static String hmacSha256(String data, String key)
            throws NoSuchAlgorithmException, InvalidKeyException {
        // 创建密钥对象
        SecretKeySpec secretKey = new SecretKeySpec(
                key.getBytes(StandardCharsets.UTF_8),
                ALGORITHM
        );
        // 初始化Mac实例
        Mac mac = Mac.getInstance(ALGORITHM);
        mac.init(secretKey);
        // 计算HMAC并转为十六进制
        byte[] hmacBytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return bytesToHex(hmacBytes);
    }



    // 字节数组转十六进制字符串
    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }


    /**
     * Generate token.
     *
     * @param originStr The original string before encryption.
     * @return The generated token.
     */
    public static String genToken(String originStr, String secret) {
//        return DigestUtils.md5DigestAsHex(originStr.getBytes());
        try {
            var sign =  hmacSha256(originStr, secret);
            log.info("originStr:{}, sign:{}", originStr, sign);
            return sign;
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            log.error(e);
            throw new BusinessException("密钥验证失败#5");
        }
    }


    public static Boolean auth(String partnerCode, String partnerSecret, String timestamp, String accessToken, String content) {
        return auth(partnerCode, null, partnerSecret, timestamp, accessToken, content);
    }

    public static Boolean auth(String partnerCode, String tntId, String partnerSecret, String timestamp, String accessToken, String content) {
        return accessToken.equals(genToken(partnerCode, tntId, partnerSecret, timestamp, content));
    }

    public static String genToken(String partnerCode, String partnerSecret, String timestamp,  String content) {
        return genToken(partnerCode, null, partnerSecret, timestamp, content);
    }

    public static String genToken(String partnerCode, String tntId, String partnerSecret, String timestamp,  String content) {
        var origin = partnerCode + "#" + timestamp + "#" + content;
        if (!Tools.isEmpty(tntId)) {
            origin = partnerCode + "#" + tntId + "#" + timestamp + "#" + content;
        }
        return genToken(origin, partnerSecret);
    }
}
