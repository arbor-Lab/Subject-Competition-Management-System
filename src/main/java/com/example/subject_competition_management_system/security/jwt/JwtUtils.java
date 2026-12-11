package com.example.subject_competition_management_system.security.jwt;

import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.util.Date;

@Component
public class JwtUtils {
    private static final Logger logger = LoggerFactory.getLogger(JwtUtils.class);

    @Value("${app.jwtSecret}")
    private String jwtSecret;

    @Value("${app.jwtExpirationMs}")
    private int jwtExpirationMs;

    @jakarta.annotation.PostConstruct
    public void init() {
        System.out.println(
                ">>> [JwtUtils] Initialized. Secret length: " + (jwtSecret != null ? jwtSecret.length() : "null"));
        if (jwtSecret != null && jwtSecret.startsWith("development-only-change-this-jwt-secret")) {
            logger.warn("JWT 正在使用开发占位密钥，请通过 SCMS_JWT_SECRET 配置生产环境密钥");
        }
    }

    public String generateJwtToken(Authentication authentication) {
        UserDetailsImpl userPrincipal = (UserDetailsImpl) authentication.getPrincipal();

        return Jwts.builder()
                .setSubject((userPrincipal.getUsername()))
                .claim("uid", userPrincipal.getUid())
                .setIssuedAt(new Date())
                .setExpiration(new Date((new Date()).getTime() + jwtExpirationMs))
                .signWith(key(), SignatureAlgorithm.HS256)
                .compact();
    }

    public String getUidFromJwtToken(String token) {
        return Jwts.parserBuilder().setSigningKey(key()).build()
                .parseClaimsJws(token).getBody().getSubject();
    }

    private Key key() {
        // Use getBytes directly to avoid Base64 decoding issues if the secret is not
        // Base64 encoded
        // Make sure the secret is long enough (at least 32 bytes for HS256)
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    public boolean validateJwtToken(String authToken) {
        try {
            Jwts.parserBuilder().setSigningKey(key()).build().parseClaimsJws(authToken);
            return true;
        } catch (SecurityException e) {
            System.out.println(">>> [JwtUtils] JWT 签名无效: " + e.getMessage());
            logger.error("JWT 签名无效: {}", e.getMessage());
        } catch (MalformedJwtException e) {
            System.out.println(">>> [JwtUtils] JWT 令牌格式错误: " + e.getMessage());
            logger.error("JWT 令牌格式错误: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            System.out.println(">>> [JwtUtils] JWT 令牌已过期: " + e.getMessage());
            logger.error("JWT 令牌已过期: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            System.out.println(">>> [JwtUtils] 不支持的 JWT 令牌: " + e.getMessage());
            logger.error("不支持的 JWT 令牌: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            System.out.println(">>> [JwtUtils] JWT 声明字符串为空: " + e.getMessage());
            logger.error("JWT 声明字符串为空: {}", e.getMessage());
        } catch (Exception e) {
            System.out.println(">>> [JwtUtils] JWT 验证失败: " + e.getMessage());
            e.printStackTrace(System.out);
            logger.error("JWT 验证失败: {}", e.getMessage(), e);
        }

        return false;
    }
}
