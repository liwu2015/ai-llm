package com.liwu.aillm.exception;

/**
 * 未登录 / 登录已过期 / 账号密码错误，由全局异常处理器转换成 401。
 *
 * @author liwu
 */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }

}
