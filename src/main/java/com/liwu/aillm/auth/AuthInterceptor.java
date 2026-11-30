package com.liwu.aillm.auth;

import com.liwu.aillm.exception.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录鉴权拦截器：校验 {@code Authorization: Bearer <token>}，
 * 通过后把用户名放进 request 属性，供 Controller 取用。
 *
 * @author liwu
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    /**
     * request 属性名：当前登录用户名
     */
    public static final String ATTR_USER_ID = "currentUserId";

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;

    public AuthInterceptor(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String userId = authService.authenticate(extractToken(request));
        if (userId == null) {
            throw new UnauthorizedException("未登录或登录已过期，请先调用 POST /auth/login");
        }
        request.setAttribute(ATTR_USER_ID, userId);
        return true;
    }

    /**
     * 从请求头取 token，兼容带与不带 {@code Bearer } 前缀。
     */
    public static String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null) {
            return null;
        }
        String value = header.trim();
        if (value.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return value.substring(BEARER_PREFIX.length()).trim();
        }
        return value;
    }

}
