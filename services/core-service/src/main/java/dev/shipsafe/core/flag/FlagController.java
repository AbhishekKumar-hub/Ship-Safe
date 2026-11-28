package dev.shipsafe.core.flag;

import dev.shipsafe.core.common.CurrentUser;
import dev.shipsafe.core.flag.dto.CreateFlagRequest;
import dev.shipsafe.core.flag.dto.FlagConfigDto;
import dev.shipsafe.core.flag.dto.FlagDto;
import dev.shipsafe.core.flag.dto.UpdateFlagConfigRequest;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Flags")
@RestController
@RequestMapping("/v1/orgs/{orgId}")
public class FlagController {

    private final FlagService flagService;

    public FlagController(FlagService flagService) {
        this.flagService = flagService;
    }

    @PostMapping("/projects/{projectId}/flags")
    @ResponseStatus(HttpStatus.CREATED)
    public FlagDto create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId, @PathVariable Long projectId,
                          @Valid @RequestBody CreateFlagRequest request) {
        return flagService.create(orgId, CurrentUser.id(jwt), projectId, request);
    }

    @GetMapping("/projects/{projectId}/flags")
    public List<FlagDto> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId, @PathVariable Long projectId) {
        return flagService.list(orgId, CurrentUser.id(jwt), projectId);
    }

    @DeleteMapping("/flags/{flagId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId, @PathVariable Long flagId) {
        flagService.delete(orgId, CurrentUser.id(jwt), flagId);
    }

    @GetMapping("/flags/{flagId}/configs")
    public List<FlagConfigDto> listConfigs(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId,
                                           @PathVariable Long flagId) {
        return flagService.listConfigs(orgId, CurrentUser.id(jwt), flagId);
    }

    @PutMapping("/flags/{flagId}/configs/{configId}")
    public FlagConfigDto updateConfig(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId,
                                      @PathVariable Long flagId, @PathVariable Long configId,
                                      @Parameter(description = "The config version you last read, for example 0")
                                      @RequestHeader("If-Match") String ifMatch,
                                      @Valid @RequestBody UpdateFlagConfigRequest request) {
        return flagService.updateConfig(orgId, CurrentUser.id(jwt), flagId, configId, parseVersion(ifMatch), request);
    }

    @PostMapping("/flags/{flagId}/configs/{configId}/kill")
    public FlagConfigDto kill(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId,
                              @PathVariable Long flagId, @PathVariable Long configId) {
        return flagService.kill(orgId, CurrentUser.id(jwt), flagId, configId);
    }

    /** Accepts 3 or "3" (the quoted form is what the HTTP standard uses for ETags). */
    private static long parseVersion(String ifMatch) {
        try {
            return Long.parseLong(ifMatch.replace("\"", "").trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("If-Match must be the config version, for example 3");
        }
    }
}
