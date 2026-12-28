package com.groupchat.thesis.bridge;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Node 协同服务连接配置（见 docs/javaweb-bridge-contract.md）。 */
@ConfigurationProperties(prefix = "groupchat.bridge")
public record GroupChatProperties(String baseUrl, String token) {

  public String normalizedBaseUrl() {
    String url = baseUrl == null || baseUrl.isBlank() ? "http://127.0.0.1:7311" : baseUrl.trim();
    while (url.endsWith("/")) {
      url = url.substring(0, url.length() - 1);
    }
    return url;
  }

  public String normalizedToken() {
    return token == null || token.isBlank() ? null : token.trim();
  }
}
