package com.groupchat.thesis.defect;

/** 缺陷状态（与选题方案的缺陷状态机一致）。 */
public enum DefectStatus {
  PENDING_TRIAGE("待分诊"),
  TRIAGED("已分诊"),
  IN_PROGRESS("处理中"),
  PENDING_ACCEPTANCE("待验收"),
  CLOSED("已关闭"),
  REJECTED("已打回");

  private final String label;

  DefectStatus(String label) {
    this.label = label;
  }

  public String label() {
    return label;
  }
}
