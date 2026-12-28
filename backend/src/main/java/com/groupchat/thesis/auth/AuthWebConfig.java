package com.groupchat.thesis.auth;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 把登录/角色拦截器挂到 /api/**（登录、注册、健康检查除外）。 */
@Configuration
public class AuthWebConfig implements WebMvcConfigurer {

  private final AuthInterceptor interceptor;

  public AuthWebConfig(AuthInterceptor interceptor) {
    this.interceptor = interceptor;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry
        .addInterceptor(interceptor)
        .addPathPatterns("/api/**")
        .excludePathPatterns("/api/auth/login", "/api/auth/register", "/api/health");
  }
}
