package com.groupchat.thesis.sse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SseParserTest {

  private static List<String> feedAll(SseParser parser, String... lines) {
    List<String> out = new ArrayList<>();
    for (String line : lines) {
      out.addAll(parser.feed(line));
    }
    return out;
  }

  @Test
  void ignoresCommentsAndBlankFrames() {
    SseParser parser = new SseParser();
    assertTrue(feedAll(parser, ": connected", "", "", "event: message", "").isEmpty());
  }

  @Test
  void emitsOnePayloadPerBlankLineTerminatedFrame() {
    SseParser parser = new SseParser();
    List<String> out = feedAll(parser,
        "data: {\"type\":\"rows\",\"roomId\":\"defect:5\"}",
        "",
        "data: {\"type\":\"status\"}",
        "");
    assertEquals(List.of(
        "{\"type\":\"rows\",\"roomId\":\"defect:5\"}",
        "{\"type\":\"status\"}"), out);
  }

  @Test
  void joinsMultipleDataLinesAndStripsCr() {
    SseParser parser = new SseParser();
    List<String> out = feedAll(parser, "data: line1\r", "data: line2\r", "\r");
    assertEquals(List.of("line1\nline2"), out);
  }

  @Test
  void toleratesDataFieldWithoutSpace() {
    SseParser parser = new SseParser();
    assertEquals(List.of("{\"ok\":true}"),
        feedAll(parser, "data:{\"ok\":true}", ""));
  }
}
