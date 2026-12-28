package com.groupchat.thesis.defect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.groupchat.thesis.defect.dto.AcceptanceRequest;
import com.groupchat.thesis.defect.dto.DefectCreateRequest;
import com.groupchat.thesis.defect.dto.DefectResponse;
import com.groupchat.thesis.defect.dto.DefectUpdateRequest;
import com.groupchat.thesis.defect.dto.StartRequest;
import com.groupchat.thesis.defect.dto.TriageRequest;
import com.groupchat.thesis.domain.entity.Defect;
import com.groupchat.thesis.domain.entity.Project;
import com.groupchat.thesis.domain.mapper.DefectMapper;
import com.groupchat.thesis.domain.mapper.ProjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DefectServiceTest {

  @Mock
  DefectMapper defects;

  @Mock
  ProjectMapper projects;

  DefectService service;

  @BeforeEach
  void setUp() {
    service = new DefectService(defects, projects);
  }

  private static Defect defect(long id, DefectStatus status, Long assigneeId) {
    Defect d = new Defect();
    d.setId(id);
    d.setProjectId(1L);
    d.setTitle("登录失败");
    d.setDescription("点击登录无响应");
    d.setSeverity("MAJOR");
    d.setStatus(status.name());
    d.setReporterId(7L);
    d.setAssigneeId(assigneeId);
    return d;
  }

  @Test
  void createDefaultsToPendingTriage() {
    Project project = new Project();
    project.setId(1L);
    when(projects.selectById(1L)).thenReturn(project);
    when(defects.insert(any(Defect.class))).thenReturn(1);

    DefectResponse created = service.create(1L,
        new DefectCreateRequest("登录失败", "点击登录无响应", 7L, null, null, null, "auth"));

    assertEquals("PENDING_TRIAGE", created.status());
    assertEquals("待分诊", created.statusLabel());
    assertEquals("MAJOR", created.severity());
    assertEquals("auth", created.moduleName());
  }

  @Test
  void createRejectsUnknownProject() {
    when(projects.selectById(9L)).thenReturn(null);
    assertThrows(IllegalArgumentException.class, () -> service.create(9L,
        new DefectCreateRequest("x", "y", 7L, null, null, null, null)));
    verify(defects, never()).insert(any(Defect.class));
  }

  @Test
  void triageRequiresAssignee() {
    when(defects.selectById(5L)).thenReturn(defect(5L, DefectStatus.PENDING_TRIAGE, null));

    assertThrows(IllegalArgumentException.class,
        () -> service.triage(5L, new TriageRequest(null, null, null, null, null)));
    verify(defects, never()).updateById(any(Defect.class));
  }

  @Test
  void triageAdoptsOrOverridesSuggestionAndTransitions() {
    when(defects.selectById(5L)).thenReturn(defect(5L, DefectStatus.PENDING_TRIAGE, null));

    DefectResponse result = service.triage(5L,
        new TriageRequest("critical", "order", 3L, "采纳并改派", null));

    assertEquals("TRIAGED", result.status());
    assertEquals("已分诊", result.statusLabel());
    assertEquals("CRITICAL", result.severity());
    assertEquals("order", result.moduleName());
    assertEquals(3L, result.assigneeId());
    assertEquals("采纳并改派", result.triageNote());
    verify(defects).updateById(any(Defect.class));
  }

  @Test
  void illegalTransitionIsRejected() {
    when(defects.selectById(5L)).thenReturn(defect(5L, DefectStatus.PENDING_TRIAGE, 3L));

    IllegalStateException error = assertThrows(IllegalStateException.class,
        () -> service.accept(5L, null));
    assertTrue(error.getMessage().contains("待分诊"));
    assertTrue(error.getMessage().contains("已关闭"));
  }

  @Test
  void fullLifecycleRejectThenRework() {
    Defect d = defect(5L, DefectStatus.PENDING_ACCEPTANCE, 3L);
    when(defects.selectById(5L)).thenReturn(d);

    DefectResponse rejected = service.reject(5L, new AcceptanceRequest("回归未通过"));
    assertEquals("REJECTED", rejected.status());
    assertTrue(rejected.triageNote().contains("驳回原因：回归未通过"));

    DefectResponse reworking = service.rework(5L);
    assertEquals("IN_PROGRESS", reworking.status());

    DefectResponse submitted = service.submitAcceptance(5L);
    assertEquals("PENDING_ACCEPTANCE", submitted.status());

    DefectResponse closed = service.accept(5L, new AcceptanceRequest("通过"));
    assertEquals("CLOSED", closed.status());
    assertTrue(closed.closedAt() != null);
  }

  @Test
  void startRequiresAssigneeAndMovesToInProgress() {
    Defect d = defect(5L, DefectStatus.TRIAGED, null);
    when(defects.selectById(5L)).thenReturn(d);
    assertThrows(IllegalArgumentException.class, () -> service.start(5L, new StartRequest(null)));

    DefectResponse started = service.start(5L, new StartRequest(8L));
    assertEquals("IN_PROGRESS", started.status());
    assertEquals(8L, started.assigneeId());
  }

  @Test
  void closedDefectCannotBeUpdated() {
    when(defects.selectById(5L)).thenReturn(defect(5L, DefectStatus.CLOSED, 3L));
    assertThrows(IllegalStateException.class,
        () -> service.update(5L, new DefectUpdateRequest("新标题", null, null, null, null, null)));
  }

  @Test
  void deleteOnlyAllowedBeforeTriage() {
    when(defects.selectById(5L)).thenReturn(defect(5L, DefectStatus.TRIAGED, 3L));
    assertThrows(IllegalStateException.class, () -> service.delete(5L));

    when(defects.selectById(6L)).thenReturn(defect(6L, DefectStatus.PENDING_TRIAGE, null));
    service.delete(6L);
    verify(defects).deleteById(6L);
  }
}
