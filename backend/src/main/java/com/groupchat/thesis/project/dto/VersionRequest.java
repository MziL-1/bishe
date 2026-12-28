package com.groupchat.thesis.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 版本创建/更新（更新时 name 可空表示不改）。 */
public record VersionRequest(@Size(max = 64) String name, String status) {
}
