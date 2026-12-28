package com.groupchat.thesis.room;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.groupchat.thesis.bridge.GroupChatClient;
import com.groupchat.thesis.domain.entity.CollaborationRoom;
import com.groupchat.thesis.domain.entity.Defect;
import com.groupchat.thesis.domain.mapper.CollaborationRoomMapper;
import com.groupchat.thesis.domain.mapper.DefectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

@ExtendWith(MockitoExtension.class)
class RoomBindingServiceTest {

  @Mock
  CollaborationRoomMapper rooms;

  @Mock
  DefectMapper defects;

  @Mock
  GroupChatClient bridge;

  RoomBindingService service;

  @BeforeEach
  void setUp() {
    service = new RoomBindingService(rooms, defects, bridge);
  }

  private static Defect defect(long id) {
    Defect d = new Defect();
    d.setId(id);
    d.setProjectId(1L);
    d.setTitle("登录失败");
    d.setReporterId(7L);
    return d;
  }

  @Test
  void bindCreatesNodeRoomAndPersistsMapping() {
    when(defects.selectById(5L)).thenReturn(defect(5L));
    when(rooms.selectOne(any())).thenReturn(null);
    when(bridge.createRoom(any(), anyInt())).thenReturn(Map.of("id", "defect-5"));
    when(rooms.insert(any(CollaborationRoom.class))).thenReturn(1);

    RoomBindingResponse binding = service.bindDefectRoom(5L);

    assertEquals("defect-5", binding.roomId());
    assertEquals("TEAM_DEFECT", binding.scopeType());
    assertEquals(5L, binding.defectId());
    assertEquals(7L, binding.ownerUserId());

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, Object>> request = ArgumentCaptor.forClass(Map.class);
    verify(bridge).createRoom(request.capture(), eq(2));
    assertEquals("defect-5", request.getValue().get("id"));
    assertEquals(List.of(Map.of("name", "you", "type", "human")),
        request.getValue().get("members"));
    verify(rooms).insert(any(CollaborationRoom.class));
  }

  @Test
  void bindIsIdempotentWhenMappingExists() {
    CollaborationRoom existing = new CollaborationRoom();
    existing.setId(1L);
    existing.setRoomId("defect-5");
    existing.setScopeType("TEAM_DEFECT");
    existing.setDefectId(5L);
    existing.setProjectId(1L);
    existing.setOwnerUserId(7L);
    when(defects.selectById(5L)).thenReturn(defect(5L));
    when(rooms.selectOne(any())).thenReturn(existing);

    RoomBindingResponse binding = service.bindDefectRoom(5L);

    assertEquals("defect-5", binding.roomId());
    verify(bridge, never()).createRoom(any());
    verify(rooms, never()).insert(any(CollaborationRoom.class));
  }

  @Test
  void bindReusesExistingNodeRoomOnConflict() {
    when(defects.selectById(5L)).thenReturn(defect(5L));
    when(rooms.selectOne(any())).thenReturn(null);
    HttpClientErrorException conflict = HttpClientErrorException.create(
        HttpStatus.CONFLICT, "Conflict", HttpHeaders.EMPTY,
        "{\"error\":\"room exists\"}".getBytes(StandardCharsets.UTF_8),
        StandardCharsets.UTF_8);
    when(bridge.createRoom(any(), anyInt())).thenThrow(conflict);
    when(bridge.room("defect-5")).thenReturn(Map.of("id", "defect-5"));
    when(rooms.insert(any(CollaborationRoom.class))).thenReturn(1);

    RoomBindingResponse binding = service.bindDefectRoom(5L);
    assertEquals("defect-5", binding.roomId());
  }

  @Test
  void sendMessageRequiresTextAndProxiesImages() {
    assertThrows(IllegalArgumentException.class,
        () -> service.sendMessage("defect-5", Map.of("text", "  ")));

    when(bridge.sendMessage("defect-5", "有图", List.of(Map.of("name", "a.png"))))
        .thenReturn(Map.of("echo", "ok"));
    Map<String, Object> result = service.sendMessage("defect-5",
        Map.of("text", "有图", "images", List.of(Map.of("name", "a.png"))));
    assertTrue(result.containsKey("echo"));
  }

  @Test
  void snapshotDelegatesToBridge() {
    when(bridge.room("defect-5")).thenReturn(Map.of("id", "defect-5"));
    assertEquals("defect-5", service.snapshot("defect-5").get("id"));
  }

  @Test
  void bindSendsTriagePromptToAgent() {
    when(defects.selectById(5L)).thenReturn(defect(5L));
    when(rooms.selectOne(any())).thenReturn(null);
    when(bridge.createRoom(any(), anyInt())).thenReturn(Map.of("id", "defect-5"));
    when(rooms.insert(any(CollaborationRoom.class))).thenReturn(1);

    service.bindDefectRoom(5L);

    ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
    verify(bridge).sendMessage(eq("defect-5"), prompt.capture(), anyList());
    assertTrue(prompt.getValue().startsWith("@agent-1 "));
    assertTrue(prompt.getValue().contains("登录失败"));
  }

  @Test
  void latestAgentSuggestionPicksLastNonRetractedAgentReply() {
    when(bridge.room("defect-5")).thenReturn(Map.of("messages", List.of(
        Map.of("kind", "human", "text", "@agent-1 请分诊"),
        Map.of("kind", "agent", "text", "严重度：MAJOR"),
        Map.of("kind", "agent", "text", "严重度：BLOCKER", "retracted", true),
        Map.of("kind", "agent", "text", "严重度：CRITICAL，指派：开发B"))));

    assertEquals("严重度：CRITICAL，指派：开发B",
        service.latestAgentSuggestion("defect-5"));
  }
}
