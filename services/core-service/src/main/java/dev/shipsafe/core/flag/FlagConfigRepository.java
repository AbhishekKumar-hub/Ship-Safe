package dev.shipsafe.core.flag;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FlagConfigRepository extends JpaRepository<FlagConfig, Long> {

    List<FlagConfig> findByFlagIdAndOrgId(Long flagId, Long orgId);

    Optional<FlagConfig> findByIdAndFlagIdAndOrgId(Long id, Long flagId, Long orgId);

    void deleteByFlagIdAndOrgId(Long flagId, Long orgId);
}
