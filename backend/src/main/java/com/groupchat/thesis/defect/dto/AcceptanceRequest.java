package com.groupchat.thesis.defect.dto;

/** 验收意见：通过时 note 可空，打回时 note 作为驳回原因。 */
public record AcceptanceRequest(String note) {
}
