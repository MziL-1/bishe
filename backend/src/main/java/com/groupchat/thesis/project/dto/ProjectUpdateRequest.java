package com.groupchat.thesis.project.dto;

import jakarta.validation.constraints.Size;

public record ProjectUpdateRequest(
    @Size(max = 128) String name,
    String description,
    @Size(max = 255) String repoUrl,
    @Size(max = 255) String techStack,
    String status) {
}
