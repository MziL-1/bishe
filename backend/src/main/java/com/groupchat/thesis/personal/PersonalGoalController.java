package com.groupchat.thesis.personal;

import com.groupchat.thesis.auth.AuthInterceptor;
import com.groupchat.thesis.auth.AuthUser;
import com.groupchat.thesis.common.ApiResponse;
import com.groupchat.thesis.personal.dto.GoalCreateRequest;
import com.groupchat.thesis.personal.dto.PersonalGoalResponse;
import com.groupchat.thesis.personal.dto.SubtaskCreateRequest;
import com.groupchat.thesis.personal.dto.SubtaskResponse;
import com.groupchat.thesis.personal.dto.SubtaskUpdateRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 个人与 Agent 协作空间（复用 Node 房间隔离、`/task` 自主接力、问答、撤回与共享记忆）。 */
@RestController
@RequestMapping("/api/goals")
public class PersonalGoalController {

  private final PersonalGoalService service;

  public PersonalGoalController(PersonalGoalService service) {
    this.service = service;
  }

  @GetMapping
  public ApiResponse<List<PersonalGoalResponse>> list(
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.list(user));
  }

  @PostMapping
  public ApiResponse<PersonalGoalResponse> create(
      @Valid @RequestBody GoalCreateRequest req,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.create(user, req));
  }

  @GetMapping("/{roomId}")
  public ApiResponse<Map<String, Object>> detail(
      @PathVariable String roomId,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.detail(roomId, user));
  }

  @PostMapping("/{roomId}/tasks")
  public ApiResponse<SubtaskResponse> addTask(
      @PathVariable String roomId,
      @Valid @RequestBody SubtaskCreateRequest req,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.addTask(roomId, user, req));
  }

  @PatchMapping("/{roomId}/tasks/{taskId}")
  public ApiResponse<SubtaskResponse> updateTask(
      @PathVariable String roomId,
      @PathVariable Long taskId,
      @RequestBody SubtaskUpdateRequest req,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.updateTask(roomId, taskId, user, req));
  }

  @DeleteMapping("/{roomId}/tasks/{taskId}")
  public ApiResponse<Void> deleteTask(
      @PathVariable String roomId,
      @PathVariable Long taskId,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    service.deleteTask(roomId, taskId, user);
    return ApiResponse.ok();
  }

  @PostMapping("/{roomId}/start-task")
  public ApiResponse<Map<String, Object>> startTask(
      @PathVariable String roomId,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.startTask(roomId, user));
  }

  @PostMapping("/{roomId}/stop-task")
  public ApiResponse<Map<String, Object>> stopTask(
      @PathVariable String roomId,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.stopTask(roomId, user));
  }

  @PostMapping("/{roomId}/messages")
  public ApiResponse<Map<String, Object>> sendMessage(
      @PathVariable String roomId,
      @RequestBody Map<String, Object> body,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.sendMessage(roomId, user, body));
  }

  @GetMapping("/{roomId}/export")
  public ApiResponse<Map<String, Object>> export(
      @PathVariable String roomId,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.export(roomId, user));
  }
}
