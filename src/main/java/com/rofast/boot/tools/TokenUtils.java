package com.rofast.boot.tools;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.Claim;
import com.auth0.jwt.interfaces.DecodedJWT;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * A utility class for handling jwt.
 * <br/>
 * This class provides methods for generating and parsing JWT token.
 * <br/>
 * For example:
 * <pre>
 *     {@code
 *      var map = TokenUtils.parseToken(userToken);
 *     }
 * </pre>
 */
@SuppressWarnings("unused")
public class TokenUtils {

    public static String generateToken(String userId, String name, String roleId, String secret, Long expireSecond, Map<String,String>  moreClaims) {

        var creator =  JWT.create();
        creator.withClaim("uId", userId);
        creator.withClaim("name", name);
        if(!Tools.isEmpty(roleId)) {
            creator.withClaim("rId", roleId);
        }
        if (!Tools.isEmpty(ThreadLocalTools.getTntId())) {
            creator.withClaim("tnt", ThreadLocalTools.getTntId());
        }
        for(var claim : moreClaims.entrySet()) {
            creator.withClaim(claim.getKey(), claim.getValue());
        }
        return creator.withExpiresAt(new Date(System.currentTimeMillis() + expireSecond  * 1000L))
                .sign(Algorithm.HMAC256(secret));
    }

    /**
     * Parse the jwt token.
     *
     * @param token The jwt token that needs to be resolved.
     * @return The map composed of the payload information parsed from the jwt token.
     */
    public static Map<String, Claim> parseToken(String token, String secret) {
        HashMap<String, Object> map = new HashMap<>();
        //通过secret 和相同的对称加密算法反加密
        DecodedJWT jwt = JWT.require(Algorithm.HMAC256(secret))
                .build().verify(token);
        //获得你储存的payload信息
        return jwt.getClaims();
    }

    /**
     *
     * @param jwtUser 空则为配置中的第一个
     * @param jwtUsers 空则去取配置
     * @param jwtSecrets 空则取配置
     * @return jwtSecret
     */
    public static String getJwtSecret(String jwtUser, String[] jwtUsers, String[] jwtSecrets) {
        if(jwtUsers == null) {
            jwtUsers = SpringUtils.getProperty("modddels.jwt.user").split(",");
        }
        if(jwtSecrets == null) {
            jwtSecrets = SpringUtils.getProperty("modddels.jwt.secret").split(",");
        }
        if(jwtUser == null) {
            jwtUser = jwtUsers[0];
        }
        var index = Tools.indexOf(jwtUsers, jwtUser);
        return index > -1 ? jwtSecrets[index] : null;
    }

    public static String getSignSecret(String partner, String[] partners, String[] secrets) {
        if(partners == null) {
            partners = SpringUtils.getProperty("modddels.sign.partners").split(",");
        }
        if(secrets == null) {
            secrets = SpringUtils.getProperty("modddels.sign.secret").split(",");
        }

        var index = Tools.indexOf(partners, partner);
        return index > -1 ? secrets[index] : null;
    }




}
