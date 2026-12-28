package com.groupchat.thesis.defect.dto;

import jakarta.validation.constraints.NotBlank;

/** 保存 Agent 的预分诊建议（JSON 字符串），只改建议不改状态。 */
public record SuggestionRequest(@NotBlank String aiSuggestion) {
}
