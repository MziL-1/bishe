package com.groupchat.thesis.defect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DefectStateMachineTest {

  @Test
  void allowsHappyPathFromTriageToClose() {
    assertEquals(DefectStatus.TRIAGED,
        DefectStateMachine.transition(DefectStatus.PENDING_TRIAGE, DefectStatus.TRIAGED));
    assertEquals(DefectStatus.IN_PROGRESS,
        DefectStateMachine.transition(DefectStatus.TRIAGED, DefectStatus.IN_PROGRESS));
    assertEquals(DefectStatus.PENDING_ACCEPTANCE,
        DefectStateMachine.transition(DefectStatus.IN_PROGRESS, DefectStatus.PENDING_ACCEPTANCE));
    assertEquals(DefectStatus.CLOSED,
        DefectStateMachine.transition(DefectStatus.PENDING_ACCEPTANCE, DefectStatus.CLOSED));
  }

  @Test
  void rejectionCanReturnToInProgressButClosedIsFinal() {
    assertTrue(DefectStateMachine.canTransition(
        DefectStatus.PENDING_ACCEPTANCE, DefectStatus.REJECTED));
    assertTrue(DefectStateMachine.canTransition(
        DefectStatus.REJECTED, DefectStatus.IN_PROGRESS));
    assertFalse(DefectStateMachine.canTransition(
        DefectStatus.CLOSED, DefectStatus.IN_PROGRESS));
    assertFalse(DefectStateMachine.canTransition(
        DefectStatus.PENDING_TRIAGE, DefectStatus.CLOSED));
  }

  @Test
  void rejectsIllegalTransitionWithReadableMessage() {
    IllegalStateException error = assertThrows(IllegalStateException.class,
        () -> DefectStateMachine.transition(DefectStatus.PENDING_TRIAGE, DefectStatus.CLOSED));
    assertTrue(error.getMessage().contains("待分诊"));
    assertTrue(error.getMessage().contains("已关闭"));
  }
}
