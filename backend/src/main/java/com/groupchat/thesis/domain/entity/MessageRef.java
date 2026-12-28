package com.groupchat.thesis.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/** message_ref 表实体。 */
@TableName("message_ref")
public class MessageRef {

  @TableId(type = IdType.AUTO)
  private Long id;
  private String roomId;
  private String nodeMessageId;
  private String sender;
  private String kind;
  private Integer roundNo;
  private Integer late;
  private Integer retracted;
  private String textExcerpt;
  private LocalDateTime sentAt;

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getRoomId() {
    return roomId;
  }

  public void setRoomId(String roomId) {
    this.roomId = roomId;
  }

  public String getNodeMessageId() {
    return nodeMessageId;
  }

  public void setNodeMessageId(String nodeMessageId) {
    this.nodeMessageId = nodeMessageId;
  }

  public String getSender() {
    return sender;
  }

  public void setSender(String sender) {
    this.sender = sender;
  }

  public String getKind() {
    return kind;
  }

  public void setKind(String kind) {
    this.kind = kind;
  }

  public Integer getRoundNo() {
    return roundNo;
  }

  public void setRoundNo(Integer roundNo) {
    this.roundNo = roundNo;
  }

  public Integer getLate() {
    return late;
  }

  public void setLate(Integer late) {
    this.late = late;
  }

  public Integer getRetracted() {
    return retracted;
  }

  public void setRetracted(Integer retracted) {
    this.retracted = retracted;
  }

  public String getTextExcerpt() {
    return textExcerpt;
  }

  public void setTextExcerpt(String textExcerpt) {
    this.textExcerpt = textExcerpt;
  }

  public LocalDateTime getSentAt() {
    return sentAt;
  }

  public void setSentAt(LocalDateTime sentAt) {
    this.sentAt = sentAt;
  }
}
