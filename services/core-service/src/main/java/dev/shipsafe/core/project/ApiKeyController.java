package dev.shipsafe.core.project;

import dev.shipsafe.core.common.CurrentUser;
import dev.shipsafe.core.project.dto.ApiKeyCreatedDto;
import dev.shipsafe.core.project.dto.ApiKeyDto;
import dev.shipsafe.core.project.dto.CreateApiKeyRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "API keys")
@RestController
@RequestMapping("/v1/orgs/{orgId}")
public class ApiKeyController {

    private final ApiKeyService apiKeyService;

    public ApiKeyController(ApiKeyService apiKeyService) {
        this.apiKeyService = apiKeyService;
    }

    @PostMapping("/environments/{environmentId}/api-keys")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiKeyCreatedDto create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId,
                                   @PathVariable Long environmentId, @Valid @RequestBody CreateApiKeyRequest request) {
        return apiKeyService.create(orgId, CurrentUser.id(jwt), environmentId, request.name());
    }

    @GetMapping("/environments/{environmentId}/api-keys")
    public List<ApiKeyDto> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId,
                                @PathVariable Long environmentId) {
        return apiKeyService.list(orgId, CurrentUser.id(jwt), environmentId);
    }

    @DeleteMapping("/api-keys/{keyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId, @PathVariable Long keyId) {
        apiKeyService.revoke(orgId, CurrentUser.id(jwt), keyId);
    }
}
