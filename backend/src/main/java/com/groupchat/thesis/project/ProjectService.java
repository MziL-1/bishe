package com.groupchat.thesis.project;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.groupchat.thesis.auth.AuthUser;
import com.groupchat.thesis.domain.entity.CollaborationRoom;
import com.groupchat.thesis.domain.entity.Defect;
import com.groupchat.thesis.domain.entity.Project;
import com.groupchat.thesis.domain.entity.ProjectKnowledge;
import com.groupchat.thesis.domain.entity.ProjectVersion;
import com.groupchat.thesis.domain.mapper.CollaborationRoomMapper;
import com.groupchat.thesis.domain.mapper.DefectMapper;
import com.groupchat.thesis.domain.mapper.ProjectKnowledgeMapper;
import com.groupchat.thesis.domain.mapper.ProjectMapper;
import com.groupchat.thesis.domain.mapper.ProjectVersionMapper;
import com.groupchat.thesis.project.dto.ProjectCreateRequest;
import com.groupchat.thesis.project.dto.ProjectResponse;
import com.groupchat.thesis.project.dto.ProjectUpdateRequest;
import com.groupchat.thesis.project.dto.VersionRequest;
import com.groupchat.thesis.project.dto.VersionResponse;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 项目 / 版本 CRUD（建档第一步，负责人在此维护项目主数据）。 */
@Service
public class ProjectService {

  private static final Set<String> PROJECT_STATUS = Set.of("ACTIVE", "ARCHIVED");
  private static final Set<String> VERSION_STATUS = Set.of("PLANNED", "ACTIVE", "RELEASED");

  private final ProjectMapper projects;
  private final ProjectVersionMapper versions;
  private final ProjectKnowledgeMapper knowledge;
  private final DefectMapper defects;
  private final CollaborationRoomMapper rooms;

  public ProjectService(
      ProjectMapper projects,
      ProjectVersionMapper versions,
      ProjectKnowledgeMapper knowledge,
      DefectMapper defects,
      CollaborationRoomMapper rooms) {
    this.projects = projects;
    this.versions = versions;
    this.knowledge = knowledge;
    this.defects = defects;
    this.rooms = rooms;
  }

  public List<ProjectResponse> list() {
    return projects
        .selectList(
            Wrappers.lambdaQuery(Project.class).orderByDesc(Project::getCreatedAt))
        .stream()
        .map(ProjectResponse::from)
        .toList();
  }

  public ProjectResponse get(Long id) {
    return ProjectResponse.from(require(id));
  }

  @Transactional
  public ProjectResponse create(ProjectCreateRequest req, AuthUser user) {
    LocalDateTime now = LocalDateTime.now();
    Project project = new Project();
    project.setName(req.name().trim());
    project.setDescription(trimToNull(req.description()));
    project.setRepoUrl(trimToNull(req.repoUrl()));
    project.setTechStack(trimToNull(req.techStack()));
    project.setOwnerId(user.id());
    project.setStatus("ACTIVE");
    project.setCreatedAt(now);
    project.setUpdatedAt(now);
    projects.insert(project);
    return ProjectResponse.from(project);
  }

  @Transactional
  public ProjectResponse update(Long id, ProjectUpdateRequest req, AuthUser user) {
    Project project = require(id);
    requireOwnerOrAdmin(project, user);
    if (req.name() != null) {
      if (req.name().isBlank()) throw new IllegalArgumentException("项目名不能为空");
      project.setName(req.name().trim());
    }
    if (req.description() != null) project.setDescription(trimToNull(req.description()));
    if (req.repoUrl() != null) project.setRepoUrl(trimToNull(req.repoUrl()));
    if (req.techStack() != null) project.setTechStack(trimToNull(req.techStack()));
    if (req.status() != null) {
      String status = req.status().trim().toUpperCase();
      if (!PROJECT_STATUS.contains(status)) {
        throw new IllegalArgumentException("未知项目状态：" + req.status());
      }
      project.setStatus(status);
    }
    project.setUpdatedAt(LocalDateTime.now());
    projects.updateById(project);
    return ProjectResponse.from(project);
  }

