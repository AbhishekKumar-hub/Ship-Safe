package dev.shipsafe.core.project;

import static dev.shipsafe.core.org.Role.ADMIN;
import static dev.shipsafe.core.org.Role.DEVELOPER;
import static dev.shipsafe.core.org.Role.OWNER;

import dev.shipsafe.core.common.Hashing;
import dev.shipsafe.core.common.NotFoundException;
import dev.shipsafe.core.org.OrgAccess;
import dev.shipsafe.core.project.dto.ApiKeyCreatedDto;
import dev.shipsafe.core.project.dto.ApiKeyDto;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApiKeyService {

    private final SecureRandom random = new SecureRandom();
    private final OrgAccess access;
    private final EnvironmentRepository environments;
    private final ApiKeyRepository apiKeys;

    public ApiKeyService(OrgAccess access, EnvironmentRepository environments, ApiKeyRepository apiKeys) {
        this.access = access;
        this.environments = environments;
        this.apiKeys = apiKeys;
    }

    @Transactional
    public ApiKeyCreatedDto create(Long orgId, Long userId, Long environmentId, String name) {
        access.requireRole(orgId, userId, OWNER, ADMIN, DEVELOPER);
        environments.findByIdAndOrgId(environmentId, orgId)
                .orElseThrow(() -> new NotFoundException("Environment not found"));

        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String key = "ss_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        ApiKey saved = apiKeys.save(new ApiKey(orgId, environmentId, name.trim(), key.substring(0, 10), Hashing.sha256(key)));
        return new ApiKeyCreatedDto(saved.getId(), saved.getName(), key, saved.getKeyPrefix());
    }

    @Transactional(readOnly = true)
    public List<ApiKeyDto> list(Long orgId, Long userId, Long environmentId) {
        access.requireRole(orgId, userId);
        return apiKeys.findByEnvironmentIdAndOrgId(environmentId, orgId).stream()
                .map(k -> new ApiKeyDto(k.getId(), k.getName(), k.getKeyPrefix(), k.isRevoked(), k.getCreatedAt()))
                .toList();
    }

    @Transactional
    public void revoke(Long orgId, Long userId, Long keyId) {
        access.requireRole(orgId, userId, OWNER, ADMIN, DEVELOPER);
        apiKeys.findByIdAndOrgId(keyId, orgId)
                .orElseThrow(() -> new NotFoundException("API key not found"))
                .revoke();
    }
}
