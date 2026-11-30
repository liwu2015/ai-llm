package com.liwu.aillm.auth;

import com.liwu.aillm.dto.LoginResponse;
import com.liwu.aillm.exception.UnauthorizedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 轻量登录鉴权：配置化账号 + 内存 token。
 *
 * <p>只用于本地演示：账号从 {@code app.auth.users} 读取，token 存在本机内存，
 * 重启即失效、多实例不共享。生产应替换为统一 IAM / SSO，密码不得明文保存。</p>
 *
 * @author liwu
 */
@Service
public class AuthService {

    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);

    /**
     * 用户名 → 密码（演示用明文）
     */
    private final Map<String, String> users = new LinkedHashMap<>();

    /**
     * token → 登录会话
     */
    private final Map<String, TokenSession> sessions = new ConcurrentHashMap<>();

    private final long ttlSeconds;

    public AuthService(@Value("${app.auth.users}") String usersConfig,
                       @Value("${app.auth.token-ttl-seconds:7200}") long ttlSeconds) {
        this.ttlSeconds = ttlSeconds;
        for (String pair : usersConfig.split(",")) {
            String[] kv = pair.split(":", 2);
            if (kv.length == 2 && !kv[0].isBlank()) {
                users.put(kv[0].trim(), kv[1].trim());
            }
        }
        logger.info("鉴权账号加载完成, userCount={}, tokenTtlSeconds={}", users.size(), ttlSeconds);
    }

    /**
     * 校验账号密码并签发 token。
     *
     * @param username 用户名
     * @param password 密码
     * @return token 与有效期
     * @throws UnauthorizedException 账号或密码错误
     */
    public LoginResponse login(String username, String password) {
        String expected = username == null ? null : users.get(username);
        // 不区分“用户不存在”和“密码错误”，避免账号枚举
        if (expected == null || !expected.equals(password)) {
            logger.warn("登录失败, username={}", username);
            throw new UnauthorizedException("用户名或密码错误");
        }
        String token = UUID.randomUUID().toString().replace("-", "");
        long expireAtMillis = System.currentTimeMillis() + ttlSeconds * 1000L;
        sessions.put(token, new TokenSession(username, expireAtMillis));
        logger.info("登录成功, username={}", username);
        return new LoginResponse(token, ttlSeconds);
    }

    /**
     * 校验 token。
     *
     * @param token 登录 token
     * @return 用户名；token 缺失、无效或已过期返回 null
     */
    public String authenticate(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        TokenSession session = sessions.get(token);
        if (session == null) {
            return null;
        }
        if (session.expireAtMillis() <= System.currentTimeMillis()) {
            sessions.remove(token);
            return null;
        }
        return session.userId();
    }

    /**
     * 退出登录，注销 token。
     */
    public void logout(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    /**
     * 登录会话：用户 + 过期时间（毫秒时间戳）。
     */
    private record TokenSession(String userId, long expireAtMillis) {
    }

}
