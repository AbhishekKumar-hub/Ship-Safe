package dev.shipsafe.core.org;

import dev.shipsafe.core.org.dto.OrgDto;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrgService {

    private final OrgRepository orgs;
    private final MembershipRepository memberships;

    public OrgService(OrgRepository orgs, MembershipRepository memberships) {
        this.orgs = orgs;
        this.memberships = memberships;
    }

    /** The creator becomes the OWNER. */
    @Transactional
    public OrgDto create(Long userId, String name) {
        Org org = orgs.save(new Org(name.trim()));
        memberships.save(new Membership(org.getId(), userId, Role.OWNER));
        return new OrgDto(org.getId(), org.getName(), Role.OWNER);
    }

    @Transactional(readOnly = true)
    public List<OrgDto> listMine(Long userId) {
        Map<Long, Role> roleByOrg = memberships.findByUserId(userId).stream()
                .collect(Collectors.toMap(Membership::getOrgId, Membership::getRole));
        return orgs.findAllById(roleByOrg.keySet()).stream()
                .map(org -> new OrgDto(org.getId(), org.getName(), roleByOrg.get(org.getId())))
                .toList();
    }
}
