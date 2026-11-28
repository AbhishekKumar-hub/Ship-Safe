package dev.shipsafe.core.org;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.shipsafe.core.common.TenantFilter;
import dev.shipsafe.core.auth.User;
import dev.shipsafe.core.auth.UserRepository;
import dev.shipsafe.core.common.ConflictException;
import dev.shipsafe.core.common.ForbiddenException;
import dev.shipsafe.core.common.Hashing;
import dev.shipsafe.core.common.NotFoundException;
import dev.shipsafe.core.org.dto.OrgDto;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class InviteServiceTest {

    MembershipRepository memberships = mock(MembershipRepository.class);
    InviteRepository invites = mock(InviteRepository.class);
    OrgRepository orgs = mock(OrgRepository.class);
    UserRepository users = mock(UserRepository.class);
    JavaMailSender mailSender = mock(JavaMailSender.class);
    InviteService service = new InviteService(new OrgAccess(memberships, mock(TenantFilter.class)), invites, memberships, orgs, users,
            mailSender, "noreply@shipsafe.local");

    void callerHasRole(Role role) {
        when(memberships.findByOrgIdAndUserId(1L, 7L)).thenReturn(Optional.of(new Membership(1L, 7L, role)));
    }

    @Test
    void emailsTheTokenButStoresOnlyItsHash() {
        callerHasRole(Role.ADMIN);
        when(orgs.findById(1L)).thenReturn(Optional.of(new Org("Acme")));
        when(invites.save(any(Invite.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(1L, 7L, "Bob@X.com", Role.VIEWER);

        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        assertEquals("bob@x.com", mail.getValue().getTo()[0]);
        String[] lines = mail.getValue().getText().split("\n");
        String token = lines[2];
        ArgumentCaptor<Invite> saved = ArgumentCaptor.forClass(Invite.class);
        verify(invites).save(saved.capture());
        assertEquals(Role.VIEWER, saved.getValue().getRole());
        assertTrue(saved.getValue().isPending());
        // hash of the emailed token must match what was stored
        when(invites.findByTokenHash(Hashing.sha256(token))).thenReturn(Optional.of(saved.getValue()));
        when(memberships.findByOrgIdAndUserId(1L, 9L)).thenReturn(Optional.empty());
        when(orgs.findById(1L)).thenReturn(Optional.of(new Org("Acme")));
        OrgDto joined = service.accept(9L, "bob@x.com", token);
        assertEquals(Role.VIEWER, joined.role());
    }

    @Test
    void developerCannotInvite() {
        callerHasRole(Role.DEVELOPER);

        assertThrows(ForbiddenException.class, () -> service.create(1L, 7L, "bob@x.com", Role.VIEWER));
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void cannotInviteSomeoneWhoIsAlreadyMember() {
        callerHasRole(Role.OWNER);
        User bob = mock(User.class);
        when(bob.getId()).thenReturn(9L);
        when(users.findByEmail("bob@x.com")).thenReturn(Optional.of(bob));
        when(memberships.findByOrgIdAndUserId(1L, 9L)).thenReturn(Optional.of(new Membership(1L, 9L, Role.VIEWER)));

        assertThrows(ConflictException.class, () -> service.create(1L, 7L, "bob@x.com", Role.VIEWER));
    }

    @Test
    void acceptWithOtherEmailIsForbidden() {
        Invite invite = new Invite(1L, "bob@x.com", Role.VIEWER, Hashing.sha256("t"), 7L, Instant.now().plusSeconds(60));
        when(invites.findByTokenHash(Hashing.sha256("t"))).thenReturn(Optional.of(invite));

        assertThrows(ForbiddenException.class, () -> service.accept(9L, "eve@x.com", "t"));
        verify(memberships, never()).save(any());
    }

    @Test
    void expiredInviteIsNotFound() {
        Invite invite = new Invite(1L, "bob@x.com", Role.VIEWER, Hashing.sha256("t"), 7L, Instant.now().minusSeconds(1));
        when(invites.findByTokenHash(Hashing.sha256("t"))).thenReturn(Optional.of(invite));

        assertThrows(NotFoundException.class, () -> service.accept(9L, "bob@x.com", "t"));
    }

    @Test
    void acceptedInviteCannotBeUsedTwice() {
        Invite invite = new Invite(1L, "bob@x.com", Role.VIEWER, Hashing.sha256("t"), 7L, Instant.now().plusSeconds(60));
        invite.markAccepted();
        when(invites.findByTokenHash(Hashing.sha256("t"))).thenReturn(Optional.of(invite));

        assertFalse(invite.isPending());
        assertThrows(NotFoundException.class, () -> service.accept(9L, "bob@x.com", "t"));
    }
}
