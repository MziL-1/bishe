package com.groupchat.thesis.project.dto;

import com.groupchat.thesis.domain.entity.Project;
import java.time.LocalDateTime;

public record ProjectResponse(
    Long id,
    String name,
    String description,
    String repoUrl,
    String techStack,
    Long ownerId,
    String status,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {

  public static ProjectResponse from(Project p) {
    return new ProjectResponse(
        p.getId(),
        p.getName(),
        p.getDescription(),
        p.getRepoUrl(),
        p.getTechStack(),
        p.getOwnerId(),
        p.getStatus(),
        p.getCreatedAt(),
        p.getUpdatedAt());
  }
}
