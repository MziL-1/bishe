package com.groupchat.thesis.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

class AuthInterceptorTest {

  static class SampleController {
    @RequireRole({"ADMIN"})
    public void adminOnly() {}
  }

  private TokenService tokens;
  private AuthInterceptor interceptor;

  @BeforeEach
  void setUp() {
    tokens = new TokenService();
    interceptor = new AuthInterceptor(tokens, new ObjectMapper());
  }

  private HandlerMethod plainHandler() throws Exception {
    return new HandlerMethod(new Object(), Object.class.getMethod("toString"));
  }

  private HandlerMethod adminHandler() throws Exception {
    return new HandlerMethod(
        new SampleController(), SampleController.class.getMethod("adminOnly"));
  }

  @Test
  void rejectsMissingOrInvalidTokenWith401() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/projects");
    MockHttpServletResponse response = new MockHttpServletResponse();
    assertFalse(interceptor.preHandle(request, response, plainHandler()));
    assertEquals(401, response.getStatus());
    assertTrue(response.getContentAsString().contains("未登录"));
  }

  @Test
  void acceptsValidTokenAndEnforcesRequireRole() throws Exception {
    String ownerToken = tokens.issue(new AuthUser(2L, "lead", "负责人", List.of("PROJECT_OWNER")));
    String adminToken = tokens.issue(new AuthUser(1L, "admin", "管理员", List.of("ADMIN")));

    MockHttpServletRequest ownerRequest = new MockHttpServletRequest("POST", "/api/projects");
    ownerRequest.addHeader("Authorization", "Bearer " + ownerToken);
    MockHttpServletResponse ok = new MockHttpServletResponse();
    assertTrue(interceptor.preHandle(ownerRequest, ok, plainHandler()));
    assertEquals("lead", ((AuthUser) ownerRequest.getAttribute(AuthInterceptor.USER_ATTR)).username());

    MockHttpServletResponse forbidden = new MockHttpServletResponse();
    assertFalse(interceptor.preHandle(ownerRequest, forbidden, adminHandler()));
    assertEquals(403, forbidden.getStatus());
    assertTrue(forbidden.getContentAsString().contains("ADMIN"));

    MockHttpServletRequest adminRequest = new MockHttpServletRequest("POST", "/api/projects");
    adminRequest.addHeader("Authorization", "Bearer " + adminToken);
    assertTrue(interceptor.preHandle(adminRequest, new MockHttpServletResponse(), adminHandler()));
  }

  @Test
  void allowsCorsPreflightAndSseQueryToken() throws Exception {
    MockHttpServletRequest preflight = new MockHttpServletRequest("OPTIONS", "/api/projects");
    assertTrue(interceptor.preHandle(preflight, new MockHttpServletResponse(), plainHandler()));

    String token = tokens.issue(new AuthUser(2L, "lead", "负责人", List.of("PROJECT_OWNER")));
    MockHttpServletRequest sse = new MockHttpServletRequest("GET", "/api/events");
    sse.setParameter("token", token);
    assertTrue(interceptor.preHandle(sse, new MockHttpServletResponse(), plainHandler()));
    assertEquals(token, AuthInterceptor.tokenOf(sse));

    MockHttpServletRequest normal = new MockHttpServletRequest("GET", "/api/projects");
    normal.setParameter("token", token);
    assertEquals(null, AuthInterceptor.tokenOf(normal)); // query token only for SSE
  }
}
