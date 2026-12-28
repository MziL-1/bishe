package com.groupchat.thesis.personal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 个人协作空间：建目标，自动挂 `goal-<userId>-<ts>` 房间。 */
public record GoalCreateRequest(@NotBlank @Size(max = 200) String title) {
}
