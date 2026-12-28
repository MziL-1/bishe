package com.groupchat.thesis.defect;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.groupchat.thesis.defect.dto.AcceptanceRequest;
import com.groupchat.thesis.defect.dto.DefectCreateRequest;
import com.groupchat.thesis.defect.dto.DefectResponse;
import com.groupchat.thesis.defect.dto.DefectUpdateRequest;
import com.groupchat.thesis.defect.dto.StartRequest;
import com.groupchat.thesis.defect.dto.SuggestionRequest;
import com.groupchat.thesis.defect.dto.TriageRequest;
import com.groupchat.thesis.domain.entity.Defect;
import com.groupchat.thesis.domain.mapper.DefectMapper;
import com.groupchat.thesis.domain.mapper.ProjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 缺陷业务：CRUD + 状态机流转。Agent 只给建议，状态流转只由人工裁决/验收触发。 */
@Service
public class DefectService {

  private static final Set<String> SEVERITIES =
      Set.of("BLOCKER", "CRITICAL", "MAJOR", "MINOR", "TRIVIAL");

  private final DefectMapper defects;
  private final ProjectMapper projects;

  public DefectService(DefectMapper defects, ProjectMapper projects) {
    this.defects = defects;
    this.projects = projects;
  }

  public List<DefectResponse> list(Long projectId, String status) {
    LambdaQueryWrapper<Defect> query = Wrappers.lambdaQuery(Defect.class)
        .eq(Defect::getProjectId, projectId)
        .orderByDesc(Defect::getCreatedAt);
    if (status != null && !status.isBlank()) {
      query.eq(Defect::getStatus, normalizeStatus(status).name());
    }
    return defects.selectList(query).stream().map(DefectResponse::from).toList();
  }

  public DefectResponse get(Long id) {
    return DefectResponse.from(require(id));
  }

  @Transactional
  public DefectResponse create(Long projectId, DefectCreateRequest req) {
    if (projects.selectById(projectId) == null) {
      throw new IllegalArgumentException("项目不存在：" + projectId);
    }
    LocalDateTime now = LocalDateTime.now();
    Defect d = new Defect();
    d.setProjectId(projectId);
    d.setVersionId(req.versionId());
    d.setTitle(req.title().trim());
    d.setDescription(req.description());
    d.setSeverity(normalizeSeverity(req.severity(), "MAJOR"));
    d.setStatus(DefectStatus.PENDING_TRIAGE.name());
    d.setReporterId(req.reporterId());
    d.setAssigneeId(req.assigneeId());
    d.setModuleName(trimToNull(req.moduleName()));
    d.setCreatedAt(now);
    d.setUpdatedAt(now);
    defects.insert(d);
    return DefectResponse.from(d);
  }

  @Transactional
  public DefectResponse update(Long id, DefectUpdateRequest req) {
    Defect d = require(id);
    if (DefectStatus.CLOSED.name().equals(d.getStatus())) {
      throw new IllegalStateException("已关闭缺陷不可修改");
    }
    if (req.title() != null) {
      if (req.title().isBlank()) {
        throw new IllegalArgumentException("标题不能为空");
      }
      d.setTitle(req.title().trim());
    }
    if (req.description() != null) {
      if (req.description().isBlank()) {
        throw new IllegalArgumentException("描述不能为空");
      }
      d.setDescription(req.description());
    }
    if (req.severity() != null) {
      d.setSeverity(normalizeSeverity(req.severity(), d.getSeverity()));
    }
    if (req.versionId() != null) {
      d.setVersionId(req.versionId());
    }
    if (req.assigneeId() != null) {
      d.setAssigneeId(req.assigneeId());
    }
    if (req.moduleName() != null) {
      d.setModuleName(trimToNull(req.moduleName()));
    }
    d.setUpdatedAt(LocalDateTime.now());
    defects.updateById(d);
    return DefectResponse.from(d);
  }

  @Transactional
  public DefectResponse saveSuggestion(Long id, SuggestionRequest req) {
    Defect d = require(id);
    if (!DefectStatus.PENDING_TRIAGE.name().equals(d.getStatus())) {
      throw new IllegalStateException("只有待分诊缺陷可保存分诊建议");
    }
    d.setAiSuggestion(req.aiSuggestion());
    d.setUpdatedAt(LocalDateTime.now());
    defects.updateById(d);
    return DefectResponse.from(d);
  }

