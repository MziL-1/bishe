package com.groupchat.thesis.room;

import com.groupchat.thesis.common.ApiResponse;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class RoomController {

  private final RoomBindingService service;

  public RoomController(RoomBindingService service) {
    this.service = service;
  }

  @PostMapping("/defects/{defectId}/room")
  public ApiResponse<RoomBindingResponse> bind(@PathVariable Long defectId) {
    return ApiResponse.ok(service.bindDefectRoom(defectId));
  }

  @GetMapping("/defects/{defectId}/room")
  public ApiResponse<RoomBindingResponse> get(@PathVariable Long defectId) {
    return ApiResponse.ok(service.getDefectRoom(defectId));
  }

  @GetMapping("/rooms/{roomId}")
  public ApiResponse<Map<String, Object>> snapshot(@PathVariable String roomId) {
    return ApiResponse.ok(service.snapshot(roomId));
  }

  @PostMapping("/rooms/{roomId}/messages")
  public ApiResponse<Map<String, Object>> sendMessage(
      @PathVariable String roomId,
      @RequestBody Map<String, Object> body) {
    return ApiResponse.ok(service.sendMessage(roomId, body));
  }

  @PostMapping("/rooms/{roomId}/retract")
  public ApiResponse<Void> retract(
      @PathVariable String roomId,
      @RequestBody Map<String, Object> body) {
    Object id = body == null ? null : body.get("id");
    service.retract(roomId, id instanceof String s ? s : null);
    return ApiResponse.ok();
  }
}
