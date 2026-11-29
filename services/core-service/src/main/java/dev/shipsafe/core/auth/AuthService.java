package dev.shipsafe.core.auth;

import dev.shipsafe.core.auth.dto.TokenResponse;
import dev.shipsafe.core.common.Hashing;
import dev.shipsafe.core.common.UnauthorizedException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final SecureRandom random = new SecureRandom();
    private final OtpService otpService;
    private final TokenService tokenService;
    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final Duration refreshTtl;

    public AuthService(OtpService otpService, TokenService tokenService, UserRepository users,
                       RefreshTokenRepository refreshTokens, @Value("${shipsafe.jwt.refresh-ttl}") Duration refreshTtl) {
        this.otpService = otpService;
        this.tokenService = tokenService;
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.refreshTtl = refreshTtl;
    }

    public void requestOtp(String email) {
        otpService.sendCode(normalize(email));
    }

    /** First successful login creates the user. */
    @Transactional
    public TokenResponse verifyOtp(String email, String code) {
        String normalized = normalize(email);
        otpService.verifyCode(normalized, code);
        User user = users.findByEmail(normalized).orElseGet(() -> users.save(new User(normalized)));
        return issueTokens(user);
    }

    /** Each refresh token works once. Using it gives a new pair (rotation). */
    @Transactional
    public TokenResponse refresh(String refreshToken) {
        RefreshToken stored = refreshTokens.findByTokenHash(Hashing.sha256(refreshToken))
                .filter(RefreshToken::isUsable)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));
        stored.revoke();
        User user = users.findById(stored.getUserId())
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));
        return issueTokens(user);
    }

    /** Sign out: the refresh token stops working. An unknown token is ignored. */
    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.findByTokenHash(Hashing.sha256(refreshToken)).ifPresent(RefreshToken::revoke);
    }

    private TokenResponse issueTokens(User user) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(new RefreshToken(user.getId(), Hashing.sha256(refreshToken), Instant.now().plus(refreshTtl)));
        return new TokenResponse(tokenService.createAccessToken(user), refreshToken, tokenService.accessTtlSeconds());
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
