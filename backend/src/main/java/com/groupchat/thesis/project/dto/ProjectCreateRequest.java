package com.groupchat.thesis.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProjectCreateRequest(
    @NotBlank @Size(max = 128) String name,
    String description,
    @Size(max = 255) String repoUrl,
    @Size(max = 255) String techStack) {
}
