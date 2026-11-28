package dev.shipsafe.core.sdk;

import dev.shipsafe.core.common.UnauthorizedException;
import dev.shipsafe.core.project.ApiKey;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "SDK")
@RestController
@RequestMapping("/v1/sdk")
public class SdkStreamController {

    private final SdkConfigService configService;
    private final SseHub hub;

    public SdkStreamController(SdkConfigService configService, SseHub hub) {
        this.configService = configService;
        this.hub = hub;
    }

    /**
     * Live updates. A browser EventSource cannot send headers, so the key may come as ?apiKey=.
     * since (or the Last-Event-ID header that EventSource sends on reconnect) is the version the SDK already has.
     */
    @GetMapping("/stream")
    public SseEmitter stream(@RequestParam(required = false) String apiKey,
                             @RequestHeader(value = "X-API-Key", required = false) String apiKeyHeader,
                             @RequestParam(required = false) Long since,
                             @RequestHeader(value = "Last-Event-ID", required = false) String lastEventId) {
        String keyValue = apiKeyHeader != null ? apiKeyHeader : apiKey;
        if (keyValue == null || keyValue.isBlank()) {
            throw new UnauthorizedException("Missing API key");
        }
        ApiKey key = configService.authenticate(keyValue);
        Long seen = since != null ? since : SdkConfigService.parseEtag(lastEventId);
        return hub.subscribe(key.getOrgId(), key.getEnvironmentId(), seen);
    }
}
