package dev.shipsafe.core.project;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    boolean existsByOrgIdAndProjectKey(Long orgId, String projectKey);

    List<Project> findByOrgId(Long orgId);

    Optional<Project> findByIdAndOrgId(Long id, Long orgId);
}
