package com.example.workorder.vo;

import lombok.Data;

/**
 * /auth/me 返回的当前用户信息。
 */
@Data
public class CurrentUserVO {

    private Long userId;

    private String username;

    private String nickname;

    private String role;
}
