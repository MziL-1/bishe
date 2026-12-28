package com.groupchat.thesis.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 注册：role 可选（缺省 PERSONAL_USER），演示环境允许直接选内置角色。 */
public record RegisterRequest(
    @NotBlank @Size(min = 3, max = 64) String username,
    @NotBlank @Size(min = 6, max = 64) String password,
    @NotBlank @Size(max = 64) String displayName,
    @Size(max = 128) String email,
    String role) {
}
