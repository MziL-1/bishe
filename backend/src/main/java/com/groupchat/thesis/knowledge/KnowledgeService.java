package com.groupchat.thesis.knowledge;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.groupchat.thesis.auth.AuthUser;
import com.groupchat.thesis.bridge.BridgeException;
import com.groupchat.thesis.bridge.GroupChatClient;
import com.groupchat.thesis.domain.entity.CollaborationRoom;
import com.groupchat.thesis.domain.entity.Project;
import com.groupchat.thesis.domain.entity.ProjectKnowledge;
import com.groupchat.thesis.domain.mapper.CollaborationRoomMapper;
import com.groupchat.thesis.domain.mapper.ProjectKnowledgeMapper;
import com.groupchat.thesis.domain.mapper.ProjectMapper;
import com.groupchat.thesis.knowledge.dto.KnowledgeCreateRequest;
import com.groupchat.thesis.knowledge.dto.KnowledgeResponse;
import com.groupchat.thesis.knowledge.dto.KnowledgeUpdateRequest;
import com.groupchat.thesis.knowledge.dto.ProjectionResponse;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * 项目知识库 CRUD + 投影到 Node 房间共享记忆。
 *
 * <p>投影语义：全量替换 `proj-<projectId>` 房间的共享记忆（PUT /api/room/:id/memory），
 * Node 每轮信封自动带上 Memory.render()，Agent 无需重复科普项目上下文。
 */
@Service
public class KnowledgeService {

  private static final Set<String> KINDS =
      Set.of("MODULE", "OWNER", "CONVENTION", "DEFECT_HISTORY", "DOC");

  private final ProjectKnowledgeMapper knowledge;
  private final ProjectMapper projects;
  private final CollaborationRoomMapper rooms;
  private final GroupChatClient bridge;

  public KnowledgeService(
      ProjectKnowledgeMapper knowledge,
      ProjectMapper projects,
      CollaborationRoomMapper rooms,
      GroupChatClient bridge) {
    this.knowledge = knowledge;
    this.projects = projects;
    this.rooms = rooms;
    this.bridge = bridge;
  }

  public List<KnowledgeResponse> list(Long projectId) {
    requireProject(projectId);
    return knowledge
        .selectList(
            Wrappers.lambdaQuery(ProjectKnowledge.class)
                .eq(ProjectKnowledge::getProjectId, projectId)
                .orderByAsc(ProjectKnowledge::getKind)
                .orderByDesc(ProjectKnowledge::getUpdatedAt))
        .stream()
        .map(KnowledgeResponse::from)
        .toList();
  }

  @Transactional
  public KnowledgeResponse create(Long projectId, KnowledgeCreateRequest req, AuthUser user) {
    requireProject(projectId);
    String kind = normalizeKind(req.kind(), null);
    LocalDateTime now = LocalDateTime.now();
    ProjectKnowledge entry = new ProjectKnowledge();
    entry.setProjectId(projectId);
    entry.setKind(kind);
    entry.setTitle(req.title().trim());
    entry.setContent(req.content().trim());
    entry.setModuleName(trimToNull(req.moduleName()));
    entry.setOwnerName(trimToNull(req.ownerName()));
    entry.setUpdatedBy(user == null ? null : user.id());
    entry.setCreatedAt(now);
    entry.setUpdatedAt(now);
    knowledge.insert(entry);
    return KnowledgeResponse.from(entry);
  }

  @Transactional
  public KnowledgeResponse update(Long id, KnowledgeUpdateRequest req, AuthUser user) {
    ProjectKnowledge entry = requireKnowledge(id);
    if (req.kind() != null) entry.setKind(normalizeKind(req.kind(), entry.getKind()));
    if (req.title() != null) {
      if (req.title().isBlank()) throw new IllegalArgumentException("标题不能为空");
      entry.setTitle(req.title().trim());
    }
    if (req.content() != null) {
      if (req.content().isBlank()) throw new IllegalArgumentException("内容不能为空");
      entry.setContent(req.content().trim());
    }
    if (req.moduleName() != null) entry.setModuleName(trimToNull(req.moduleName()));
    if (req.ownerName() != null) entry.setOwnerName(trimToNull(req.ownerName()));
    entry.setUpdatedBy(user == null ? null : user.id());
    entry.setUpdatedAt(LocalDateTime.now());
    knowledge.updateById(entry);
    return KnowledgeResponse.from(entry);
  }

  @Transactional
  public void delete(Long id, AuthUser user) {
    requireKnowledge(id);
    knowledge.deleteById(id);
  }

