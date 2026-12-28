package com.groupchat.thesis.sse;

import com.groupchat.thesis.bridge.GroupChatProperties;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Relays Node's {@code /api/events} SSE stream to browser clients at
 * {@code /api/events}. Reconnects with a fixed backoff; Node being down never
 * blocks the business backend (subscribers simply wait for events).
 */
@Component
public class GroupChatEventRelay {

  private static final Logger log = LoggerFactory.getLogger(GroupChatEventRelay.class);
  private static final long RECONNECT_DELAY_MS = 2_000L;

  private final GroupChatProperties props;
  private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
  private volatile boolean running = true;
  private Thread worker;

  public GroupChatEventRelay(GroupChatProperties props) {
    this.props = props;
  }

  @PostConstruct
  public void start() {
    worker = new Thread(this::loop, "groupchat-sse-relay");
    worker.setDaemon(true);
    worker.start();
  }

  public SseEmitter subscribe() {
    SseEmitter emitter = new SseEmitter(0L);
    emitters.add(emitter);
    Runnable remove = () -> emitters.remove(emitter);
    emitter.onCompletion(remove);
    emitter.onTimeout(remove);
    emitter.onError(error -> remove.run());
    return emitter;
  }

  private void loop() {
    HttpClient client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build();
    while (running) {
      try {
        String url = props.normalizedBaseUrl() + "/api/events";
        String token = props.normalizedToken();
        if (token != null) {
          url += "?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
            .header("Accept", "text/event-stream")
            .GET()
            .build();
        HttpResponse<Stream<String>> response =
            client.send(request, HttpResponse.BodyHandlers.ofLines());
        if (response.statusCode() != 200) {
          log.debug("Node SSE returned HTTP {}", response.statusCode());
        } else {
          SseParser parser = new SseParser();
          try (Stream<String> lines = response.body()) {
            Iterator<String> iterator = lines.iterator();
            while (running && iterator.hasNext()) {
              for (String payload : parser.feed(iterator.next())) {
                broadcast(payload);
              }
            }
          }
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return;
      } catch (Exception e) {
        if (running) {
          log.debug("Node SSE unavailable: {}", e.getMessage());
        }
      }
      if (running) {
        try {
          Thread.sleep(RECONNECT_DELAY_MS);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          return;
        }
      }
    }
  }

  private void broadcast(String payload) {
    for (SseEmitter emitter : emitters) {
      try {
        emitter.send(SseEmitter.event().data(payload));
      } catch (Exception e) {
        emitters.remove(emitter);
      }
    }
  }

  @PreDestroy
  public void stop() {
    running = false;
    if (worker != null) {
      worker.interrupt();
    }
    for (SseEmitter emitter : emitters) {
      try {
        emitter.complete();
      } catch (Exception ignored) {
        // already closed
      }
    }
    emitters.clear();
  }
}
