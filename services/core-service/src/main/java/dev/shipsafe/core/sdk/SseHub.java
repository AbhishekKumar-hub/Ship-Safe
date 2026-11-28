package dev.shipsafe.core.sdk;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Keeps the open SSE connections of the SDKs, grouped by environment, and pushes the new config to them.
 * Each event has id = config version. A browser sends that id back as Last-Event-ID when it reconnects,
 * so we can send a fresh snapshot only if something changed while it was away (catch-up).
 */
@Component
public class SseHub {

    private static final Logger log = LoggerFactory.getLogger(SseHub.class);

    private record Subscriber(Long orgId, Long environmentId, SseEmitter emitter) {
    }

    private final Map<Long, Set<Subscriber>> byEnvironment = new ConcurrentHashMap<>();
    private final SdkConfigService configService;

    public SseHub(SdkConfigService configService, MeterRegistry meters) {
        this.configService = configService;
        Gauge.builder("shipsafe.sse.connections", this, SseHub::connectionCount).register(meters);
    }

    /** sinceVersion is the version the SDK already has (null on its first connect). */
    public SseEmitter subscribe(Long orgId, Long environmentId, Long sinceVersion) {
        SseEmitter emitter = new SseEmitter(0L); // no timeout: heartbeats find dead connections
        Subscriber subscriber = new Subscriber(orgId, environmentId, emitter);
        // Register first, then read the snapshot, so a change in between is not missed.
        // The SDK ignores any event whose version is not newer than what it has.
        byEnvironment.computeIfAbsent(environmentId, id -> ConcurrentHashMap.newKeySet()).add(subscriber);
        Runnable remove = () -> remove(subscriber);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(e -> remove.run());

        send(subscriber, SseEmitter.event().comment("connected")); // makes the browser's "open" fire right away
        SdkConfigService.Result snapshot = configService.forEnvironment(orgId, environmentId, sinceVersion);
        if (!snapshot.notModified()) {
            send(subscriber, configEvent(snapshot));
        }
        return emitter;
    }

    /** Called when Redis says an environment changed. The snapshot is built once and sent to every subscriber. */
    public void broadcast(Long environmentId) {
        Set<Subscriber> subscribers = byEnvironment.get(environmentId);
        if (subscribers == null || subscribers.isEmpty()) {
            return;
        }
        Long orgId = subscribers.iterator().next().orgId(); // one environment belongs to one organization
        SseEmitter.SseEventBuilder event = configEvent(configService.forEnvironment(orgId, environmentId, null));
        subscribers.forEach(s -> send(s, event));
    }

    /** A comment line every 15 s keeps proxies from closing idle connections and reveals dead clients. */
    @Scheduled(fixedRateString = "${shipsafe.sse.heartbeat-ms}")
    public void sendHeartbeats() {
        byEnvironment.values().forEach(subs -> subs.forEach(s -> send(s, SseEmitter.event().comment("heartbeat"))));
    }

    public int connectionCount() {
        return byEnvironment.values().stream().mapToInt(Set::size).sum();
    }

    private static SseEmitter.SseEventBuilder configEvent(SdkConfigService.Result snapshot) {
        return SseEmitter.event().name("config").id(String.valueOf(snapshot.version())).data(snapshot.body());
    }

    private void send(Subscriber subscriber, SseEmitter.SseEventBuilder event) {
        try {
            subscriber.emitter().send(event);
        } catch (IOException | IllegalStateException e) {
            log.debug("SSE client for environment {} is gone: {}", subscriber.environmentId(), e.getMessage());
            remove(subscriber);
        }
    }

    private void remove(Subscriber subscriber) {
        Set<Subscriber> subscribers = byEnvironment.get(subscriber.environmentId());
        if (subscribers != null) {
            subscribers.remove(subscriber);
        }
    }
}
