package com.groupchat.thesis.knowledge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.groupchat.thesis.auth.AuthUser;
import com.groupchat.thesis.bridge.GroupChatClient;
import com.groupchat.thesis.domain.entity.CollaborationRoom;
import com.groupchat.thesis.domain.entity.Project;
import com.groupchat.thesis.domain.entity.ProjectKnowledge;
import com.groupchat.thesis.domain.mapper.CollaborationRoomMapper;
import com.groupchat.thesis.domain.mapper.ProjectKnowledgeMapper;
import com.groupchat.thesis.domain.mapper.ProjectMapper;
import com.groupchat.thesis.knowledge.dto.KnowledgeCreateRequest;
import com.groupchat.thesis.knowledge.dto.KnowledgeResponse;
import com.groupchat.thesis.knowledge.dto.ProjectionResponse;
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
class KnowledgeServiceTest {

  @Mock ProjectKnowledgeMapper knowledge;
  @Mock ProjectMapper projects;
  @Mock CollaborationRoomMapper rooms;
  @Mock GroupChatClient bridge;

  KnowledgeService service;

  @BeforeEach
  void setUp() {
    service = new KnowledgeService(knowledge, projects, rooms, bridge);
  }

  private static final AuthUser LEAD =
      new AuthUser(3L, "lead", "负责人", List.of("PROJECT_OWNER"));

  private static Project project(long id) {
    Project p = new Project();
    p.setId(id);
    p.setName("雾钟小游戏");
    p.setOwnerId(3L);
    return p;
  }

  private static ProjectKnowledge entry(long id, String kind, String title, String content) {
    ProjectKnowledge k = new ProjectKnowledge();
    k.setId(id);
    k.setProjectId(1L);
    k.setKind(kind);
    k.setTitle(title);
    k.setContent(content);
    k.setModuleName("渲染");
    return k;
  }

  @Test
  void createValidatesKind() {
    when(projects.selectById(1L)).thenReturn(project(1L));
    doAnswer(
            invocation -> {
              ((ProjectKnowledge) invocation.getArgument(0)).setId(8L);
              return 1;
            })
        .when(knowledge)
        .insert(any(ProjectKnowledge.class));

    KnowledgeResponse response =
        service.create(
            1L, new KnowledgeCreateRequest("module", "渲染模块", "src/render", "渲染", null), LEAD);
    assertEquals("MODULE", response.kind());
    assertEquals(3L, response.updatedBy());

    assertThrows(
        IllegalArgumentException.class,
        () ->
            service.create(
                1L, new KnowledgeCreateRequest("GHOST", "x", "y", null, null), LEAD));
  }

  @Test
  @SuppressWarnings("unchecked")
  void projectionReplacesRoomMemoryWithFormattedNotes() {
    when(projects.selectById(1L)).thenReturn(project(1L));
    when(rooms.selectOne(any())).thenReturn(null);
    when(bridge.createRoom(any(), eq(2))).thenReturn(Map.of("id", "proj-1"));
    when(rooms.insert(any(CollaborationRoom.class))).thenReturn(1);
    when(knowledge.selectList(any()))
        .thenReturn(List.of(entry(1L, "MODULE", "渲染", "src/render")));

    ProjectionResponse result = service.project(1L, LEAD);

    assertEquals("proj-1", result.roomId());
    assertEquals(1, result.notes());

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<Map<String, Object>>> notes = ArgumentCaptor.forClass(List.class);
    verify(bridge).putMemory(eq("proj-1"), notes.capture());
    assertEquals("project-knowledge", notes.getValue().get(0).get("from"));
    String text = (String) notes.getValue().get(0).get("text");
    assertTrue(text.contains("[MODULE] 渲染：src/render"));
    assertTrue(text.contains("（模块：渲染）"));
  }

  @Test
  void projectionReusesRoomWhenNodeReturns409() {
    when(projects.selectById(1L)).thenReturn(project(1L));
    when(rooms.selectOne(any())).thenReturn(null);
    when(bridge.createRoom(any(), anyInt()))
        .thenThrow(HttpClientErrorException.create(
            HttpStatus.CONFLICT, "conflict", HttpHeaders.EMPTY, new byte[0], null));
    when(bridge.room("proj-1")).thenReturn(Map.of("id", "proj-1"));
    when(rooms.insert(any(CollaborationRoom.class))).thenReturn(1);
    when(knowledge.selectList(any())).thenReturn(List.of());

    ProjectionResponse result = service.project(1L, LEAD);
    assertEquals("proj-1", result.roomId());
    assertEquals(0, result.notes());
    verify(bridge).room("proj-1");
  }

  @Test
  void memoryReadsNodeRoomNotes() {
    when(projects.selectById(1L)).thenReturn(project(1L));
    when(bridge.memory("proj-1")).thenReturn(List.of(Map.of("text", "既有笔记")));
    assertEquals(List.of(Map.of("text", "既有笔记")), service.memory(1L));
  }
}