  /** 把项目知识库全量投影到 `proj-<id>` 房间共享记忆。 */
  @Transactional
  public ProjectionResponse project(Long projectId, AuthUser user) {
    Project project = requireProject(projectId);
    String roomId = "proj-" + projectId;
    ensureRoom(project, roomId, user);
    List<ProjectKnowledge> entries =
        knowledge.selectList(
            Wrappers.lambdaQuery(ProjectKnowledge.class)
                .eq(ProjectKnowledge::getProjectId, projectId)
                .orderByAsc(ProjectKnowledge::getKind)
                .orderByDesc(ProjectKnowledge::getUpdatedAt));
    List<Map<String, Object>> notes =
        entries.stream()
            .map(
                k -> {
                  Map<String, Object> note = new LinkedHashMap<>();
                  note.put("text", formatNote(k));
                  note.put("from", "project-knowledge");
                  return note;
                })
            .toList();
    try {
      bridge.putMemory(roomId, notes);
    } catch (RestClientException e) {
      throw new BridgeException("投影项目知识库到共享记忆失败：" + e.getMessage(), e);
    }
    return new ProjectionResponse(roomId, notes.size());
  }

  /** 查看该房间当前的共享记忆（Node 侧）。 */
  public List<Map<String, Object>> memory(Long projectId) {
    requireProject(projectId);
    String roomId = "proj-" + projectId;
    try {
      List<Map<String, Object>> notes = bridge.memory(roomId);
      return notes == null ? List.of() : notes;
    } catch (RestClientException e) {
      throw new BridgeException("读取房间共享记忆失败：" + e.getMessage(), e);
    }
  }

  private void ensureRoom(Project project, String roomId, AuthUser user) {
    Map<String, Object> request = new LinkedHashMap<>();
    request.put("id", roomId);
    request.put("name", "项目 " + project.getName());
    request.put("members", List.of(Map.of("name", "you", "type", "human")));
    try {
      bridge.createRoom(request, 2);
    } catch (RestClientResponseException e) {
      if (e.getStatusCode().value() == 409) {
        try {
          if (bridge.room(roomId) != null) {
            // Node 侧房间已存在：幂等复用，继续投影。
          } else {
            throw new BridgeException(
                "创建项目房间失败：" + e.getResponseBodyAsString(), e);
          }
        } catch (RestClientException ignored) {
          throw new BridgeException(
              "创建项目房间失败：" + e.getResponseBodyAsString(), e);
        }
      } else {
        throw new BridgeException("创建项目房间失败：" + e.getResponseBodyAsString(), e);
      }
    } catch (RestClientException e) {
      throw new BridgeException("Node 协同服务不可用：" + e.getMessage(), e);
    }
    CollaborationRoom existing =
        rooms.selectOne(
            Wrappers.lambdaQuery(CollaborationRoom.class)
                .eq(CollaborationRoom::getRoomId, roomId));
    if (existing == null) {
      CollaborationRoom room = new CollaborationRoom();
      room.setRoomId(roomId);
      room.setScopeType("TEAM_PROJECT");
      room.setProjectId(project.getId());
      room.setOwnerUserId(
          project.getOwnerId() != null ? project.getOwnerId() : user == null ? null : user.id());
      room.setCreatedAt(LocalDateTime.now());
      rooms.insert(room);
    }
  }

  private String formatNote(ProjectKnowledge k) {
    StringBuilder sb = new StringBuilder();
    sb.append("[")
        .append(k.getKind())
        .append("] ")
        .append(k.getTitle())
        .append("：")
        .append(k.getContent());
    if (k.getModuleName() != null && !k.getModuleName().isBlank()) {
      sb.append("（模块：").append(k.getModuleName()).append("）");
    }
    if (k.getOwnerName() != null && !k.getOwnerName().isBlank()) {
      sb.append("（负责人：").append(k.getOwnerName()).append("）");
    }
    return sb.toString();
  }

  private Project requireProject(Long projectId) {
    Project project = projects.selectById(projectId);
    if (project == null) throw new IllegalArgumentException("项目不存在：" + projectId);
    return project;
  }

  private ProjectKnowledge requireKnowledge(Long id) {
    ProjectKnowledge entry = knowledge.selectById(id);
    if (entry == null) throw new IllegalArgumentException("知识条目不存在：" + id);
    return entry;
  }

  private String normalizeKind(String raw, String fallback) {
    if (raw == null || raw.isBlank()) {
      if (fallback != null) return fallback;
      throw new IllegalArgumentException("kind 不能为空");
    }
    String kind = raw.trim().toUpperCase();
    if (!KINDS.contains(kind)) {
      throw new IllegalArgumentException("未知知识类型：" + raw);
    }
    return kind;
  }

  private static String trimToNull(String value) {
    if (value == null) return null;
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
