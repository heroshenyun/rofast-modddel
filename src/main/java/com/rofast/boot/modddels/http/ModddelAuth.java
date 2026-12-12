package com.rofast.boot.modddels.http;

import com.rofast.boot.common.anno.Authorize;
import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.core.valueobject.support.ClientType;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.modddels.http.interfaze.IReadOnlyApi;
import com.rofast.boot.modddels.http.support.AuthOption;
import com.rofast.boot.tools.*;
import com.rofast.boot.tools.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.*;
import lombok.extern.log4j.Log4j2;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

@Log4j2
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Data
@ValueObject(name = "鉴权配置", code = "modddel-auth")
public class ModddelAuth extends ValueObjectModddel<ModddelAuth> {

    private static boolean MODDDEL_AUTH_ENABLED = false;
    private static String[] SIGN_PARTNERS = {};
    private static Integer[] SIGN_EXPIRE_DURATIONS = {};
    private static String[] SIGN_SECRETS = {};
    private static String[] JWT_USER = {};
    private static String[] JWT_SECRET = {};
    private static boolean TENANT_ENABLED = false;

    @Override
    public void runAfterRegister() {
        MODDDEL_AUTH_ENABLED = "true".equalsIgnoreCase(SpringUtils.getProperty("modddels.auth"));
        SIGN_PARTNERS = splitProperty(SpringUtils.getProperty("modddels.sign.partners"));
        SIGN_EXPIRE_DURATIONS = splitPropertyAsInt(SpringUtils.getProperty("modddels.sign.expire-durations"));
        SIGN_SECRETS = splitProperty(SpringUtils.getProperty("modddels.sign.secret"));
        JWT_USER = splitProperty(SpringUtils.getProperty("modddels.jwt.user"));
        JWT_SECRET = splitProperty(SpringUtils.getProperty("modddels.jwt.secret"));
        TENANT_ENABLED = "true".equalsIgnoreCase(SpringUtils.getProperty("modddels.tenant.enabled"));
    }

    private static String[] splitProperty(String value) {
        if (value == null || value.isBlank()) return new String[]{};
        return value.split(",");
    }

    private static Integer[] splitPropertyAsInt(String value) {
        if (value == null || value.isBlank()) return new Integer[]{};
        return java.util.Arrays.stream(value.split(","))
                .map(String::trim)
                .map(Integer::parseInt)
                .toArray(Integer[]::new);
    }
    // ==================== 静态工具方法 ====================

    public static void initThreadLocal(HttpServletRequest request) {
        setThreadLocal(request, ThreadLocalTools.MODDDEL_USER_ID);
        setThreadLocal(request, ThreadLocalTools.MODDDEL_USER_NAME);
        setThreadLocal(request, ThreadLocalTools.MODDDEL_USER_TYPE);
        setThreadLocal(request, ThreadLocalTools.MODDDEL_ROLE_ID);
        setThreadLocal(request, ThreadLocalTools.MODDDEL_LANG);
        setThreadLocal(request, ThreadLocalTools.MODDDEL_CLIENT_TYPE);
        var ip = request.getHeader(ThreadLocalTools.Modddel_IP);
        if (Tools.isEmpty(ip)) {
            ThreadLocalTools.set(ThreadLocalTools.Modddel_IP, NetTools.getIpAddr(request));
        } else {
            ThreadLocalTools.set(ThreadLocalTools.Modddel_IP, ip);
        }
    }

    private static void setThreadLocal(HttpServletRequest request, String name) {
        var value = request.getHeader(name);
        if (!Tools.isEmpty(value)) {
            ThreadLocalTools.set(name, URLDecoder.decode(value, StandardCharsets.UTF_8));
        }
    }

    // ==================== 鉴权核心 ====================

    public void authHandler(AuthOption checkType, String[] allowUserTypes, HttpServletRequest request, String content) {
        if (Tools.eq(ClientType.MicroSvc, ThreadLocalTools.get(ThreadLocalTools.MODDDEL_CLIENT_TYPE))) {
            return;
        }
        this.setLang(request);
        var loginMemo = this.loginHandle(request, allowUserTypes);

        if (!MODDDEL_AUTH_ENABLED) {
            return;
        }

        var signMemo = this.signHandle(request, allowUserTypes, content);

        String checkMemo = switch (checkType) {
            case NONE -> null;
            case LOGIN -> loginMemo;
            case SIGN -> signMemo;
            case BOTH -> {
                if (loginMemo == null || signMemo == null) {
                    yield null;
                }
                yield loginMemo + signMemo;
            }
            case INNER -> {
                var client = ThreadLocalTools.get(ThreadLocalTools.MODDDEL_CLIENT_TYPE);
                yield Tools.eq(client, ClientType.MicroSvc) ? null : "内部服务禁止外部访问";
            }
            case FORBIDDEN -> "接口禁止一切调用";
        };

        if (!Tools.isEmpty(checkMemo)) {
            log.error("{}鉴权不成功，checkMemo:{},Partner-Code:{},Timestamp:{},Access-Sign:{},User-Token:{}, User-Type:{}",
                    request.getRequestURI(),
                    checkMemo,
                    request.getHeader("Partner-Code"),
                    request.getHeader("Timestamp"),
                    request.getHeader("Access-Sign"),
                    request.getHeader("User-Token"),
                    request.getHeader("User-Type"));
            throw new BusinessException(ModddelError.UNAUTHORIZED, "权限验证失败，操作无效，原因：" + checkMemo);
        }
    }

