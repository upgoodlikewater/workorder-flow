package com.example.workorder.service;

import com.example.workorder.dto.LoginDTO;
import com.example.workorder.vo.CurrentUserVO;
import com.example.workorder.vo.LoginVO;

/**
 * 认证服务。
 */
public interface AuthService {

    LoginVO login(LoginDTO dto);

    CurrentUserVO me();
}
