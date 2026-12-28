package com.groupchat.thesis.defect.dto;

import com.groupchat.thesis.defect.DefectStatus;
import com.groupchat.thesis.domain.entity.Defect;
import java.time.LocalDateTime;

public record DefectResponse(
    Long id,
    Long projectId,
    Long versionId,
    String title,
    String description,
    String severity,
    String status,
    String statusLabel,
    Long reporterId,
    Long assigneeId,
    String moduleName,
    String aiSuggestion,
    String triageNote,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    LocalDateTime closedAt) {

  public static DefectResponse from(Defect d) {
    String label = null;
    if (d.getStatus() != null) {
      try {
        label = DefectStatus.valueOf(d.getStatus()).label();
      } catch (IllegalArgumentException ignored) {
        label = d.getStatus();
      }
    }
    return new DefectResponse(
        d.getId(),
        d.getProjectId(),
        d.getVersionId(),
        d.getTitle(),
        d.getDescription(),
        d.getSeverity(),
        d.getStatus(),
        label,
        d.getReporterId(),
        d.getAssigneeId(),
        d.getModuleName(),
        d.getAiSuggestion(),
        d.getTriageNote(),
        d.getCreatedAt(),
        d.getUpdatedAt(),
        d.getClosedAt());
  }
}
