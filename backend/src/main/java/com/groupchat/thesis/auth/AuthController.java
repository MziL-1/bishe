package com.groupchat.thesis.auth;

import com.groupchat.thesis.auth.dto.AuthResponse;
import com.groupchat.thesis.auth.dto.LoginRequest;
import com.groupchat.thesis.auth.dto.RegisterRequest;
import com.groupchat.thesis.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final AuthService auth;
  private final TokenService tokens;

  public AuthController(AuthService auth, TokenService tokens) {
    this.auth = auth;
    this.tokens = tokens;
  }

  @PostMapping("/login")
  public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
    return ApiResponse.ok(auth.login(req));
  }

  @PostMapping("/register")
  public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
    return ApiResponse.ok(auth.register(req));
  }

  @GetMapping("/me")
  public ApiResponse<AuthUser> me(
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(user);
  }

  @PostMapping("/logout")
  public ApiResponse<Void> logout(HttpServletRequest request) {
    Object token = request.getAttribute(AuthInterceptor.TOKEN_ATTR);
    if (token instanceof String value) {
      tokens.revoke(value);
    }
    return ApiResponse.ok();
  }
}
