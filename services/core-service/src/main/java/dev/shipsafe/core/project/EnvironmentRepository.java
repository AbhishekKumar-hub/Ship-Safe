package dev.shipsafe.core.project;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnvironmentRepository extends JpaRepository<Environment, Long> {

    List<Environment> findByOrgId(Long orgId);

    List<Environment> findByProjectIdAndOrgId(Long projectId, Long orgId);

    Optional<Environment> findByIdAndOrgId(Long id, Long orgId);
}
