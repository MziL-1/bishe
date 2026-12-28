package com.groupchat.thesis.knowledge.dto;

import com.groupchat.thesis.domain.entity.ProjectKnowledge;
import java.time.LocalDateTime;

public record KnowledgeResponse(
    Long id,
    Long projectId,
    String kind,
    String title,
    String content,
    String moduleName,
    String ownerName,
    Long updatedBy,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {

  public static KnowledgeResponse from(ProjectKnowledge k) {
    return new KnowledgeResponse(
        k.getId(),
        k.getProjectId(),
        k.getKind(),
        k.getTitle(),
        k.getContent(),
        k.getModuleName(),
        k.getOwnerName(),
        k.getUpdatedBy(),
        k.getCreatedAt(),
        k.getUpdatedAt());
  }
}
