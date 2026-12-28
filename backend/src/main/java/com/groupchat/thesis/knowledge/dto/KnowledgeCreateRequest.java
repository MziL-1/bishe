package com.groupchat.thesis.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 项目知识库条目：建档时沉淀项目上下文（Agent 预分诊前读取）。 */
public record KnowledgeCreateRequest(
    @NotBlank String kind,
    @NotBlank @Size(max = 128) String title,
    @NotBlank String content,
    @Size(max = 64) String moduleName,
    @Size(max = 64) String ownerName) {
}
