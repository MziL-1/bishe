package com.groupchat.thesis.sse;

import java.util.ArrayList;
import java.util.List;

/**
 * Minimal SSE line parser (one {@code data:} payload per blank-line frame).
 * Comment lines ({@code : connected}) and other fields are ignored; multiple
 * {@code data:} lines inside one frame are joined with {@code \n}.
 */
public final class SseParser {

  private final StringBuilder data = new StringBuilder();

  /** Feed one line; returns complete payloads finished by this line (usually 0 or 1). */
  public List<String> feed(String line) {
    if (line == null) {
      return List.of();
    }
    String current = line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
    if (current.isEmpty()) {
      if (data.length() == 0) {
        return List.of();
      }
      String payload = data.toString();
      data.setLength(0);
      List<String> out = new ArrayList<>(1);
      out.add(payload);
      return out;
    }
    if (current.startsWith(":")) {
      return List.of();
    }
    if (current.startsWith("data:")) {
      String value = current.substring(5);
      if (value.startsWith(" ")) {
        value = value.substring(1);
      }
      if (data.length() > 0) {
        data.append('\n');
      }
      data.append(value);
    }
    return List.of();
  }
}
