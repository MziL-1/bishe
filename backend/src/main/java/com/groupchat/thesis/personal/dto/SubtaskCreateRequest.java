package com.groupchat.thesis.personal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubtaskCreateRequest(
    @NotBlank @Size(max = 200) String title,
    @Size(max = 64) String assigneeAgent,
    Integer sortNo) {
}
