package com.groupchat.thesis.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/** 不透明 Bearer token（内存会话，24h 过期；重启后需重新登录）。 */
@Service
public class TokenService {

  private static final Duration TTL = Duration.ofHours(24);

  private record Session(AuthUser user, Instant expiresAt) {}

  private final Map<String, Session> sessions = new ConcurrentHashMap<>();

  public String issue(AuthUser user) {
    String token = UUID.randomUUID().toString().replace("-", "");
    sessions.put(token, new Session(user, Instant.now().plus(TTL)));
    return token;
  }

  public AuthUser resolve(String token) {
    if (token == null || token.isBlank()) return null;
    Session session = sessions.get(token);
    if (session == null) return null;
    if (session.expiresAt().isBefore(Instant.now())) {
      sessions.remove(token);
      return null;
    }
    return session.user();
  }

  public void revoke(String token) {
    if (token != null) sessions.remove(token);
  }
}
