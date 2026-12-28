package com.groupchat.thesis.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.groupchat.thesis.auth.dto.AuthResponse;
import com.groupchat.thesis.auth.dto.LoginRequest;
import com.groupchat.thesis.auth.dto.RegisterRequest;
import com.groupchat.thesis.domain.entity.SysRole;
import com.groupchat.thesis.domain.entity.SysUser;
import com.groupchat.thesis.domain.mapper.SysRoleMapper;
import com.groupchat.thesis.domain.mapper.SysUserMapper;
import com.groupchat.thesis.domain.mapper.SysUserRoleMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  @Mock SysUserMapper users;
  @Mock SysRoleMapper roles;
  @Mock SysUserRoleMapper userRoles;
  @Mock TokenService tokens;

  AuthService service;

  @BeforeEach
  void setUp() {
    service = new AuthService(users, roles, userRoles, tokens);
  }

  private static SysUser user(long id, String username, String password, int status) {
    SysUser u = new SysUser();
    u.setId(id);
    u.setUsername(username);
    u.setPasswordHash(PasswordHasher.hash(password));
    u.setDisplayName("测试用户");
    u.setStatus(status);
    return u;
  }

  @Test
  void loginVerifiesPasswordAndLoadsRoles() {
    when(users.selectOne(any())).thenReturn(user(7L, "lead", "secret123", 1));
    when(userRoles.findRoleCodes(7L)).thenReturn(List.of("PROJECT_OWNER"));
    when(tokens.issue(any())).thenReturn("tok");

    AuthResponse response = service.login(new LoginRequest("lead", "secret123"));

    assertEquals("tok", response.token());
    assertEquals(7L, response.user().id());
    assertEquals(List.of("PROJECT_OWNER"), response.user().roles());
  }

  @Test
  void loginRejectsWrongPasswordAndDisabledUser() {
    when(users.selectOne(any())).thenReturn(user(7L, "lead", "secret123", 1));
    assertThrows(
        IllegalArgumentException.class,
        () -> service.login(new LoginRequest("lead", "bad")));

    when(users.selectOne(any())).thenReturn(user(7L, "lead", "secret123", 0));
    assertThrows(
        IllegalStateException.class,
        () -> service.login(new LoginRequest("lead", "secret123")));
  }

  @Test
  void registerHashesPasswordAndAssignsRole() {
    SysRole role = new SysRole();
    role.setCode("DEVELOPER");
    when(users.selectOne(any())).thenReturn(null);
    when(roles.selectOne(any())).thenReturn(role);
    doAnswer(
            invocation -> {
              ((SysUser) invocation.getArgument(0)).setId(11L);
              return 1;
            })
        .when(users)
        .insert(any(SysUser.class));
    when(userRoles.findRoleCodes(11L)).thenReturn(List.of("DEVELOPER"));
    when(tokens.issue(any())).thenReturn("tok2");

    AuthResponse response =
        service.register(
            new RegisterRequest("dev1", "secret123", "开发一", null, "DEVELOPER"));

    assertEquals("tok2", response.token());
    assertEquals("dev1", response.user().username());
    verify(userRoles).insertUserRole(11L, "DEVELOPER");
  }

  @Test
  void registerRejectsDuplicateUsernameAndUnknownRole() {
    when(users.selectOne(any())).thenReturn(user(7L, "dev1", "secret123", 1));
    assertThrows(
        IllegalStateException.class,
        () -> service.register(new RegisterRequest("dev1", "secret123", "开发一", null, null)));

    when(users.selectOne(any())).thenReturn(null);
    when(roles.selectOne(any())).thenReturn(null);
    assertThrows(
        IllegalArgumentException.class,
        () -> service.register(new RegisterRequest("dev2", "secret123", "开发二", null, "GHOST")));
  }
}
