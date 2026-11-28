package dev.shipsafe.core.project;

import dev.shipsafe.core.common.CurrentUser;
import dev.shipsafe.core.project.dto.CreateProjectRequest;
import dev.shipsafe.core.project.dto.ProjectDto;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Projects")
@RestController
@RequestMapping("/v1/orgs/{orgId}/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDto create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId,
                             @Valid @RequestBody CreateProjectRequest request) {
        return projectService.create(orgId, CurrentUser.id(jwt), request);
    }

    @GetMapping
    public List<ProjectDto> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orgId) {
        return projectService.list(orgId, CurrentUser.id(jwt));
    }
}
