package com.groupchat.thesis.personal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.groupchat.thesis.auth.AuthUser;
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
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PersonalGoalServiceTest {

  @Mock
  CollaborationRoomMapper rooms;

  @Mock
  TaskItemMapper tasks;

  @Mock
  GroupChatClient bridge;

  PersonalGoalService service;

  static final AuthUser ALICE = new AuthUser(3L, "alice", "Alice", List.of("PERSONAL_USER"));

  @BeforeEach
  void setUp() {
    service = new PersonalGoalService(rooms, tasks, bridge);
  }

  private static CollaborationRoom ownRoom(String roomId, Long ownerId, String title) {
    CollaborationRoom room = new CollaborationRoom();
    room.setId(1L);
    room.setRoomId(roomId);
    room.setScopeType("PERSONAL_GOAL");
    room.setGoalTitle(title);
    room.setOwnerUserId(ownerId);
    return room;
  }

  @Test
  void createGeneratesValidRoomIdAndPersists() {
    when(bridge.createRoom(any(), anyInt())).thenReturn(Map.of("id", "goal-3-1"));
    when(rooms.insert(any(CollaborationRoom.class))).thenReturn(1);

    PersonalGoalResponse created = service.create(ALICE, new GoalCreateRequest("写完开题报告"));

    assertTrue(created.roomId().matches("goal-3-\\d+"));
    assertEquals("写完开题报告", created.goalTitle());
    assertEquals(3L, created.ownerUserId());

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, Object>> request = ArgumentCaptor.forClass(Map.class);
    verify(bridge).createRoom(request.capture(), eq(2));
    assertTrue(request.getValue().get("id").toString().startsWith("goal-3-"));
    assertEquals(List.of(Map.of("name", "Alice", "type", "human")),
        request.getValue().get("members"));
  }

  @Test
  void listReturnsOnlyOwnedGoals() {
    when(rooms.selectList(any()))
        .thenReturn(List.of(ownRoom("goal-3-1", 3L, "目标 A")));
    when(tasks.selectCount(any())).thenReturn(2L, 1L);

    List<PersonalGoalResponse> list = service.list(ALICE);
    assertEquals(1, list.size());
    assertEquals("goal-3-1", list.get(0).roomId());
    assertEquals(2L, list.get(0).taskTotal());
    assertEquals(1L, list.get(0).taskDone());
  }

  @Test
  void requireGoalRejectsOtherOwner() {
    when(rooms.selectOne(any()))
        .thenReturn(ownRoom("goal-9-1", 9L, "别人的目标"));

    assertThrows(ForbiddenException.class,
        () -> service.stopTask("goal-9-1", ALICE));
  }

  @Test
  void addTaskAndUpdateStatus() {
    when(rooms.selectOne(any()))
        .thenReturn(ownRoom("goal-3-1", 3L, "写完开题报告"));
    when(tasks.insert(any(TaskItem.class))).thenReturn(1);

    SubtaskResponse added = service.addTask("goal-3-1", ALICE,
        new SubtaskCreateRequest("查文献", "researcher", 1));
    assertEquals("TODO", added.status());
    assertEquals("researcher", added.assigneeAgent());
    assertEquals("写完开题报告", added.goalTitle());

    TaskItem stored = new TaskItem();
    stored.setId(7L);
    stored.setRoomId("goal-3-1");
    stored.setTitle("查文献");
    stored.setStatus("TODO");
    when(tasks.selectById(7L)).thenReturn(stored);

    SubtaskResponse updated = service.updateTask("goal-3-1", 7L, ALICE,
        new SubtaskUpdateRequest(null, "doing", null, null));
    assertEquals("DOING", updated.status());
    verify(tasks).updateById(stored);
  }

  @Test
  void updateTaskRejectsUnknownStatus() {
    when(rooms.selectOne(any()))
        .thenReturn(ownRoom("goal-3-1", 3L, "目标"));
    TaskItem stored = new TaskItem();
    stored.setId(7L);
    stored.setRoomId("goal-3-1");
    when(tasks.selectById(7L)).thenReturn(stored);

    assertThrows(IllegalArgumentException.class,
        () -> service.updateTask("goal-3-1", 7L, ALICE,
            new SubtaskUpdateRequest(null, "UNKNOWN", null, null)));
  }

  @Test
  void startTaskSendsSlashCommandToNode() {
    when(rooms.selectOne(any()))
        .thenReturn(ownRoom("goal-3-1", 3L, "写完开题报告"));
    when(bridge.sendMessage("goal-3-1", "/task 写完开题报告", List.of()))
        .thenReturn(Map.of("echo", "已启动任务"));

    Map<String, Object> result = service.startTask("goal-3-1", ALICE);
    assertEquals("已启动任务", result.get("echo"));
    verify(bridge).sendMessage(eq("goal-3-1"), eq("/task 写完开题报告"), anyList());
  }

  @Test
  void exportCombinesTasksAndNodeMessages() {
    when(rooms.selectOne(any()))
        .thenReturn(ownRoom("goal-3-1", 3L, "写完开题报告"));
    when(tasks.selectList(any())).thenReturn(List.of());
    when(bridge.room("goal-3-1")).thenReturn(Map.of("messages", List.of("m1", "m2")));

    Map<String, Object> exported = service.export("goal-3-1", ALICE);
    assertEquals(List.of("m1", "m2"), exported.get("messages"));
    assertEquals("写完开题报告",
        ((PersonalGoalResponse) exported.get("goal")).goalTitle());
    assertTrue(exported.containsKey("exportedAt"));
  }
}
