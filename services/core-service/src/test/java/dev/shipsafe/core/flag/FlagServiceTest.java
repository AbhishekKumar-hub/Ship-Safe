package dev.shipsafe.core.flag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.shipsafe.core.common.TenantFilter;
import dev.shipsafe.core.common.ConflictException;
import dev.shipsafe.core.common.ForbiddenException;
import dev.shipsafe.core.common.NotFoundException;
import dev.shipsafe.core.flag.dto.CreateFlagRequest;
import dev.shipsafe.core.flag.dto.UpdateFlagConfigRequest;
import dev.shipsafe.core.org.Membership;
import dev.shipsafe.core.org.MembershipRepository;
import dev.shipsafe.core.org.OrgAccess;
import dev.shipsafe.core.org.Role;
import dev.shipsafe.core.project.Environment;
import dev.shipsafe.core.project.EnvironmentRepository;
import dev.shipsafe.core.project.Project;
import dev.shipsafe.core.project.ProjectRepository;
import dev.shipsafe.core.sdk.ConfigChangeNotifier;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class FlagServiceTest {

    MembershipRepository memberships = mock(MembershipRepository.class);
    FlagRepository flags = mock(FlagRepository.class);
    FlagConfigRepository configs = mock(FlagConfigRepository.class);
    ProjectRepository projects = mock(ProjectRepository.class);
    EnvironmentRepository environments = mock(EnvironmentRepository.class);
    ConfigChangeNotifier notifier = mock(ConfigChangeNotifier.class);
    FlagService service = new FlagService(new OrgAccess(memberships, mock(TenantFilter.class)), flags, configs, projects, environments,
            JsonMapper.builder().build(), notifier);

    Flag flag = new Flag(1L, 2L, "new-checkout", "New checkout", null, List.of("on", "off"));
    FlagConfig config = new FlagConfig(1L, 3L, 4L, "on", "off", "salt");

    void callerHasRole(Role role) {
        when(memberships.findByOrgIdAndUserId(1L, 7L)).thenReturn(Optional.of(new Membership(1L, 7L, role)));
    }

    UpdateFlagConfigRequest update(String defaultVariant) {
        return new UpdateFlagConfigRequest(true, defaultVariant, "off", Map.of(), List.of());
    }

    void flagAndConfigExist() {
        when(flags.findByIdAndOrgId(3L, 1L)).thenReturn(Optional.of(flag));
        when(configs.findByIdAndFlagIdAndOrgId(5L, 3L, 1L)).thenReturn(Optional.of(config));
        when(configs.saveAndFlush(any(FlagConfig.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void createsOneSwitchedOffConfigPerEnvironment() {
        callerHasRole(Role.DEVELOPER);
        when(projects.findByIdAndOrgId(2L, 1L)).thenReturn(Optional.of(new Project(1L, "P", "p")));
        when(flags.save(any(Flag.class))).thenAnswer(inv -> inv.getArgument(0));
        when(environments.findByProjectIdAndOrgId(2L, 1L)).thenReturn(List.of(
                new Environment(1L, 2L, "development"), new Environment(1L, 2L, "staging"), new Environment(1L, 2L, "production")));

        service.create(1L, 7L, 2L, new CreateFlagRequest("new-checkout", "New checkout", null, null, null));

        ArgumentCaptor<FlagConfig> saved = ArgumentCaptor.forClass(FlagConfig.class);
        verify(configs, org.mockito.Mockito.times(3)).save(saved.capture());
        assertEquals(false, saved.getAllValues().get(0).isEnabled());
        assertEquals("off", saved.getAllValues().get(0).getOffVariant());
    }

    @Test
    void viewerCannotCreateFlag() {
        callerHasRole(Role.VIEWER);

        assertThrows(ForbiddenException.class,
                () -> service.create(1L, 7L, 2L, new CreateFlagRequest("new-checkout", "N", null, null, null)));
        verify(flags, never()).save(any());
    }

    @Test
    void returns409WhenFlagKeyIsAlreadyUsedInTheProject() {
        callerHasRole(Role.OWNER);
        when(projects.findByIdAndOrgId(2L, 1L)).thenReturn(Optional.of(new Project(1L, "P", "p")));
        when(flags.existsByProjectIdAndFlagKey(2L, "new-checkout")).thenReturn(true);

        assertThrows(ConflictException.class,
                () -> service.create(1L, 7L, 2L, new CreateFlagRequest("new-checkout", "N", null, null, null)));
    }

    @Test
    void projectOfAnotherOrgIsNotFound() {
        callerHasRole(Role.OWNER);
        when(projects.findByIdAndOrgId(2L, 1L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> service.create(1L, 7L, 2L, new CreateFlagRequest("new-checkout", "N", null, null, null)));
    }

    @Test
    void savingAConfigRaisesTheEnvironmentVersion() {
        callerHasRole(Role.DEVELOPER);
        flagAndConfigExist();

        service.updateConfig(1L, 7L, 3L, 5L, 0, update("on"));

        verify(notifier).environmentsChanged(List.of(4L));
    }

    @Test
    void killSwitchTurnsOffWithoutAVersionAndNotifiesTheEnvironment() {
        callerHasRole(Role.DEVELOPER);
        when(flags.findByIdAndOrgId(3L, 1L)).thenReturn(Optional.of(flag));
        when(configs.findByIdAndFlagIdAndOrgId(5L, 3L, 1L)).thenReturn(Optional.of(config));

        service.kill(1L, 7L, 3L, 5L);

        verify(configs).kill(eq(5L), eq(1L), any());
        verify(notifier).environmentsChanged(List.of(4L));
    }

    @Test
    void viewerCannotUseTheKillSwitch() {
        callerHasRole(Role.VIEWER);

        assertThrows(ForbiddenException.class, () -> service.kill(1L, 7L, 3L, 5L));
        verify(configs, never()).kill(any(), any(), any());
    }

    @Test
    void viewerCannotUpdateConfig() {
        callerHasRole(Role.VIEWER);

        assertThrows(ForbiddenException.class, () -> service.updateConfig(1L, 7L, 3L, 5L, 0, update("on")));
    }

    @Test
    void returns409WhenVersionIsStale() {
        callerHasRole(Role.DEVELOPER);
        flagAndConfigExist(); // config.getVersion() is 0

        assertThrows(ConflictException.class, () -> service.updateConfig(1L, 7L, 3L, 5L, 9, update("on")));
        verify(configs, never()).saveAndFlush(any());
    }

    @Test
    void savesWhenVersionMatches() {
        callerHasRole(Role.DEVELOPER);
        flagAndConfigExist();

        var result = service.updateConfig(1L, 7L, 3L, 5L, 0, new UpdateFlagConfigRequest(true, "on", "off", Map.of("u1", "on"), List.of()));

        assertEquals(true, result.enabled());
        assertEquals(Map.of("u1", "on"), result.allowList());
    }

    @Test
    void rejectsDefaultVariantThatTheFlagDoesNotHave() {
        callerHasRole(Role.DEVELOPER);
        flagAndConfigExist();

        assertThrows(IllegalArgumentException.class, () -> service.updateConfig(1L, 7L, 3L, 5L, 0, update("blue")));
        verify(configs, never()).saveAndFlush(any());
    }

    @Test
    void configOfAnotherFlagOrOrgIsNotFound() {
        callerHasRole(Role.DEVELOPER);
        when(flags.findByIdAndOrgId(3L, 1L)).thenReturn(Optional.of(flag));
        when(configs.findByIdAndFlagIdAndOrgId(5L, 3L, 1L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.updateConfig(1L, 7L, 3L, 5L, 0, update("on")));
    }
}
