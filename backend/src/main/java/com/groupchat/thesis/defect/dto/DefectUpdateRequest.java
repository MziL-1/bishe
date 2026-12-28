package com.groupchat.thesis.defect.dto;

public record DefectUpdateRequest(
    String title,
    String description,
    String severity,
    Long versionId,
    Long assigneeId,
    String moduleName) {
}
