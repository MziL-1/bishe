package com.groupchat.thesis.personal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.groupchat.thesis.auth.AuthUser;
import com.groupchat.thesis.bridge.BridgeException;
import com.groupchat.thesis.bridge.GroupChatClient;
import com.groupchat.thesis.common.ForbiddenException;
import com.groupchat.thesis.domain.entity.CollaborationRoom;
import com.groupchat.thesis.domain.entity.TaskItem;
import com.groupchat.thesis.domain.mapper.CollaborationRoomMapper;
import com.groupchat.thesis.domain.mapper.TaskItemMapper;
import com.groupchat.thesis.personal.dto.GoalCreateRequest;
import com.groupchat.thesis.personal.dto.PersonalGoalResponse;
import com.groupchat.thesis.personal.dto.SubtaskCreateRequest;
import com.groupchat.thesis.personal.dto.SubtaskResponse;
import com.groupchat.thesis.personal.dto.SubtaskUpdateRequest;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * 个人与 Agent 协作空间：一个目标对应一个 `goal-<userId>-<ts>` 房间，
 * 子任务落在 task_item，自主接力（`/task`）与问答/撤回走 Node 协同服务。
 */
@Service
public class PersonalGoalService {

  private static final Set<String> TASK_STATUSES = Set.of("TODO", "DOING", "DONE");

  private final CollaborationRoomMapper rooms;
  private final TaskItemMapper tasks;
  private final GroupChatClient bridge;

  public PersonalGoalService(
      CollaborationRoomMapper rooms,
      TaskItemMapper tasks,
      GroupChatClient bridge) {
    this.rooms = rooms;
    this.tasks = tasks;
    this.bridge = bridge;
  }

  public List<PersonalGoalResponse> list(AuthUser user) {
    return rooms
        .selectList(
            Wrappers.lambdaQuery(CollaborationRoom.class)
                .eq(CollaborationRoom::getScopeType, "PERSONAL_GOAL")
                .eq(CollaborationRoom::getOwnerUserId, user.id())
                .orderByDesc(CollaborationRoom::getCreatedAt))
        .stream()
        .map(this::toGoalResponse)
        .toList();
  }

  @Transactional
  public PersonalGoalResponse create(AuthUser user, GoalCreateRequest req) {
    String title = req.title().trim();
    String roomId = "goal-" + user.id() + "-" + System.currentTimeMillis();
    ensureNodeRoom(roomId, title, user);

    CollaborationRoom room = new CollaborationRoom();
    room.setRoomId(roomId);
    room.setScopeType("PERSONAL_GOAL");
    room.setGoalTitle(title);
    room.setOwnerUserId(user.id());
    room.setCreatedAt(LocalDateTime.now());
    rooms.insert(room);
    return toGoalResponse(room);
  }

  /** 目标详情：业务侧子任务 + Node 侧房间快照（消息、待答、成员状态）。 */
  public Map<String, Object> detail(String roomId, AuthUser user) {
    CollaborationRoom room = requireGoal(roomId, user);
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("goal", toGoalResponse(room));
    out.put("tasks", listTasks(roomId).stream().map(SubtaskResponse::from).toList());
    out.put("snapshot", callRoom(roomId));
    return out;
  }

  @Transactional
  public SubtaskResponse addTask(String roomId, AuthUser user, SubtaskCreateRequest req) {
    CollaborationRoom room = requireGoal(roomId, user);
    TaskItem item = new TaskItem();
    item.setRoomId(roomId);
    item.setGoalTitle(room.getGoalTitle());
    item.setTitle(req.title().trim());
    item.setStatus("TODO");
    item.setAssigneeAgent(trimToNull(req.assigneeAgent()));
    item.setSortNo(req.sortNo() == null ? 0 : req.sortNo());
    LocalDateTime now = LocalDateTime.now();
    item.setCreatedAt(now);
    item.setUpdatedAt(now);
    tasks.insert(item);
    return SubtaskResponse.from(item);
  }

  @Transactional
  public SubtaskResponse updateTask(
      String roomId, Long taskId, AuthUser user, SubtaskUpdateRequest req) {
    requireGoal(roomId, user);
    TaskItem item = requireTask(roomId, taskId);
    if (req.title() != null) {
      if (req.title().isBlank()) {
        throw new IllegalArgumentException("子任务标题不能为空");
      }
      item.setTitle(req.title().trim());
    }
    if (req.status() != null) {
      String status = req.status().trim().toUpperCase(Locale.ROOT);
      if (!TASK_STATUSES.contains(status)) {
        throw new IllegalArgumentException("未知子任务状态：" + req.status());
      }
      item.setStatus(status);
    }
    if (req.assigneeAgent() != null) {
      item.setAssigneeAgent(trimToNull(req.assigneeAgent()));
    }
    if (req.sortNo() != null) {
      item.setSortNo(req.sortNo());
    }
    item.setUpdatedAt(LocalDateTime.now());
    tasks.updateById(item);
    return SubtaskResponse.from(item);
  }

  @Transactional
  public void deleteTask(String roomId, Long taskId, AuthUser user) {
    requireGoal(roomId, user);
    requireTask(roomId, taskId);
    tasks.deleteById(taskId);
  }

  /** 通过 Node 的 `/task <目标>` 启动规划与自主接力。 */
  public Map<String, Object> startTask(String roomId, AuthUser user) {
    CollaborationRoom room = requireGoal(roomId, user);
    return sendCommand(roomId, "/task " + room.getGoalTitle());
  }

