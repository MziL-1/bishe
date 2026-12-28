package com.groupchat.thesis.project;

import com.groupchat.thesis.auth.AuthInterceptor;
import com.groupchat.thesis.auth.AuthUser;
import com.groupchat.thesis.auth.RequireRole;
import com.groupchat.thesis.common.ApiResponse;
import com.groupchat.thesis.project.dto.ProjectCreateRequest;
import com.groupchat.thesis.project.dto.ProjectResponse;
import com.groupchat.thesis.project.dto.ProjectUpdateRequest;
import com.groupchat.thesis.project.dto.VersionRequest;
import com.groupchat.thesis.project.dto.VersionResponse;
import jakarta.validation.Valid;
import java.util.List;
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
public class ProjectController {

  private final ProjectService service;

  public ProjectController(ProjectService service) {
    this.service = service;
  }

  @GetMapping("/projects")
  public ApiResponse<List<ProjectResponse>> list() {
    return ApiResponse.ok(service.list());
  }

  @PostMapping("/projects")
  @RequireRole({"ADMIN", "PROJECT_OWNER"})
  public ApiResponse<ProjectResponse> create(
      @Valid @RequestBody ProjectCreateRequest req,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.create(req, user));
  }

  @GetMapping("/projects/{id}")
  public ApiResponse<ProjectResponse> get(@PathVariable Long id) {
    return ApiResponse.ok(service.get(id));
  }

  @PatchMapping("/projects/{id}")
  @RequireRole({"ADMIN", "PROJECT_OWNER"})
  public ApiResponse<ProjectResponse> update(
      @PathVariable Long id,
      @Valid @RequestBody ProjectUpdateRequest req,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.update(id, req, user));
  }

  @DeleteMapping("/projects/{id}")
  @RequireRole({"ADMIN", "PROJECT_OWNER"})
  public ApiResponse<Void> delete(
      @PathVariable Long id,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    service.delete(id, user);
    return ApiResponse.ok();
  }

  @GetMapping("/projects/{projectId}/versions")
  public ApiResponse<List<VersionResponse>> listVersions(@PathVariable Long projectId) {
    return ApiResponse.ok(service.listVersions(projectId));
  }

  @PostMapping("/projects/{projectId}/versions")
  @RequireRole({"ADMIN", "PROJECT_OWNER"})
  public ApiResponse<VersionResponse> createVersion(
      @PathVariable Long projectId,
      @Valid @RequestBody VersionRequest req,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.createVersion(projectId, req, user));
  }

  @PatchMapping("/versions/{id}")
  @RequireRole({"ADMIN", "PROJECT_OWNER"})
  public ApiResponse<VersionResponse> updateVersion(
      @PathVariable Long id,
      @Valid @RequestBody VersionRequest req,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    return ApiResponse.ok(service.updateVersion(id, req, user));
  }

  @DeleteMapping("/versions/{id}")
  @RequireRole({"ADMIN", "PROJECT_OWNER"})
  public ApiResponse<Void> deleteVersion(
      @PathVariable Long id,
      @RequestAttribute(AuthInterceptor.USER_ATTR) AuthUser user) {
    service.deleteVersion(id, user);
    return ApiResponse.ok();
  }
}
