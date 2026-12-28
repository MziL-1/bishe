package com.groupchat.thesis.defect;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 缺陷状态机：待分诊 → 已分诊 → 处理中 → 待验收 → 已关闭 | 已打回。
 *
 * 规则：Agent 只给分诊建议，状态流转只能由业务层（人工裁决/验收）触发；
 * 打回后可重新进入处理中。
 */
public final class DefectStateMachine {

  private static final Map<DefectStatus, Set<DefectStatus>> NEXT =
      new EnumMap<>(DefectStatus.class);

  static {
    NEXT.put(DefectStatus.PENDING_TRIAGE, EnumSet.of(DefectStatus.TRIAGED));
    NEXT.put(DefectStatus.TRIAGED, EnumSet.of(DefectStatus.IN_PROGRESS));
    NEXT.put(DefectStatus.IN_PROGRESS, EnumSet.of(DefectStatus.PENDING_ACCEPTANCE));
    NEXT.put(DefectStatus.PENDING_ACCEPTANCE,
        EnumSet.of(DefectStatus.CLOSED, DefectStatus.REJECTED));
    NEXT.put(DefectStatus.REJECTED, EnumSet.of(DefectStatus.IN_PROGRESS));
    NEXT.put(DefectStatus.CLOSED, EnumSet.noneOf(DefectStatus.class));
  }

  private DefectStateMachine() {
  }

  public static boolean canTransition(DefectStatus from, DefectStatus to) {
    if (from == null || to == null) {
      return false;
    }
    return NEXT.getOrDefault(from, Set.of()).contains(to);
  }

  public static DefectStatus transition(DefectStatus from, DefectStatus to) {
    if (!canTransition(from, to)) {
      throw new IllegalStateException(
          "非法缺陷状态流转：" + (from == null ? "null" : from.label())
              + " → " + (to == null ? "null" : to.label()));
    }
    return to;
  }
}
