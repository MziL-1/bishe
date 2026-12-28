package com.groupchat.thesis.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.groupchat.thesis.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录校验 + 角色拦截：/api/** 除登录/注册/健康检查外都需 Bearer token。
 * SSE（/api/events）额外接受 ?token=（EventSource 不能设请求头）。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

  public static final String USER_ATTR = "authUser";
  public static final String TOKEN_ATTR = "authToken";

  private final TokenService tokens;
  private final ObjectMapper json;

  public AuthInterceptor(TokenService tokens, ObjectMapper json) {
    this.tokens = tokens;
    this.json = json;
  }

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler)
      throws IOException {
    if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
    String token = tokenOf(request);
    AuthUser user = tokens.resolve(token);
    if (user == null) {
      write(response, 401, "未登录或登录已过期");
      return false;
    }
    request.setAttribute(USER_ATTR, user);
    request.setAttribute(TOKEN_ATTR, token);
    if (handler instanceof HandlerMethod method) {
      RequireRole required = method.getMethodAnnotation(RequireRole.class);
      if (required == null) {
        required = method.getBeanType().getAnnotation(RequireRole.class);
      }
      if (required != null && !user.hasAnyRole(required.value())) {
        write(response, 403, "无权限：需要角色 " + String.join("/", required.value()));
        return false;
      }
    }
    return true;
  }

  /** 从 Authorization 头取 token；SSE 路径额外允许 query 参数 token。 */
  public static String tokenOf(HttpServletRequest request) {
    String header = request.getHeader("Authorization");
    if (header != null && header.startsWith("Bearer ")) {
      return header.substring("Bearer ".length()).trim();
    }
    if ("/api/events".equals(request.getRequestURI())) {
      String query = request.getParameter("token");
      if (query != null && !query.isBlank()) return query.trim();
    }
    return null;
  }

  private void write(HttpServletResponse response, int status, String message)
      throws IOException {
    response.setStatus(status);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.getWriter().write(json.writeValueAsString(ApiResponse.error(status, message)));
  }
}