    public void authHandler(IReadOnlyApi api, HttpServletRequest request, String content) {
        var checkType = AuthOption.valueOf(api.getCheckType());
        var allowUsers = api.getAllowUsers().split(",");
        authHandler(checkType, allowUsers, request, content);
    }

    // ==================== 登录校验 ====================

    public String loginHandle(HttpServletRequest request, String[] allowUserTypes) {
        var userToken = (String) request.getHeader("User-Token");
        var userType = (String) request.getHeader("User-Type");
        return this.loginHandle(userToken, userType, allowUserTypes);
    }

    public String loginHandle(String userToken, String userType, String[] allowUserTypes) {
        userType = userType == null ? JWT_USER[0] : userType;
        if (!this.allowThisType(allowUserTypes, userType)) {
            return "jwt权限验证失败，错误#1";
        }

        var index = Tools.indexOf(JWT_USER, userType);
        if (index < 0) {
            return "jwt权限验证失败，错误#2";
        }
        try {
            if (Tools.isEmpty(userToken)) {
                return "jwt权限验证失败，错误#3";
            }
            var map = TokenUtils.parseToken(userToken, JWT_SECRET[index]);
            boolean legal = this.env(LoginBlackList.class)
                    .judge(userType, map.get("uId").asString(), map.get("exp").asLong());
            if (!legal) {
                return "jwt权限验证失败，错误#5";
            }
            ThreadLocalTools.set(ThreadLocalTools.MODDDEL_USER_TYPE, userType);
            ThreadLocalTools.setUserId(map.get("uId").asString());
            ThreadLocalTools.setUserName(map.get("name").asString());
            if (map.get("rId") != null && map.get("rId").asString() != null) {
                ThreadLocalTools.set(ThreadLocalTools.MODDDEL_ROLE_ID, map.get("rId").asString());
            }
            if (TENANT_ENABLED && map.get("tnt") != null && map.get("tnt").asString() != null) {
                ThreadLocalTools.setTntId(map.get("tnt").asString());
            }
            return null;
        } catch (Exception e) {
            log.error("jwt token验证失败", e);
            return "jwt权限验证失败，错误#4";
        }
    }

    // ==================== 第三方认证 ====================

    public String signHandle(String partnerCode, Long timestamp, String accessToken, String content) {
        return signHandle(partnerCode, null, timestamp, accessToken, content);
    }

    public String signHandle(String partnerCode, String tntId, Long timestamp, String accessToken, String content) {
        if (Tools.anyEmpty(accessToken, partnerCode, timestamp)) {
            return "第三方认证错误，错误#1";
        }
        if (TENANT_ENABLED && Tools.isEmpty(tntId)) {
            return "第三方认证错误，缺少租户标识(X-Tenant-ID)";
        }
        var index = Tools.indexOf(SIGN_PARTNERS, partnerCode);
        if (index < 0) {
            return "第三方认证错误，错误#2";
        }

        long expireAt = timestamp + SIGN_EXPIRE_DURATIONS[index] * 1000L;
        var current = System.currentTimeMillis();
        if (timestamp > current + 10 * 1000L || expireAt < current) {
            return "第三方认证错误，错误#3";
        }
        if (!SignAuthTools.auth(partnerCode, tntId, SIGN_SECRETS[index], String.valueOf(timestamp), accessToken, content)) {
            return "第三方认证错误，错误#4";
        }
        if (TENANT_ENABLED) {
            ThreadLocalTools.setTntId(tntId);
        }
        return null;
    }

    public String signHandle(HttpServletRequest request, String[] allowTypes, String content) {
        String partnerCode = request.getHeader("Partner-Code");
        Long timestamp = Tools.toLong(request.getHeader("Timestamp"));
        String accessToken = request.getHeader("Access-Sign");
        String tntId = request.getHeader("X-Tenant-ID");
        if (!this.allowThisType(allowTypes, partnerCode)) {
            return "权限验证失败，错误#8";
        }
        return signHandle(partnerCode, tntId, timestamp, accessToken, content);
    }

    // ==================== 辅助方法 ====================

    private void setLang(HttpServletRequest request) {
        var userLang = request.getHeader("User-Lang");
        if (!Tools.isEmpty(userLang)) {
            ThreadLocalTools.setLang(userLang);
        }
    }

    public boolean allowThisType(String[] types, String type) {
        for (var t : types) {
            if (t.equals(type)) {
                return true;
            }
        }
        return false;
    }



}
