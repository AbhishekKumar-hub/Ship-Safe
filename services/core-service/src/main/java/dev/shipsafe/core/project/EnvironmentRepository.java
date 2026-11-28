package dev.shipsafe.core.project;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnvironmentRepository extends JpaRepository<Environment, Long> {

    List<Environment> findByOrgId(Long orgId);

    List<Environment> findByProjectIdAndOrgId(Long projectId, Long orgId);

    Optional<Environment> findByIdAndOrgId(Long id, Long orgId);

    @Modifying
    @Query("update Environment e set e.configVersion = e.configVersion + 1 where e.id in :ids")
    void bumpConfigVersion(@Param("ids") Collection<Long> ids);

    /** A plain value query, so it always reads the database and never a cached entity. */
    @Query("select e.configVersion from Environment e where e.id = :id")
    long currentConfigVersion(@Param("id") Long id);
}
