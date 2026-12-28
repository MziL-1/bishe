package com.groupchat.thesis.room;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.groupchat.thesis.bridge.BridgeException;
import com.groupchat.thesis.bridge.GroupChatClient;
import com.groupchat.thesis.domain.entity.CollaborationRoom;
import com.groupchat.thesis.domain.entity.Defect;
import com.groupchat.thesis.domain.mapper.CollaborationRoomMapper;
import com.groupchat.thesis.domain.mapper.DefectMapper;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** 缺陷 ↔ Node 协同房间映射与消息代理（token 只在后端）。 */
@Service
public class RoomBindingService {

  /** Node 按需建房时生成的第一个 Agent 名（见 POST /api/rooms agentSessions）。 */
  private static final String TRIAGE_AGENT = "agent-1";

  private final CollaborationRoomMapper rooms;
  private final DefectMapper defects;
  private final GroupChatClient bridge;

  public RoomBindingService(
      CollaborationRoomMapper rooms,
      DefectMapper defects,
      GroupChatClient bridge) {
    this.rooms = rooms;
    this.defects = defects;
    this.bridge = bridge;
  }

  /** 幂等绑定：缺陷 #id ↔ roomId `defect-<id>`；Node 侧房间已存在（409）时复用。 */
  @Transactional
  public RoomBindingResponse bindDefectRoom(Long defectId) {
    Defect defect = defects.selectById(defectId);
    if (defect == null) {
      throw new IllegalArgumentException("缺陷不存在：" + defectId);
    }
    String roomId = "defect-" + defectId;
    CollaborationRoom existing = findRoom(roomId);
    if (existing != null) {
      return RoomBindingResponse.from(existing);
    }

    Map<String, Object> request = new LinkedHashMap<>();
    request.put("id", roomId);
    request.put("name", "缺陷 #" + defectId + " " + defect.getTitle());
    request.put("members", List.of(Map.of("name", "you", "type", "human")));
    ensureNodeRoom(roomId, request);

    CollaborationRoom room = new CollaborationRoom();
    room.setRoomId(roomId);
    room.setScopeType("TEAM_DEFECT");
    room.setProjectId(defect.getProjectId());
    room.setDefectId(defectId);
    room.setOwnerUserId(defect.getReporterId());
    room.setCreatedAt(LocalDateTime.now());
    rooms.insert(room);
    sendTriagePrompt(roomId, defect);
    return RoomBindingResponse.from(room);
  }

  public RoomBindingResponse getDefectRoom(Long defectId) {
    CollaborationRoom room = findRoom("defect-" + defectId);
    if (room == null) {
      throw new IllegalArgumentException("缺陷尚未绑定协同房间：" + defectId);
    }
    return RoomBindingResponse.from(room);
  }

  /** GET /api/room/:id 代理。 */
  public Map<String, Object> snapshot(String roomId) {
    try {
      return bridge.room(roomId);
    } catch (RestClientException e) {
      throw new BridgeException("读取协同房间失败：" + e.getMessage(), e);
    }
  }

  /** POST /api/room/:id/message 代理；body 为 { text, images? }。 */
  @SuppressWarnings("unchecked")
  public Map<String, Object> sendMessage(String roomId, Map<String, Object> body) {
    Object textValue = body == null ? null : body.get("text");
    String text = textValue instanceof String s ? s : "";
    if (text.isBlank()) {
      throw new IllegalArgumentException("消息内容不能为空");
    }
    List<Map<String, Object>> images = List.of();
    Object imagesValue = body == null ? null : body.get("images");
    if (imagesValue instanceof List<?> list) {
      images = list.stream()
          .filter(Map.class::isInstance)
          .map(item -> (Map<String, Object>) item)
          .toList();
    }
    try {
      return bridge.sendMessage(roomId, text, images);
    } catch (RestClientException e) {
      throw new BridgeException("发送协同消息失败：" + e.getMessage(), e);
    }
  }

  /** POST /api/room/:id/retract 代理。 */
  public void retract(String roomId, String messageId) {
    if (messageId == null || messageId.isBlank()) {
      throw new IllegalArgumentException("缺少消息 id");
    }
    try {
      bridge.retract(roomId, messageId);
    } catch (RestClientException e) {
      throw new BridgeException("撤回协同消息失败：" + e.getMessage(), e);
    }
  }

  /** 房间建好后把缺陷正文定向发给分诊 Agent；失败不影响绑定本身，可重试同步建议。 */
  private void sendTriagePrompt(String roomId, Defect defect) {
    String prompt =
        "@" + TRIAGE_AGENT + " 请依据项目知识库对本缺陷做预分诊，"
            + "给出结构化建议（严重度/模块/指派谁/可能原因）：\n"
            + "缺陷 #" + defect.getId() + " " + defect.getTitle() + "\n"
            + (defect.getDescription() == null ? "" : defect.getDescription());
    try {
      bridge.sendMessage(roomId, prompt, List.of());
    } catch (RestClientException ignored) {
      // 房间已建立，用户可在前端重试同步建议
    }
  }

  /**
   * 从 Node 房间快照里取最后一条未被撤回、非迟到的 Agent 预分诊建议。
   * JavaWeb 不直接消费 SSE，而是把建议显式同步到 defect.ai_suggestion，最终裁决权仍在人。
   */
  public String latestAgentSuggestion(String roomId) {
    Object raw = snapshot(roomId).get("messages");
    if (!(raw instanceof List<?> list)) {
      return null;
    }
    String found = null;
    for (Object item : list) {
      if (!(item instanceof Map<?, ?> message)) continue;
      if (!"agent".equals(message.get("kind"))) continue;
      if (Boolean.TRUE.equals(message.get("retracted"))
          || Boolean.TRUE.equals(message.get("late"))) continue;
      if (!(message.get("text") instanceof String text)) continue;
      if (text.contains("严重度") || text.contains("预分诊") || text.contains("指派")) {
        found = text;
      }
    }
    return found;
  }

  private CollaborationRoom findRoom(String roomId) {
    return rooms.selectOne(
        Wrappers.lambdaQuery(CollaborationRoom.class)
            .eq(CollaborationRoom::getRoomId, roomId));
  }

  private void ensureNodeRoom(String roomId, Map<String, Object> request) {
    try {
      bridge.createRoom(request, 2);
    } catch (RestClientResponseException e) {
      if (e.getStatusCode().value() == 409) {
        // Node 侧已存在同名房间：确认可读后继续落库（幂等）。
        try {
          Map<String, Object> existing = bridge.room(roomId);
          if (existing != null) {
            return;
          }
        } catch (RestClientException ignored) {
          // fall through to the bridge error below
        }
      }
      throw new BridgeException(
          "创建协同房间失败：" + e.getResponseBodyAsString(), e);
    } catch (RestClientException e) {
      throw new BridgeException("Node 协同服务不可用：" + e.getMessage(), e);
    }
  }
}
