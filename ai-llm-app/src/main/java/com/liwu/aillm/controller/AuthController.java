package com.liwu.aillm.controller;

import com.liwu.aillm.auth.AuthInterceptor;
import com.liwu.aillm.auth.AuthService;
import com.liwu.aillm.dto.LoginRequest;
import com.liwu.aillm.dto.LoginResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 登录接口。
 *
 * @author liwu
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 登录，成功返回 token。
     */
    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        logger.info("POST /auth/login, username={}", request.getUsername());
        return authService.login(request.getUsername(), request.getPassword());
    }

    /**
     * 退出登录，注销当前 token。
     */
    @PostMapping("/logout")
    public Map<String, String> logout(HttpServletRequest request) {
        authService.logout(AuthInterceptor.extractToken(request));
        return Map.of("message", "已退出登录");
    }

}
