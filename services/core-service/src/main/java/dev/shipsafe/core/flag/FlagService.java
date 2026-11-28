package dev.shipsafe.core.flag;

import static dev.shipsafe.core.org.Role.ADMIN;
import static dev.shipsafe.core.org.Role.DEVELOPER;
import static dev.shipsafe.core.org.Role.OWNER;

import dev.shipsafe.core.common.ConflictException;
import dev.shipsafe.core.common.NotFoundException;
import dev.shipsafe.core.flag.dto.CreateFlagRequest;
import dev.shipsafe.core.flag.dto.FlagConfigDto;
import dev.shipsafe.core.flag.dto.FlagDto;
import dev.shipsafe.core.flag.dto.RuleDto;
import dev.shipsafe.core.flag.dto.UpdateFlagConfigRequest;
import dev.shipsafe.core.org.OrgAccess;
import dev.shipsafe.core.project.EnvironmentRepository;
import dev.shipsafe.core.project.Environment;
import dev.shipsafe.core.project.ProjectRepository;
import dev.shipsafe.core.sdk.ConfigChangeNotifier;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
public class FlagService {

    private static final List<String> BOOLEAN_VARIANTS = List.of("on", "off");

    private final SecureRandom random = new SecureRandom();
    private final OrgAccess access;
    private final FlagRepository flags;
    private final FlagConfigRepository configs;
    private final ProjectRepository projects;
    private final EnvironmentRepository environments;
    private final JsonMapper json;
    private final ConfigChangeNotifier notifier;

    public FlagService(OrgAccess access, FlagRepository flags, FlagConfigRepository configs,
                       ProjectRepository projects, EnvironmentRepository environments, JsonMapper json,
                       ConfigChangeNotifier notifier) {
        this.access = access;
        this.flags = flags;
        this.configs = configs;
        this.projects = projects;
        this.environments = environments;
        this.json = json;
        this.notifier = notifier;
    }

    /** A new flag gets one config per environment of the project. Every config starts switched off. */
    @Transactional
    public FlagDto create(Long orgId, Long userId, Long projectId, CreateFlagRequest request) {
        access.requireRole(orgId, userId, OWNER, ADMIN, DEVELOPER);
        projects.findByIdAndOrgId(projectId, orgId).orElseThrow(() -> new NotFoundException("Project not found"));
        if (flags.existsByProjectIdAndFlagKey(projectId, request.key())) {
            throw new ConflictException("Flag key '" + request.key() + "' is already used in this project");
        }

        List<String> variants = request.variants() == null ? BOOLEAN_VARIANTS : request.variants();
        if (Set.copyOf(variants).size() != variants.size()) {
            throw new IllegalArgumentException("Variants must be different from each other");
        }
        String offVariant = request.offVariant() != null ? request.offVariant()
                : request.variants() == null ? "off" : variants.get(0);
        RuleConverter.requireVariant(variants, offVariant, "Off variant");

        Flag flag = flags.save(new Flag(orgId, projectId, request.key(), request.name().trim(), request.description(), variants));
        List<Environment> projectEnvironments = environments.findByProjectIdAndOrgId(projectId, orgId);
        projectEnvironments.forEach(env ->
                configs.save(new FlagConfig(orgId, flag.getId(), env.getId(), variants.get(0), offVariant, newSalt())));
        notifier.environmentsChanged(projectEnvironments.stream().map(Environment::getId).toList());
        return toDto(flag);
    }

    @Transactional(readOnly = true)
    public List<FlagDto> list(Long orgId, Long userId, Long projectId) {
        access.requireRole(orgId, userId);
        return flags.findByProjectIdAndOrgId(projectId, orgId).stream().map(FlagService::toDto).toList();
    }

    @Transactional
    public void delete(Long orgId, Long userId, Long flagId) {
        access.requireRole(orgId, userId, OWNER, ADMIN);
        Flag flag = findFlag(orgId, flagId);
        configs.deleteByFlagIdAndOrgId(flagId, orgId);
        flags.delete(flag);
        notifier.environmentsChanged(environments.findByProjectIdAndOrgId(flag.getProjectId(), orgId).stream()
                .map(Environment::getId).toList());
    }

