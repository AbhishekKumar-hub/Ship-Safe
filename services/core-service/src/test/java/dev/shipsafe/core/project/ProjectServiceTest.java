package dev.shipsafe.core.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.shipsafe.core.common.TenantFilter;
import dev.shipsafe.core.common.ConflictException;
import dev.shipsafe.core.common.ForbiddenException;
import dev.shipsafe.core.org.MembershipRepository;
import dev.shipsafe.core.org.Membership;
import dev.shipsafe.core.org.OrgAccess;
import dev.shipsafe.core.org.Role;
import dev.shipsafe.core.project.dto.CreateProjectRequest;
import dev.shipsafe.core.project.dto.EnvironmentDto;
import dev.shipsafe.core.project.dto.ProjectDto;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProjectServiceTest {

    MembershipRepository memberships = mock(MembershipRepository.class);
    ProjectRepository projects = mock(ProjectRepository.class);
    EnvironmentRepository environments = mock(EnvironmentRepository.class);
    ProjectService service = new ProjectService(new OrgAccess(memberships, mock(TenantFilter.class)), projects, environments);
    CreateProjectRequest request = new CreateProjectRequest("Checkout", "checkout");

    void callerHasRole(Role role) {
        when(memberships.findByOrgIdAndUserId(1L, 7L)).thenReturn(Optional.of(new Membership(1L, 7L, role)));
    }

    @Test
    void adminCreatesProjectWithThreeEnvironments() {
        callerHasRole(Role.ADMIN);
        when(projects.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));
        when(environments.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        ProjectDto dto = service.create(1L, 7L, request);

        assertEquals(List.of("development", "staging", "production"),
                dto.environments().stream().map(EnvironmentDto::name).toList());
    }

    @Test
    void viewerCannotCreateProject() {
        callerHasRole(Role.VIEWER);

        assertThrows(ForbiddenException.class, () -> service.create(1L, 7L, request));
        verify(projects, never()).save(any());
    }

    @Test
    void developerCannotCreateProject() {
        callerHasRole(Role.DEVELOPER);

        assertThrows(ForbiddenException.class, () -> service.create(1L, 7L, request));
    }

    @Test
    void returns409WhenProjectKeyIsAlreadyUsedInTheOrg() {
        callerHasRole(Role.OWNER);
        when(projects.existsByOrgIdAndProjectKey(1L, "checkout")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.create(1L, 7L, request));
    }

    @Test
    void nonMemberCannotListProjects() {
        when(memberships.findByOrgIdAndUserId(1L, 7L)).thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class, () -> service.list(1L, 7L));
        verify(projects, never()).findByOrgId(any());
    }
}
