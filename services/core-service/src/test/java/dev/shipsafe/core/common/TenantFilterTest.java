package dev.shipsafe.core.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.shipsafe.core.auth.User;
import dev.shipsafe.core.auth.UserRepository;
import dev.shipsafe.core.org.Membership;
import dev.shipsafe.core.org.MembershipRepository;
import dev.shipsafe.core.org.Org;
import dev.shipsafe.core.org.OrgAccess;
import dev.shipsafe.core.org.OrgRepository;
import dev.shipsafe.core.org.Role;
import dev.shipsafe.core.project.Project;
import dev.shipsafe.core.project.ProjectRepository;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** Real MySQL. Shows what the filter does on queries that forget to mention org_id. Rolls back after each test. */
@SpringBootTest
@Transactional
class TenantFilterTest {

    @Autowired
    OrgRepository orgs;
    @Autowired
    ProjectRepository projects;
    @Autowired
    TenantFilter tenantFilter;
    @Autowired
    OrgAccess orgAccess;
    @Autowired
    UserRepository users;
    @Autowired
    MembershipRepository memberships;
    @Autowired
    EntityManager entityManager;

    @Test
    void filterHidesOtherOrgsRowsEvenForAQueryThatForgotOrgId() {
        Org a = orgs.save(new Org("A"));
        Org b = orgs.save(new Org("B"));
        Project pa = projects.save(new Project(a.getId(), "PA", "pa"));
        Project pb = projects.save(new Project(b.getId(), "PB", "pb"));

        List<Long> withoutFilter = projects.findAll().stream().map(Project::getId).toList();
        assertTrue(withoutFilter.contains(pa.getId()) && withoutFilter.contains(pb.getId()));

        tenantFilter.enable(a.getId());

        List<Long> withFilter = projects.findAll().stream().map(Project::getId).toList();
        assertTrue(withFilter.contains(pa.getId()));
        assertTrue(withFilter.stream().noneMatch(id -> id.equals(pb.getId())));
        assertEquals(0, projects.findByOrgId(b.getId()).size(), "asking for org B while filtered to org A finds nothing");
    }

    @Test
    void filterCanBeSwitchedToAnotherOrgInTheSameTransaction() {
        Org a = orgs.save(new Org("A"));
        Org b = orgs.save(new Org("B"));
        projects.save(new Project(a.getId(), "PA", "pa"));
        projects.save(new Project(b.getId(), "PB", "pb"));

        tenantFilter.enable(a.getId());
        assertTrue(projects.findAll().stream().allMatch(p -> p.getOrgId().equals(a.getId())));
        tenantFilter.enable(b.getId());
        assertTrue(projects.findAll().stream().allMatch(p -> p.getOrgId().equals(b.getId())));
    }

    @Test
    void orgAccessSwitchesTheFilterOnForTheCallersOrg() {
        User user = users.save(new User("tf-" + UUID.randomUUID() + "@test.com"));
        Org a = orgs.save(new Org("A"));
        Org b = orgs.save(new Org("B"));
        memberships.save(new Membership(a.getId(), user.getId(), Role.VIEWER));
        Project pa = projects.save(new Project(a.getId(), "PA", "pa"));
        Project pb = projects.save(new Project(b.getId(), "PB", "pb"));

        orgAccess.requireRole(a.getId(), user.getId());

        List<Long> visible = projects.findAll().stream().map(Project::getId).toList();
        assertTrue(visible.contains(pa.getId()));
        assertTrue(!visible.contains(pb.getId()));
    }

    /** Known Hibernate limit: filters apply to queries, not to load-by-primary-key. So code must not use findById on tenant tables. */
    @Test
    void findByIdIsNotCoveredByTheFilter() {
        Org a = orgs.save(new Org("A"));
        Org b = orgs.save(new Org("B"));
        Project pb = projects.save(new Project(b.getId(), "PB", "pb"));
        entityManager.flush();
        entityManager.clear();

        tenantFilter.enable(a.getId());

        assertTrue(projects.findById(pb.getId()).isPresent());
    }
}
