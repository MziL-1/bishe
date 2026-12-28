package com.groupchat.thesis.defect.dto;

/** 开发认领并开始处理；assigneeId 可空（沿用分诊时指派的人）。 */
public record StartRequest(Long assigneeId) {
}
