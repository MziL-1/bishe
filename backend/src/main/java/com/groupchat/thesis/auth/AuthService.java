package com.groupchat.thesis.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.groupchat.thesis.auth.dto.AuthResponse;
import com.groupchat.thesis.auth.dto.LoginRequest;
import com.groupchat.thesis.auth.dto.RegisterRequest;
import com.groupchat.thesis.domain.entity.SysRole;
import com.groupchat.thesis.domain.entity.SysUser;
import com.groupchat.thesis.domain.mapper.SysRoleMapper;
import com.groupchat.thesis.domain.mapper.SysUserMapper;
import com.groupchat.thesis.domain.mapper.SysUserRoleMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 登录 / 注册 / 当前用户。口令只存 PBKDF2 哈希，token 由 TokenService 签发。 */
@Service
public class AuthService {

  public static final String DEFAULT_ROLE = "PERSONAL_USER";

  private final SysUserMapper users;
  private final SysRoleMapper roles;
  private final SysUserRoleMapper userRoles;
  private final TokenService tokens;

  public AuthService(
      SysUserMapper users,
      SysRoleMapper roles,
      SysUserRoleMapper userRoles,
      TokenService tokens) {
    this.users = users;
    this.roles = roles;
    this.userRoles = userRoles;
    this.tokens = tokens;
  }

  public AuthResponse login(LoginRequest req) {
    String username = req.username().trim();
    SysUser user = users.selectOne(
        Wrappers.lambdaQuery(SysUser.class).eq(SysUser::getUsername, username));
    if (user == null || !PasswordHasher.verify(req.password(), user.getPasswordHash())) {
      throw new IllegalArgumentException("用户名或密码错误");
    }
    if (user.getStatus() != null && user.getStatus() != 1) {
      throw new IllegalStateException("账号已被禁用");
    }
    return issue(user);
  }

  @Transactional
  public AuthResponse register(RegisterRequest req) {
    String username = req.username().trim();
    if (username.length() < 3 || username.length() > 64) {
      throw new IllegalArgumentException("用户名长度需为 3-64 个字符");
    }
    if (req.password() == null || req.password().length() < 6) {
      throw new IllegalArgumentException("密码至少 6 位");
    }
    SysUser existing = users.selectOne(
        Wrappers.lambdaQuery(SysUser.class).eq(SysUser::getUsername, username));
    if (existing != null) {
      throw new IllegalStateException("用户名已存在：" + username);
    }
    String roleCode =
        req.role() == null || req.role().isBlank() ? DEFAULT_ROLE : req.role().trim();
    SysRole role = roles.selectOne(
        Wrappers.lambdaQuery(SysRole.class).eq(SysRole::getCode, roleCode));
    if (role == null) {
      throw new IllegalArgumentException("未知角色：" + roleCode);
    }
    String displayName =
        req.displayName() == null || req.displayName().isBlank()
            ? username
            : req.displayName().trim();
    LocalDateTime now = LocalDateTime.now();
    SysUser user = new SysUser();
    user.setUsername(username);
    user.setPasswordHash(PasswordHasher.hash(req.password()));
    user.setDisplayName(displayName);
    user.setEmail(req.email());
    user.setStatus(1);
    user.setCreatedAt(now);
    user.setUpdatedAt(now);
    users.insert(user);
    userRoles.insertUserRole(user.getId(), roleCode);
    return issue(user);
  }

  /** 重新签发（注册后直接登录用）。 */
  private AuthResponse issue(SysUser user) {
    List<String> codes = userRoles.findRoleCodes(user.getId());
    AuthUser principal =
        new AuthUser(user.getId(), user.getUsername(), user.getDisplayName(), List.copyOf(codes));
    return new AuthResponse(tokens.issue(principal), principal);
  }
}
