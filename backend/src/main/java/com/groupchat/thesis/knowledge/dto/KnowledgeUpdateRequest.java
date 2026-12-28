package com.groupchat.thesis.knowledge.dto;

import jakarta.validation.constraints.Size;

public record KnowledgeUpdateRequest(
    String kind,
    @Size(max = 128) String title,
    String content,
    @Size(max = 64) String moduleName,
    @Size(max = 64) String ownerName) {
}
