package com.example.subject_competition_management_system.security.jwt;

import com.example.subject_competition_management_system.security.services.UserDetailsServiceImpl;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class AuthTokenFilter extends OncePerRequestFilter {
    private final JwtUtils jwtUtils;
    private final UserDetailsServiceImpl userDetailsService;

    public AuthTokenFilter(JwtUtils jwtUtils, UserDetailsServiceImpl userDetailsService) {
        this.jwtUtils = jwtUtils;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull FilterChain filterChain)
            throws ServletException, IOException {
        try {
            System.out.println(">>> [AuthTokenFilter] 正在检查请求: " + request.getRequestURI());
            String jwt = parseJwt(request);
            if (jwt != null) {
                System.out.println(
                        ">>> [AuthTokenFilter] 发现 JWT: " + jwt.substring(0, Math.min(jwt.length(), 15)) + "...");
                if (jwtUtils.validateJwtToken(jwt)) {
                    String uid = jwtUtils.getUidFromJwtToken(jwt);
                    System.out.println(">>> [AuthTokenFilter] JWT 验证通过，用户: " + uid);

                    UserDetails userDetails = userDetailsService.loadUserByUsername(uid);
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            userDetails,
                            null,
                            userDetails.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    System.out.println(">>> [AuthTokenFilter] 用户认证已设置: " + uid);
                } else {
                    System.out.println(">>> [AuthTokenFilter] JWT 验证失败");
                }
            } else {
                System.out.println(">>> [AuthTokenFilter] 请求头中未发现 JWT");
            }
        } catch (Exception e) {
            System.out.println(">>> [AuthTokenFilter] 错误: " + e.getMessage());
            e.printStackTrace(System.out);
        }

        filterChain.doFilter(request, response);
    }

    private String parseJwt(HttpServletRequest request) {
        String headerAuth = request.getHeader("Authorization");

        if (StringUtils.hasText(headerAuth) && headerAuth.startsWith("Bearer ")) {
            return headerAuth.substring(7);
        }

        return null;
    }
}
