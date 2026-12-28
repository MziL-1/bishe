package com.groupchat.thesis.bridge;

import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Node 协同服务 HTTP 客户端骨架（对齐 docs/javaweb-bridge-contract.md）。
 *
 * <p>已覆盖现有 REST 接口：房间列表/快照、发消息（含图片附件）、撤回、共享记忆。
 * SSE（/api/events）与契约里的扩展接口（POST /api/rooms、PUT /api/room/:id/memory）
 * 待 Node 侧补齐后在 W2 接入；token 只存在本后端，不下发浏览器。
 */
@Component
public class GroupChatClient {

  private final RestClient http;

  public GroupChatClient(GroupChatProperties props) {
    RestClient.Builder builder = RestClient.builder().baseUrl(props.normalizedBaseUrl());
    String token = props.normalizedToken();
    if (token != null) {
      builder.defaultHeader("Authorization", "Bearer " + token);
    }
    this.http = builder.build();
  }

  /** GET /api/state */
  @SuppressWarnings("unchecked")
  public Map<String, Object> state() {
    return http.get().uri("/api/state").retrieve().body(Map.class);
  }

  /** GET /api/room/:id */
  @SuppressWarnings("unchecked")
  public Map<String, Object> room(String roomId) {
    return http.get().uri("/api/room/{roomId}", roomId).retrieve().body(Map.class);
  }

  /** POST /api/room/:id/message — 普通发言或斜杠命令。 */
  @SuppressWarnings("unchecked")
  public Map<String, Object> sendMessage(String roomId, String text, List<Map<String, Object>> images) {
    Map<String, Object> body = images == null || images.isEmpty()
        ? Map.of("text", text)
        : Map.of("text", text, "images", images);
    return http.post()
        .uri("/api/room/{roomId}/message", roomId)
        .contentType(MediaType.APPLICATION_JSON)
        .body(body)
        .retrieve()
        .body(Map.class);
  }

  /** POST /api/room/:id/retract — 撤回一条消息（同步回滚 Node 历史与信封）。 */
  public void retract(String roomId, String messageId) {
    http.post()
        .uri("/api/room/{roomId}/retract", roomId)
        .contentType(MediaType.APPLICATION_JSON)
        .body(Map.of("id", messageId))
        .retrieve()
        .toBodilessEntity();
  }

  /**
   * POST /api/rooms — 契约扩展接口：原子创建房间并校验 sessionId 独占。
   *
   * @param request { id, name, members, maxTurns?, contextHistoryCount? }
   * @return RoomInfo { id, name, members, messages }
   */
  public Map<String, Object> createRoom(Map<String, Object> request) {
    return createRoom(request, 0);
  }

  /**
   * 建房时按需让 Node 创建 `agentSessions` 个独占 OpenCode 会话（agent-1、agent-2…）。
   * Node 未实现该可选字段时会忽略，保持向前兼容。
   */
  @SuppressWarnings("unchecked")
  public Map<String, Object> createRoom(Map<String, Object> request, int agentSessions) {
    Map<String, Object> body = new java.util.LinkedHashMap<>(request);
    if (agentSessions > 0) {
      body.put("agentSessions", agentSessions);
    }
    return http.post()
        .uri("/api/rooms")
        .contentType(MediaType.APPLICATION_JSON)
        .body(body)
        .retrieve()
        .body(Map.class);
  }

  /** GET /api/room/:id/memory — 契约扩展接口（Node 侧补后可用）。 */
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> memory(String roomId) {
    return http.get()
        .uri("/api/room/{roomId}/memory", roomId)
        .retrieve()
        .body(List.class);
  }

  /** PUT /api/room/:id/memory — 把项目知识库投影为房间共享记忆。 */
  public void putMemory(String roomId, List<Map<String, Object>> notes) {
    http.put()
        .uri("/api/room/{roomId}/memory", roomId)
        .contentType(MediaType.APPLICATION_JSON)
        .body(Map.of("notes", notes))
        .retrieve()
        .toBodilessEntity();
  }
}
