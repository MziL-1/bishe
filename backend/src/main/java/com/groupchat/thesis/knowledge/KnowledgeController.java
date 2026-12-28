package com.groupchat.thesis.knowledge;

import com.groupchat.thesis.auth.AuthInterceptor;
import com.groupchat.thesis.auth.AuthUser;
import com.groupchat.thesis.auth.RequireRole;
import com.groupchat.thesis.common.ApiResponse;
import com.groupchat.thesis.knowledge.dto.KnowledgeCreateRequest;
import com.groupchat.thesis.knowledge.dto.KnowledgeResponse;
import com.groupchat.thesis.knowledge.dto.KnowledgeUpdateRequest;
import com.groupchat.thesis.knowledge.dto.ProjectionResponse;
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

@RestController
@RequestMapping("/api")
public class KnowledgeController {

  private final KnowledgeService service;

  public KnowledgeController(KnowledgeService service) {
    this.service = service;
  }

  @GetMapping("/projects/{projectId}/knowledge")
  public ApiResponse<List<KnowledgeResponse>> list(@PathVariable Long projectId) {
    return ApiResponse.ok(service.list(projectId));
  }

  @PostMapping("/projects/{projectId}/knowledge")
  @RequireRole({"ADMIN", "PROJECT_OWNER"})
  public ApiResponse<KnowledgeResponse> create(
      @PathVariable Long projectId,
      @Valid @RequestBody KnowledgeCreateRequest req,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.create(projectId, req, user));
  }

  @PatchMapping("/knowledge/{id}")
  @RequireRole({"ADMIN", "PROJECT_OWNER"})
  public ApiResponse<KnowledgeResponse> update(
      @PathVariable Long id,
      @Valid @RequestBody KnowledgeUpdateRequest req,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.update(id, req, user));
  }

  @DeleteMapping("/knowledge/{id}")
  @RequireRole({"ADMIN", "PROJECT_OWNER"})
  public ApiResponse<Void> delete(
      @PathVariable Long id,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    service.delete(id, user);
    return ApiResponse.ok();
  }

  /** 把项目知识库全量投影到 `proj-<id>` 房间共享记忆。 */
  @PostMapping("/projects/{projectId}/knowledge/projection")
  @RequireRole({"ADMIN", "PROJECT_OWNER"})
  public ApiResponse<ProjectionResponse> project(
      @PathVariable Long projectId,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.project(projectId, user));
  }

  /** 查看该房间当前在 Node 侧的共享记忆。 */
  @GetMapping("/projects/{projectId}/knowledge/projection")
  public ApiResponse<List<Map<String, Object>>> memory(@PathVariable Long projectId) {
    return ApiResponse.ok(service.memory(projectId));
  }
}
