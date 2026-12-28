package com.groupchat.thesis.personal.dto;

import java.time.LocalDateTime;

public record PersonalGoalResponse(
    String roomId,
    String goalTitle,
    Long ownerUserId,
    LocalDateTime createdAt,
    long taskTotal,
    long taskDone) {
}
