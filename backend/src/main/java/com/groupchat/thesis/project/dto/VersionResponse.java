package com.groupchat.thesis.project.dto;

import com.groupchat.thesis.domain.entity.ProjectVersion;
import java.time.LocalDateTime;

public record VersionResponse(
    Long id, Long projectId, String name, String status, LocalDateTime createdAt) {

  public static VersionResponse from(ProjectVersion v) {
    return new VersionResponse(
        v.getId(), v.getProjectId(), v.getName(), v.getStatus(), v.getCreatedAt());
  }
}
