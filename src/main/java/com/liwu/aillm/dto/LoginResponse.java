package com.liwu.aillm.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 登录响应：token 与有效期。
 *
 * @author liwu
 */
@Data
@AllArgsConstructor
public class LoginResponse {

    private String token;

    private long expiresInSeconds;

}
