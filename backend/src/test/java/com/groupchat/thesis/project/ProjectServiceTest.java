package com.groupchat.thesis.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

  @Mock ProjectMapper projects;
  @Mock ProjectVersionMapper versions;
  @Mock ProjectKnowledgeMapper knowledge;
  @Mock DefectMapper defects;
  @Mock CollaborationRoomMapper rooms;

  ProjectService service;

  @BeforeEach
  void setUp() {
    service = new ProjectService(projects, versions, knowledge, defects, rooms);
  }

  private static final AuthUser LEAD =
      new AuthUser(3L, "lead", "负责人", List.of("PROJECT_OWNER"));
  private static final AuthUser ADMIN =
      new AuthUser(1L, "admin", "管理员", List.of("ADMIN"));
  private static final AuthUser OTHER =
      new AuthUser(9L, "other", "其他人", List.of("DEVELOPER"));

  private static Project project(long id, long ownerId) {
    Project p = new Project();
    p.setId(id);
    p.setName("雾钟小游戏");
    p.setOwnerId(ownerId);
    p.setStatus("ACTIVE");
    return p;
  }

  @Test
  void createSetsOwnerAndActiveStatus() {
    doAnswer(
            invocation -> {
              ((Project) invocation.getArgument(0)).setId(42L);
              return 1;
            })
        .when(projects)
        .insert(any(Project.class));

    ProjectResponse response =
        service.create(
            new ProjectCreateRequest("雾钟小游戏", "描述", "https://repo", "Java 21"), LEAD);

    assertEquals(42L, response.id());
    assertEquals(3L, response.ownerId());
    assertEquals("ACTIVE", response.status());
  }

  @Test
  void updateRequiresOwnerOrAdmin() {
    when(projects.selectById(1L)).thenReturn(project(1L, 3L));
    assertThrows(
        IllegalStateException.class,
        () -> service.update(1L, new ProjectUpdateRequest("新名", null, null, null, null), OTHER));

    ProjectResponse updated =
        service.update(1L, new ProjectUpdateRequest("新名", null, null, null, "ARCHIVED"), ADMIN);
    assertEquals("新名", updated.name());
    assertEquals("ARCHIVED", updated.status());
  }

  @Test
  void deleteRejectsWhenDefectsExistAndCleansChildrenOtherwise() {
    when(projects.selectById(1L)).thenReturn(project(1L, 3L));
    when(defects.selectCount(any())).thenReturn(2L);
    assertThrows(IllegalStateException.class, () -> service.delete(1L, LEAD));
    verify(projects, never()).deleteById(1L);

    when(defects.selectCount(any())).thenReturn(0L);
    service.delete(1L, LEAD);
    verify(versions).delete(any());
    verify(knowledge).delete(any());
    verify(rooms).delete(any());
    verify(projects).deleteById(1L);
  }

  @Test
  void versionCreateRejectsDuplicateName() {
    when(projects.selectById(1L)).thenReturn(project(1L, 3L));
    when(versions.selectCount(any())).thenReturn(1L);
    assertThrows(
        IllegalStateException.class,
        () -> service.createVersion(1L, new VersionRequest("v1.2", null), LEAD));

    when(versions.selectCount(any())).thenReturn(0L);
    doAnswer(
            invocation -> {
              ((ProjectVersion) invocation.getArgument(0)).setId(5L);
              return 1;
            })
        .when(versions)
        .insert(any(ProjectVersion.class));
    assertEquals("PLANNED", service.createVersion(1L, new VersionRequest("v1.2", null), LEAD).status());
  }

  @Test
  void versionDeleteRejectsWhenReferencedByDefect() {
    ProjectVersion version = new ProjectVersion();
    version.setId(5L);
    version.setProjectId(1L);
    version.setName("v1.2");
    when(versions.selectById(5L)).thenReturn(version);
    when(projects.selectById(1L)).thenReturn(project(1L, 3L));
    when(defects.selectCount(any())).thenReturn(1L);
    assertThrows(IllegalStateException.class, () -> service.deleteVersion(5L, LEAD));
    verify(versions, never()).deleteById(5L);
  }
}