  /** 负责人一键裁决：可采纳或覆盖建议，流转 待分诊 → 已分诊。 */
  @Transactional
  public DefectResponse triage(Long id, TriageRequest req) {
    Defect d = require(id);
    if (req != null) {
      if (req.severity() != null) {
        d.setSeverity(normalizeSeverity(req.severity(), d.getSeverity()));
      }
      if (req.moduleName() != null) {
        d.setModuleName(trimToNull(req.moduleName()));
      }
      if (req.assigneeId() != null) {
        d.setAssigneeId(req.assigneeId());
      }
      if (req.triageNote() != null) {
        d.setTriageNote(trimToNull(req.triageNote()));
      }
      if (req.aiSuggestion() != null && !req.aiSuggestion().isBlank()) {
        d.setAiSuggestion(req.aiSuggestion());
      }
    }
    if (d.getAssigneeId() == null) {
      throw new IllegalArgumentException("分诊必须指派处理人");
    }
    return move(d, DefectStatus.TRIAGED, null);
  }

  @Transactional
  public DefectResponse start(Long id, StartRequest req) {
    Defect d = require(id);
    if (req != null && req.assigneeId() != null) {
      d.setAssigneeId(req.assigneeId());
    }
    if (d.getAssigneeId() == null) {
      throw new IllegalArgumentException("开始处理前必须指派处理人");
    }
    return move(d, DefectStatus.IN_PROGRESS, null);
  }

  @Transactional
  public DefectResponse submitAcceptance(Long id) {
    Defect d = require(id);
    return move(d, DefectStatus.PENDING_ACCEPTANCE, null);
  }

  @Transactional
  public DefectResponse accept(Long id, AcceptanceRequest req) {
    Defect d = require(id);
    return move(d, DefectStatus.CLOSED, req == null ? null : req.note());
  }

  @Transactional
  public DefectResponse reject(Long id, AcceptanceRequest req) {
    Defect d = require(id);
    String note = req == null ? null : trimToNull(req.note());
    if (note != null) {
      String existing = d.getTriageNote();
      d.setTriageNote(existing == null || existing.isBlank()
          ? "驳回原因：" + note
          : existing + "；驳回原因：" + note);
    }
    return move(d, DefectStatus.REJECTED, null);
  }

  @Transactional
  public DefectResponse rework(Long id) {
    Defect d = require(id);
    return move(d, DefectStatus.IN_PROGRESS, null);
  }

  @Transactional
  public void delete(Long id) {
    Defect d = require(id);
    if (!DefectStatus.PENDING_TRIAGE.name().equals(d.getStatus())) {
      throw new IllegalStateException("只有待分诊缺陷可删除");
    }
    defects.deleteById(id);
  }

  private DefectResponse move(Defect d, DefectStatus target, String note) {
    DefectStatus from = DefectStatus.valueOf(d.getStatus());
    DefectStateMachine.transition(from, target);
    d.setStatus(target.name());
    LocalDateTime now = LocalDateTime.now();
    d.setUpdatedAt(now);
    if (target == DefectStatus.CLOSED) {
      d.setClosedAt(now);
    }
    if (note != null && !note.isBlank()) {
      d.setTriageNote(note.trim());
    }
    defects.updateById(d);
    return DefectResponse.from(d);
  }

  private Defect require(Long id) {
    Defect d = defects.selectById(id);
    if (d == null) {
      throw new IllegalArgumentException("缺陷不存在：" + id);
    }
    return d;
  }

  private static String normalizeSeverity(String raw, String fallback) {
    if (raw == null || raw.isBlank()) {
      return fallback;
    }
    String severity = raw.trim().toUpperCase(Locale.ROOT);
    if (!SEVERITIES.contains(severity)) {
      throw new IllegalArgumentException("未知严重度：" + raw);
    }
    return severity;
  }

  private static DefectStatus normalizeStatus(String raw) {
    try {
      return DefectStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("未知缺陷状态：" + raw);
    }
  }

  private static String trimToNull(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
