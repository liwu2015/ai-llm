package com.liwu.aillm.dto;

import lombok.Data;

/**
 * 登录请求。
 *
 * @author liwu
 */
@Data
public class LoginRequest {

    private String username;

    private String password;

}