  /** 停止当前自主任务（`/task stop`）。 */
  public Map<String, Object> stopTask(String roomId, AuthUser user) {
    requireGoal(roomId, user);
    return sendCommand(roomId, "/task stop");
  }

  /** 在目标房间里发言（可 @指定 Agent，支持图片）；归属校验由 requireGoal 完成。 */
  public Map<String, Object> sendMessage(
      String roomId, AuthUser user, Map<String, Object> body) {
    requireGoal(roomId, user);
    Object textValue = body == null ? null : body.get("text");
    String text = textValue instanceof String s ? s : "";
    if (text.isBlank()) {
      throw new IllegalArgumentException("消息内容不能为空");
    }
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> images =
        body.get("images") instanceof List<?> list
            ? list.stream()
                .filter(Map.class::isInstance)
                .map(item -> (Map<String, Object>) item)
                .toList()
            : List.of();
    try {
      return bridge.sendMessage(roomId, text, images);
    } catch (RestClientException e) {
      throw new BridgeException("发送目标消息失败：" + e.getMessage(), e);
    }
  }

  /** 汇总导出：目标 + 子任务 + Node 房间消息（含撤回标记）。 */
  public Map<String, Object> export(String roomId, AuthUser user) {
    CollaborationRoom room = requireGoal(roomId, user);
    Map<String, Object> snapshot = callRoom(roomId);
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("goal", toGoalResponse(room));
    out.put("tasks", listTasks(roomId).stream().map(SubtaskResponse::from).toList());
    out.put("messages", snapshot.getOrDefault("messages", List.of()));
    out.put("memberStatuses", snapshot.getOrDefault("memberStatuses", Map.of()));
    out.put("exportedAt", LocalDateTime.now().toString());
    return out;
  }

  private Map<String, Object> sendCommand(String roomId, String command) {
    try {
      return bridge.sendMessage(roomId, command, List.of());
    } catch (RestClientException e) {
      throw new BridgeException("下发任务命令失败：" + e.getMessage(), e);
    }
  }

  private Map<String, Object> callRoom(String roomId) {
    try {
      Map<String, Object> snapshot = bridge.room(roomId);
      return snapshot == null ? Map.of() : snapshot;
    } catch (RestClientException e) {
      throw new BridgeException("读取目标房间失败：" + e.getMessage(), e);
    }
  }

  private void ensureNodeRoom(String roomId, String title, AuthUser user) {
    Map<String, Object> request = new LinkedHashMap<>();
    request.put("id", roomId);
    request.put("name", "个人目标 " + title);
    request.put(
        "members",
        List.of(
            Map.of(
                "name",
                user.displayName() == null || user.displayName().isBlank()
                    ? "you"
                    : user.displayName(),
                "type",
                "human")));
    try {
      bridge.createRoom(request, 2);
    } catch (RestClientResponseException e) {
      if (e.getStatusCode().value() != 409 || callRoomIfExists(roomId) == null) {
        throw new BridgeException("创建个人目标房间失败：" + e.getResponseBodyAsString(), e);
      }
    } catch (RestClientException e) {
      throw new BridgeException("Node 协同服务不可用：" + e.getMessage(), e);
    }
  }

  private Map<String, Object> callRoomIfExists(String roomId) {
    try {
      return bridge.room(roomId);
    } catch (RestClientException e) {
      return null;
    }
  }

  private List<TaskItem> listTasks(String roomId) {
    return tasks.selectList(
        Wrappers.lambdaQuery(TaskItem.class)
            .eq(TaskItem::getRoomId, roomId)
            .orderByAsc(TaskItem::getSortNo)
            .orderByAsc(TaskItem::getCreatedAt));
  }

  private PersonalGoalResponse toGoalResponse(CollaborationRoom room) {
    long total = tasks.selectCount(
        Wrappers.lambdaQuery(TaskItem.class).eq(TaskItem::getRoomId, room.getRoomId()));
    long done = tasks.selectCount(
        Wrappers.lambdaQuery(TaskItem.class)
            .eq(TaskItem::getRoomId, room.getRoomId())
            .eq(TaskItem::getStatus, "DONE"));
    return new PersonalGoalResponse(
        room.getRoomId(),
        room.getGoalTitle(),
        room.getOwnerUserId(),
        room.getCreatedAt(),
        total,
        done);
  }

  private CollaborationRoom requireGoal(String roomId, AuthUser user) {
    CollaborationRoom room = rooms.selectOne(
        Wrappers.lambdaQuery(CollaborationRoom.class).eq(CollaborationRoom::getRoomId, roomId));
    if (room == null) {
      throw new IllegalArgumentException("个人目标不存在：" + roomId);
    }
    if (!"PERSONAL_GOAL".equals(room.getScopeType())) {
      throw new ForbiddenException("该房间不是个人协作空间：" + roomId);
    }
    if (!user.id().equals(room.getOwnerUserId())) {
      throw new ForbiddenException("无权访问他人的个人目标：" + roomId);
    }
    return room;
  }

  private TaskItem requireTask(String roomId, Long taskId) {
    TaskItem item = tasks.selectById(taskId);
    if (item == null || !roomId.equals(item.getRoomId())) {
      throw new IllegalArgumentException("子任务不存在：" + taskId);
    }
    return item;
  }

  private static String trimToNull(String value) {
    if (value == null) return null;
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
