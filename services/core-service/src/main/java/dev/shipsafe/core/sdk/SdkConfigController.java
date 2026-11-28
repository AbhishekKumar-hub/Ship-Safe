package dev.shipsafe.core.sdk;

import dev.shipsafe.core.common.UnauthorizedException;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "SDK")
@RestController
@RequestMapping("/v1/sdk")
public class SdkConfigController {

    private final SdkConfigService service;

    public SdkConfigController(SdkConfigService service) {
        this.service = service;
    }

    /** All flags of the API key's environment. Send the last ETag in If-None-Match to get a cheap 304. */
    @GetMapping("/config")
    public ResponseEntity<String> config(
            @Parameter(description = "Environment API key, starts with ss_") @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @RequestHeader(value = "If-None-Match", required = false) String ifNoneMatch) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new UnauthorizedException("Missing X-API-Key header");
        }
        SdkConfigService.Result result = service.get(apiKey, ifNoneMatch);
        if (result.notModified()) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(String.valueOf(result.version())).build();
        }
        return ResponseEntity.ok()
                .eTag(String.valueOf(result.version()))
                .cacheControl(CacheControl.noCache())
                .contentType(MediaType.APPLICATION_JSON)
                .body(result.body());
    }
}
