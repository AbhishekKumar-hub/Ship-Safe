package dev.shipsafe.core.project;

import static dev.shipsafe.core.org.Role.ADMIN;
import static dev.shipsafe.core.org.Role.OWNER;

import dev.shipsafe.core.common.ConflictException;
import dev.shipsafe.core.org.OrgAccess;
import dev.shipsafe.core.project.dto.CreateProjectRequest;
import dev.shipsafe.core.project.dto.EnvironmentDto;
import dev.shipsafe.core.project.dto.ProjectDto;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

    static final List<String> ENVIRONMENTS = List.of("development", "staging", "production");

    private final OrgAccess access;
    private final ProjectRepository projects;
    private final EnvironmentRepository environments;

    public ProjectService(OrgAccess access, ProjectRepository projects, EnvironmentRepository environments) {
        this.access = access;
        this.projects = projects;
        this.environments = environments;
    }

    /** Every project starts with 3 environments. */
    @Transactional
    public ProjectDto create(Long orgId, Long userId, CreateProjectRequest request) {
        access.requireRole(orgId, userId, OWNER, ADMIN);
        if (projects.existsByOrgIdAndProjectKey(orgId, request.key())) {
            throw new ConflictException("Project key '" + request.key() + "' is already used");
        }
        Project project = projects.save(new Project(orgId, request.name().trim(), request.key()));
        List<Environment> created = environments.saveAll(ENVIRONMENTS.stream()
                .map(name -> new Environment(orgId, project.getId(), name))
                .toList());
        return toDto(project, created);
    }

    @Transactional(readOnly = true)
    public List<ProjectDto> list(Long orgId, Long userId) {
        access.requireRole(orgId, userId);
        Map<Long, List<Environment>> envsByProject = environments.findByOrgId(orgId).stream()
                .collect(Collectors.groupingBy(Environment::getProjectId));
        return projects.findByOrgId(orgId).stream()
                .map(p -> toDto(p, envsByProject.getOrDefault(p.getId(), List.of())))
                .toList();
    }

    private static ProjectDto toDto(Project project, List<Environment> envs) {
        List<EnvironmentDto> envDtos = envs.stream().map(e -> new EnvironmentDto(e.getId(), e.getName())).toList();
        return new ProjectDto(project.getId(), project.getName(), project.getProjectKey(), envDtos);
    }
}
