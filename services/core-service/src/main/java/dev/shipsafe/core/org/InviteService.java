package dev.shipsafe.core.org;

import static dev.shipsafe.core.org.Role.ADMIN;
import static dev.shipsafe.core.org.Role.OWNER;

import dev.shipsafe.core.auth.UserRepository;
import dev.shipsafe.core.common.ConflictException;
import dev.shipsafe.core.common.ForbiddenException;
import dev.shipsafe.core.common.Hashing;
import dev.shipsafe.core.common.NotFoundException;
import dev.shipsafe.core.org.dto.InviteDto;
import dev.shipsafe.core.org.dto.OrgDto;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InviteService {

    static final Duration INVITE_TTL = Duration.ofDays(7);

    private final SecureRandom random = new SecureRandom();
    private final OrgAccess access;
    private final InviteRepository invites;
    private final MembershipRepository memberships;
    private final OrgRepository orgs;
    private final UserRepository users;
    private final JavaMailSender mailSender;
    private final String from;

    public InviteService(OrgAccess access, InviteRepository invites, MembershipRepository memberships,
                         OrgRepository orgs, UserRepository users, JavaMailSender mailSender,
                         @Value("${shipsafe.mail.from}") String from) {
        this.access = access;
        this.invites = invites;
        this.memberships = memberships;
        this.orgs = orgs;
        this.users = users;
        this.mailSender = mailSender;
        this.from = from;
    }

    /** The token goes only in the email. If the email fails, the whole transaction is undone. */
    @Transactional
    public InviteDto create(Long orgId, Long userId, String email, Role role) {
        access.requireRole(orgId, userId, OWNER, ADMIN);
        String normalized = email.trim().toLowerCase();
        boolean alreadyMember = users.findByEmail(normalized)
                .flatMap(u -> memberships.findByOrgIdAndUserId(orgId, u.getId()))
                .isPresent();
        if (alreadyMember) {
            throw new ConflictException(normalized + " is already a member");
        }

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Invite invite = invites.save(new Invite(orgId, normalized, role, Hashing.sha256(token), userId,
                Instant.now().plus(INVITE_TTL)));

        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(from);
        mail.setTo(normalized);
        mail.setSubject("You are invited to " + orgs.findById(orgId).orElseThrow().getName() + " on ShipSafe");
        mail.setText("You were invited as " + role + ". Log in to ShipSafe with this email and accept with this code:\n\n"
                + token + "\n\nThe invite expires in 7 days.");
        mailSender.send(mail);
        return toDto(invite);
    }

    @Transactional(readOnly = true)
    public List<InviteDto> listPending(Long orgId, Long userId) {
        access.requireRole(orgId, userId, OWNER, ADMIN);
        return invites.findByOrgIdAndAcceptedAtIsNull(orgId).stream()
                .filter(Invite::isPending)
                .map(InviteService::toDto)
                .toList();
    }

    @Transactional
    public void cancel(Long orgId, Long userId, Long inviteId) {
        access.requireRole(orgId, userId, OWNER, ADMIN);
        Invite invite = invites.findByIdAndOrgId(inviteId, orgId)
                .orElseThrow(() -> new NotFoundException("Invite not found"));
        invites.delete(invite);
    }

    /** Works only for the invited email, only once, only before it expires. */
    @Transactional
    public OrgDto accept(Long userId, String userEmail, String token) {
        Invite invite = invites.findByTokenHash(Hashing.sha256(token))
                .filter(Invite::isPending)
                .orElseThrow(() -> new NotFoundException("Invite not found or expired"));
        if (!invite.getEmail().equalsIgnoreCase(userEmail)) {
            throw new ForbiddenException("This invite was sent to a different email");
        }
        if (memberships.findByOrgIdAndUserId(invite.getOrgId(), userId).isPresent()) {
            throw new ConflictException("You are already a member");
        }
        memberships.save(new Membership(invite.getOrgId(), userId, invite.getRole()));
        invite.markAccepted();
        Org org = orgs.findById(invite.getOrgId()).orElseThrow();
        return new OrgDto(org.getId(), org.getName(), invite.getRole());
    }

    private static InviteDto toDto(Invite invite) {
        return new InviteDto(invite.getId(), invite.getEmail(), invite.getRole(), invite.getExpiresAt());
    }
}
