package dev.shipsafe.core.org;

import dev.shipsafe.core.common.CurrentUser;
import dev.shipsafe.core.org.dto.AcceptInviteRequest;
import dev.shipsafe.core.org.dto.CreateInviteRequest;
import dev.shipsafe.core.org.dto.InviteDto;
import dev.shipsafe.core.org.dto.OrgDto;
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

@Tag(name = "Invites")
@RestController
@RequestMapping("/v1")
public class InviteController {

    private final InviteService inviteService;

    public InviteController(InviteService inviteService) {
        this.inviteService = inviteService;
    }

    @PostMapping("/orgs/{orgId}/invites")
    @ResponseStatus(HttpStatus.CREATED)
    public InviteDto create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId,
                            @Valid @RequestBody CreateInviteRequest request) {
        return inviteService.create(orgId, CurrentUser.id(jwt), request.email(), Role.valueOf(request.role()));
    }

    @GetMapping("/orgs/{orgId}/invites")
    public List<InviteDto> listPending(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId) {
        return inviteService.listPending(orgId, CurrentUser.id(jwt));
    }

    @DeleteMapping("/orgs/{orgId}/invites/{inviteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId, @PathVariable Long inviteId) {
        inviteService.cancel(orgId, CurrentUser.id(jwt), inviteId);
    }

    @PostMapping("/invites/accept")
    public OrgDto accept(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AcceptInviteRequest request) {
        return inviteService.accept(CurrentUser.id(jwt), jwt.getClaimAsString("email"), request.token());
    }
}
