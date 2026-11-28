package dev.shipsafe.core.flag;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FlagConfigRepository extends JpaRepository<FlagConfig, Long> {

    List<FlagConfig> findByFlagIdAndOrgId(Long flagId, Long orgId);

    Optional<FlagConfig> findByIdAndFlagIdAndOrgId(Long id, Long flagId, Long orgId);

    List<FlagConfig> findByEnvironmentIdAndOrgId(Long environmentId, Long orgId);

    void deleteByFlagIdAndOrgId(Long flagId, Long orgId);

    /**
     * Kill switch: one UPDATE that always wins. It does not check a version, because during an incident
     * "switch it off now" must not fail with 409. It still bumps the version so other editors see the change.
     */
    @Modifying(clearAutomatically = true)
    @Query("update FlagConfig c set c.enabled = false, c.version = c.version + 1, c.updatedAt = :now "
            + "where c.id = :id and c.orgId = :orgId")
    int kill(@Param("id") Long id, @Param("orgId") Long orgId, @Param("now") Instant now);
}
