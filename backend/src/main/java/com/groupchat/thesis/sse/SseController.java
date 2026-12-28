package com.groupchat.thesis.sse;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api")
public class SseController {

  private final GroupChatEventRelay relay;

  public SseController(GroupChatEventRelay relay) {
    this.relay = relay;
  }

  /** 浏览器订阅 JavaWeb 的事件流（转发 Node /api/events 的 rows/notice/retract/status/rooms）。 */
  @GetMapping(path = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public SseEmitter events() {
    return relay.subscribe();
  }
}
