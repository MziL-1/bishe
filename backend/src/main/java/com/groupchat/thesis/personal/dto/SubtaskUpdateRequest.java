package com.groupchat.thesis.personal.dto;

public record SubtaskUpdateRequest(
    String title,
    String status,
    String assigneeAgent,
    Integer sortNo) {
}
