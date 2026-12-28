package com.groupchat.thesis.auth;

import java.util.List;

/** 当前登录用户（由 Bearer token 解析，随请求注入控制器）。 */
public record AuthUser(Long id, String username, String displayName, List<String> roles) {

  public boolean hasRole(String role) {
    return roles != null && roles.contains(role);
  }

  public boolean hasAnyRole(String... required) {
    if (roles == null) return false;
    for (String role : required) {
      if (roles.contains(role)) return true;
    }
    return false;
  }
}
