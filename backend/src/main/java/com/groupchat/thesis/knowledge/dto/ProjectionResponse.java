package com.groupchat.thesis.knowledge.dto;

/** 投影结果：写入了哪个房间、投影了多少条知识。 */
public record ProjectionResponse(String roomId, int notes) {
}
