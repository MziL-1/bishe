package com.groupchat.thesis.defect.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DefectCreateRequest(
    @NotBlank @Size(max = 200) String title,
    @NotBlank String description,
    @NotNull Long reporterId,
    Long versionId,
    String severity,
    Long assigneeId,
    @Size(max = 64) String moduleName) {
}