  /** 删除项目：项目下仍有缺陷时拒绝，避免破坏缺陷外键与审计链。 */
  @Transactional
  public void delete(Long id, AuthUser user) {
    Project project = require(id);
    requireOwnerOrAdmin(project, user);
    Long defectCount =
        defects.selectCount(
            Wrappers.lambdaQuery(Defect.class).eq(Defect::getProjectId, id));
    if (defectCount != null && defectCount > 0) {
      throw new IllegalStateException("项目下存在缺陷，无法删除");
    }
    versions.delete(
        Wrappers.lambdaQuery(ProjectVersion.class).eq(ProjectVersion::getProjectId, id));
    knowledge.delete(
        Wrappers.lambdaQuery(ProjectKnowledge.class).eq(ProjectKnowledge::getProjectId, id));
    rooms.delete(
        Wrappers.lambdaQuery(CollaborationRoom.class).eq(CollaborationRoom::getProjectId, id));
    projects.deleteById(id);
  }

  public List<VersionResponse> listVersions(Long projectId) {
    require(projectId);
    return versions
        .selectList(
            Wrappers.lambdaQuery(ProjectVersion.class)
                .eq(ProjectVersion::getProjectId, projectId)
                .orderByAsc(ProjectVersion::getCreatedAt))
        .stream()
        .map(VersionResponse::from)
        .toList();
  }

  @Transactional
  public VersionResponse createVersion(Long projectId, VersionRequest req, AuthUser user) {
    Project project = require(projectId);
    requireOwnerOrAdmin(project, user);
    if (req.name() == null || req.name().isBlank()) {
      throw new IllegalArgumentException("版本名不能为空");
    }
    String name = req.name().trim();
    Long exists =
        versions.selectCount(
            Wrappers.lambdaQuery(ProjectVersion.class)
                .eq(ProjectVersion::getProjectId, projectId)
                .eq(ProjectVersion::getName, name));
    if (exists != null && exists > 0) {
      throw new IllegalStateException("版本已存在：" + name);
    }
    String status = normalizeVersionStatus(req.status(), "PLANNED");
    ProjectVersion version = new ProjectVersion();
    version.setProjectId(projectId);
    version.setName(name);
    version.setStatus(status);
    version.setCreatedAt(LocalDateTime.now());
    versions.insert(version);
    return VersionResponse.from(version);
  }

  @Transactional
  public VersionResponse updateVersion(Long id, VersionRequest req, AuthUser user) {
    ProjectVersion version = requireVersion(id);
    requireOwnerOrAdmin(require(version.getProjectId()), user);
    if (req.name() != null) {
      if (req.name().isBlank()) throw new IllegalArgumentException("版本名不能为空");
      version.setName(req.name().trim());
    }
    if (req.status() != null) {
      version.setStatus(normalizeVersionStatus(req.status(), version.getStatus()));
    }
    versions.updateById(version);
    return VersionResponse.from(version);
  }

  @Transactional
  public void deleteVersion(Long id, AuthUser user) {
    ProjectVersion version = requireVersion(id);
    requireOwnerOrAdmin(require(version.getProjectId()), user);
    Long usedBy =
        defects.selectCount(
            Wrappers.lambdaQuery(Defect.class).eq(Defect::getVersionId, id));
    if (usedBy != null && usedBy > 0) {
      throw new IllegalStateException("版本下存在缺陷，无法删除");
    }
    versions.deleteById(id);
  }

  private Project require(Long id) {
    Project project = projects.selectById(id);
    if (project == null) throw new IllegalArgumentException("项目不存在：" + id);
    return project;
  }

  private ProjectVersion requireVersion(Long id) {
    ProjectVersion version = versions.selectById(id);
    if (version == null) throw new IllegalArgumentException("版本不存在：" + id);
    return version;
  }

  private void requireOwnerOrAdmin(Project project, AuthUser user) {
    if (user == null) throw new IllegalStateException("未登录");
    if (user.hasRole("ADMIN")) return;
    if (project.getOwnerId() != null && project.getOwnerId().equals(user.id())) return;
    throw new IllegalStateException("只有项目负责人或管理员可以修改该项目");
  }

  private String normalizeVersionStatus(String raw, String fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    String status = raw.trim().toUpperCase();
    if (!VERSION_STATUS.contains(status)) {
      throw new IllegalArgumentException("未知版本状态：" + raw);
    }
    return status;
  }

  private static String trimToNull(String value) {
    if (value == null) return null;
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
