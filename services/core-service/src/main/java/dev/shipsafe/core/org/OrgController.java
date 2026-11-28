package dev.shipsafe.core.org;

import dev.shipsafe.core.common.CurrentUser;
import dev.shipsafe.core.org.dto.CreateOrgRequest;
import dev.shipsafe.core.org.dto.OrgDto;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Organizations")
@RestController
@RequestMapping("/v1/orgs")
public class OrgController {

    private final OrgService orgService;

    public OrgController(OrgService orgService) {
        this.orgService = orgService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrgDto create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateOrgRequest request) {
        return orgService.create(CurrentUser.id(jwt), request.name());
    }

    @GetMapping
    public List<OrgDto> listMine(@AuthenticationPrincipal Jwt jwt) {
        return orgService.listMine(CurrentUser.id(jwt));
    }
}
