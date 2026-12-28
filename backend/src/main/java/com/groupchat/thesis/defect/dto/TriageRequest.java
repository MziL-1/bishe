package com.groupchat.thesis.defect.dto;

/** 负责人一键裁决：采纳或修改 Agent 建议后进入「已分诊」。 */
public record TriageRequest(
    String severity,
    String moduleName,
    Long assigneeId,
    String triageNote,
    String aiSuggestion) {
}
