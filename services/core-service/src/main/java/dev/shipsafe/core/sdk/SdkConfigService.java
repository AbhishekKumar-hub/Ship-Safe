package dev.shipsafe.core.sdk;

import dev.shipsafe.core.common.Hashing;
import dev.shipsafe.core.common.NotFoundException;
import dev.shipsafe.core.common.TenantFilter;
import dev.shipsafe.core.common.UnauthorizedException;
import dev.shipsafe.core.flag.Flag;
import dev.shipsafe.core.flag.FlagConfig;
import dev.shipsafe.core.flag.FlagConfigRepository;
import dev.shipsafe.core.flag.FlagRepository;
import dev.shipsafe.core.flag.FlagService;
import dev.shipsafe.core.flag.dto.FlagConfigDto;
import dev.shipsafe.core.project.ApiKey;
import dev.shipsafe.core.project.ApiKeyRepository;
import dev.shipsafe.core.project.Environment;
import dev.shipsafe.core.project.EnvironmentRepository;
import dev.shipsafe.core.sdk.dto.SdkConfigResponse;
import dev.shipsafe.core.sdk.dto.SdkFlagDto;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * The read path every SDK hits. An API key belongs to one environment, so the key alone tells us what to return.
 * Order: cache (if on) -> compare ETag -> build from MySQL.
 */
@Service
public class SdkConfigService {

    /** notModified = true means "send 304, no body". */
    public record Result(boolean notModified, long version, String body) {
    }

    private final ApiKeyRepository apiKeys;
    private final EnvironmentRepository environments;
    private final FlagRepository flags;
    private final FlagConfigRepository configs;
    private final FlagService flagService;
    private final SdkConfigCache cache;
    private final TenantFilter tenantFilter;
    private final JsonMapper json;
    private final boolean cacheEnabled;

    public SdkConfigService(ApiKeyRepository apiKeys, EnvironmentRepository environments, FlagRepository flags,
                            FlagConfigRepository configs, FlagService flagService, SdkConfigCache cache,
                            TenantFilter tenantFilter, JsonMapper json,
                            @Value("${shipsafe.perf.config-cache-enabled}") boolean cacheEnabled) {
        this.apiKeys = apiKeys;
        this.environments = environments;
        this.flags = flags;
        this.configs = configs;
        this.flagService = flagService;
        this.cache = cache;
        this.tenantFilter = tenantFilter;
        this.json = json;
        this.cacheEnabled = cacheEnabled;
    }

    /** Checks the key and returns it. Revoked or unknown keys are rejected with 401. */
    @Transactional(readOnly = true)
    public ApiKey authenticate(String apiKey) {
        return apiKeys.findByKeyHashAndRevokedFalse(Hashing.sha256(apiKey))
                .orElseThrow(() -> new UnauthorizedException("Invalid API key"));
    }

    /** ifNoneMatch is the ETag the SDK got last time (or null on its first call). */
    @Transactional(readOnly = true)
    public Result get(String apiKey, String ifNoneMatch) {
        ApiKey key = authenticate(apiKey);
        return forEnvironment(key.getOrgId(), key.getEnvironmentId(), parseEtag(ifNoneMatch));
    }

    /** seenVersion is the version the caller already has (null = nothing). Used by the REST call and by the SSE stream. */
    @Transactional(readOnly = true)
    public Result forEnvironment(Long orgId, Long environmentId, Long seenVersion) {
        tenantFilter.enable(orgId);
        Long seen = seenVersion;

        if (cacheEnabled) {
            var hit = cache.get(environmentId);
            if (hit.isPresent()) {
                return answer(hit.get().version(), hit.get().body(), seen);
            }
        }

        // Read the version BEFORE the data: if a change lands in between, we send newer data with an older
        // version, and the SDK just fetches again next time. The other way round would hide a change.
        long version = environments.currentConfigVersion(environmentId);
        if (seen != null && seen == version) {
            return new Result(true, version, null);
        }
        String body = build(orgId, environmentId, version);
        if (cacheEnabled && environments.currentConfigVersion(environmentId) == version) {
            cache.put(environmentId, version, body);
        }
        return new Result(false, version, body);
    }

    private static Result answer(long version, String body, Long seen) {
        return seen != null && seen == version ? new Result(true, version, null) : new Result(false, version, body);
    }

    private String build(Long orgId, Long environmentId, long version) {
        Environment environment = environments.findByIdAndOrgId(environmentId, orgId)
                .orElseThrow(() -> new NotFoundException("Environment not found"));
        Map<Long, FlagConfig> configByFlag = configs.findByEnvironmentIdAndOrgId(environmentId, orgId).stream()
                .collect(Collectors.toMap(FlagConfig::getFlagId, Function.identity()));
        List<SdkFlagDto> result = flags.findByProjectIdAndOrgId(environment.getProjectId(), orgId).stream()
                .filter(flag -> configByFlag.containsKey(flag.getId()))
                .map(flag -> toSdkFlag(flag, configByFlag.get(flag.getId())))
                .toList();
        return json.writeValueAsString(new SdkConfigResponse(version, result));
    }

    private SdkFlagDto toSdkFlag(Flag flag, FlagConfig config) {
        FlagConfigDto dto = flagService.toConfigDto(config);
        return new SdkFlagDto(flag.getFlagKey(), dto.enabled(), dto.defaultVariant(), dto.offVariant(),
                config.getSalt(), dto.allowList(), dto.rules(), dto.version());
    }

    /** Accepts "7", "\"7\"" and W/"7". Anything else counts as "no ETag". */
    static Long parseEtag(String ifNoneMatch) {
        if (ifNoneMatch == null) {
            return null;
        }
        try {
            return Long.parseLong(ifNoneMatch.replace("W/", "").replace("\"", "").trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
