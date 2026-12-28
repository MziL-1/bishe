package com.groupchat.thesis.room;

import com.groupchat.thesis.domain.entity.CollaborationRoom;
import java.time.LocalDateTime;

public record RoomBindingResponse(
    Long id,
    String roomId,
    String scopeType,
    Long projectId,
    Long defectId,
    String goalTitle,
    Long ownerUserId,
    LocalDateTime createdAt) {

  public static RoomBindingResponse from(CollaborationRoom room) {
    return new RoomBindingResponse(
        room.getId(),
        room.getRoomId(),
        room.getScopeType(),
        room.getProjectId(),
        room.getDefectId(),
        room.getGoalTitle(),
        room.getOwnerUserId(),
        room.getCreatedAt());
  }
}
