package com.groupchat.thesis.defect;

import com.groupchat.thesis.common.ApiResponse;
import com.groupchat.thesis.defect.dto.AcceptanceRequest;
import com.groupchat.thesis.defect.dto.DefectCreateRequest;
import com.groupchat.thesis.defect.dto.DefectResponse;
import com.groupchat.thesis.defect.dto.DefectUpdateRequest;
import com.groupchat.thesis.defect.dto.StartRequest;
import com.groupchat.thesis.defect.dto.SuggestionRequest;
import com.groupchat.thesis.defect.dto.TriageRequest;
import com.groupchat.thesis.room.RoomBindingService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DefectController {

  private final DefectService service;
  private final RoomBindingService rooms;

  public DefectController(DefectService service, RoomBindingService rooms) {
    this.service = service;
    this.rooms = rooms;
  }

  @GetMapping("/projects/{projectId}/defects")
  public ApiResponse<List<DefectResponse>> list(
      @PathVariable Long projectId,
      @RequestParam(required = false) String status) {
    return ApiResponse.ok(service.list(projectId, status));
  }

  @PostMapping("/projects/{projectId}/defects")
  public ApiResponse<DefectResponse> create(
      @PathVariable Long projectId,
      @Valid @RequestBody DefectCreateRequest req) {
    return ApiResponse.ok(service.create(projectId, req));
  }

  @GetMapping("/defects/{id}")
  public ApiResponse<DefectResponse> get(@PathVariable Long id) {
    return ApiResponse.ok(service.get(id));
  }

  @PatchMapping("/defects/{id}")
  public ApiResponse<DefectResponse> update(
      @PathVariable Long id,
      @RequestBody DefectUpdateRequest req) {
    return ApiResponse.ok(service.update(id, req));
  }

  @DeleteMapping("/defects/{id}")
  public ApiResponse<Void> delete(@PathVariable Long id) {
    service.delete(id);
    return ApiResponse.ok();
  }

  @PostMapping("/defects/{id}/suggestion")
  public ApiResponse<DefectResponse> suggestion(
      @PathVariable Long id,
      @Valid @RequestBody SuggestionRequest req) {
    return ApiResponse.ok(service.saveSuggestion(id, req));
  }

  /** 从缺陷房间的 Agent 回复中同步预分诊建议；只写建议不改状态。 */
  @PostMapping("/defects/{id}/suggestion/sync")
  public ApiResponse<DefectResponse> syncSuggestion(@PathVariable Long id) {
    String suggestion = rooms.latestAgentSuggestion("defect-" + id);
    if (suggestion == null || suggestion.isBlank()) {
      throw new IllegalStateException("房间中还没有 Agent 预分诊建议");
    }
    return ApiResponse.ok(service.saveSuggestion(id, new SuggestionRequest(suggestion)));
  }

  @PostMapping("/defects/{id}/triage")
  public ApiResponse<DefectResponse> triage(
      @PathVariable Long id,
      @RequestBody(required = false) TriageRequest req) {
    return ApiResponse.ok(service.triage(id, req));
  }

  @PostMapping("/defects/{id}/start")
  public ApiResponse<DefectResponse> start(
      @PathVariable Long id,
      @RequestBody(required = false) StartRequest req) {
    return ApiResponse.ok(service.start(id, req));
  }

  @PostMapping("/defects/{id}/submit-acceptance")
  public ApiResponse<DefectResponse> submitAcceptance(@PathVariable Long id) {
    return ApiResponse.ok(service.submitAcceptance(id));
  }

  @PostMapping("/defects/{id}/accept")
  public ApiResponse<DefectResponse> accept(
      @PathVariable Long id,
      @RequestBody(required = false) AcceptanceRequest req) {
    return ApiResponse.ok(service.accept(id, req));
  }

  @PostMapping("/defects/{id}/reject")
  public ApiResponse<DefectResponse> reject(
      @PathVariable Long id,
      @RequestBody(required = false) AcceptanceRequest req) {
    return ApiResponse.ok(service.reject(id, req));
  }

  @PostMapping("/defects/{id}/rework")
  public ApiResponse<DefectResponse> rework(@PathVariable Long id) {
    return ApiResponse.ok(service.rework(id));
  }
}
