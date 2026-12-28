package com.groupchat.thesis.personal.dto;

import com.groupchat.thesis.domain.entity.TaskItem;
import java.time.LocalDateTime;

public record SubtaskResponse(
    Long id,
    String roomId,
    String goalTitle,
    String title,
    String status,
    String assigneeAgent,
    Integer sortNo,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {

  public static SubtaskResponse from(TaskItem t) {
    return new SubtaskResponse(
        t.getId(),
        t.getRoomId(),
        t.getGoalTitle(),
        t.getTitle(),
        t.getStatus(),
        t.getAssigneeAgent(),
        t.getSortNo(),
        t.getCreatedAt(),
        t.getUpdatedAt());
  }
}