    @Transactional(readOnly = true)
    public List<FlagConfigDto> listConfigs(Long orgId, Long userId, Long flagId) {
        access.requireRole(orgId, userId);
        findFlag(orgId, flagId);
        return configs.findByFlagIdAndOrgId(flagId, orgId).stream().map(this::toConfigDto).toList();
    }

    /** ifMatchVersion is the version the client last saw. If someone saved in between, the answer is 409. */
    @Transactional
    public FlagConfigDto updateConfig(Long orgId, Long userId, Long flagId, Long configId,
                                      long ifMatchVersion, UpdateFlagConfigRequest request) {
        access.requireRole(orgId, userId, OWNER, ADMIN, DEVELOPER);
        Flag flag = findFlag(orgId, flagId);
        FlagConfig config = configs.findByIdAndFlagIdAndOrgId(configId, flagId, orgId)
                .orElseThrow(() -> new NotFoundException("Flag config not found"));
        if (config.getVersion() != ifMatchVersion) {
            throw new ConflictException("Changed by someone else (current version " + config.getVersion()
                    + ", you sent " + ifMatchVersion + "). Reload and try again.");
        }

        List<String> variants = flag.getVariants();
        Map<String, String> allowList = request.allowList() == null ? Map.of() : request.allowList();
        List<RuleDto> rules = request.rules() == null ? List.of() : request.rules();
        RuleConverter.requireVariant(variants, request.defaultVariant(), "Default variant");
        RuleConverter.requireVariant(variants, request.offVariant(), "Off variant");
        allowList.values().forEach(v -> RuleConverter.requireVariant(variants, v, "Allow list variant"));
        RuleConverter.toRules(rules, variants); // throws if any rule is invalid

        config.update(request.enabled(), request.defaultVariant(), request.offVariant(), write(allowList), write(rules));
        FlagConfig saved = configs.saveAndFlush(config);
        notifier.environmentsChanged(List.of(saved.getEnvironmentId()));
        return toConfigDto(saved);
    }

    /** Switches the flag off in one environment right now. No version check, so it cannot fail with 409. */
    @Transactional
    public FlagConfigDto kill(Long orgId, Long userId, Long flagId, Long configId) {
        access.requireRole(orgId, userId, OWNER, ADMIN, DEVELOPER);
        findFlag(orgId, flagId);
        Long environmentId = configs.findByIdAndFlagIdAndOrgId(configId, flagId, orgId)
                .orElseThrow(() -> new NotFoundException("Flag config not found"))
                .getEnvironmentId();
        configs.kill(configId, orgId, Instant.now());
        notifier.environmentsChanged(List.of(environmentId));
        return toConfigDto(configs.findByIdAndFlagIdAndOrgId(configId, flagId, orgId).orElseThrow());
    }

    private Flag findFlag(Long orgId, Long flagId) {
        return flags.findByIdAndOrgId(flagId, orgId).orElseThrow(() -> new NotFoundException("Flag not found"));
    }

    private String newSalt() {
        byte[] bytes = new byte[8];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private String write(Object value) {
        return json.writeValueAsString(value);
    }

    private static FlagDto toDto(Flag flag) {
        return new FlagDto(flag.getId(), flag.getProjectId(), flag.getFlagKey(), flag.getName(),
                flag.getDescription(), flag.getVariants());
    }

    public FlagConfigDto toConfigDto(FlagConfig c) {
        Map<String, String> allowList = json.readValue(c.getAllowListJson(), new TypeReference<Map<String, String>>() { });
        List<RuleDto> rules = json.readValue(c.getRulesJson(), new TypeReference<List<RuleDto>>() { });
        return new FlagConfigDto(c.getId(), c.getEnvironmentId(), c.isEnabled(), c.getDefaultVariant(),
                c.getOffVariant(), allowList, rules, c.getVersion(), c.getUpdatedAt());
    }
}
