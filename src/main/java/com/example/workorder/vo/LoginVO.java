package com.example.workorder.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 登录成功返回。
 */
@Data
@AllArgsConstructor
public class LoginVO {

    private String token;

    private Long userId;

    private String username;

    private String nickname;

    private String role;
}
