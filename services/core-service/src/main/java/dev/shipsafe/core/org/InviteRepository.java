package dev.shipsafe.core.org;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InviteRepository extends JpaRepository<Invite, Long> {

    Optional<Invite> findByTokenHash(String tokenHash);

    Optional<Invite> findByIdAndOrgId(Long id, Long orgId);

    List<Invite> findByOrgIdAndAcceptedAtIsNull(Long orgId);
}
