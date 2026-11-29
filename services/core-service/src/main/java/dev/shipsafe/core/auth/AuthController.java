package dev.shipsafe.core.auth;

import dev.shipsafe.core.auth.dto.AccessTokenResponse;
import dev.shipsafe.core.auth.dto.MeResponse;
import dev.shipsafe.core.auth.dto.OtpRequest;
import dev.shipsafe.core.auth.dto.OtpVerifyRequest;
import dev.shipsafe.core.auth.dto.TokenResponse;
import dev.shipsafe.core.common.CurrentUser;
import dev.shipsafe.core.common.UnauthorizedException;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth")
@RestController
@RequestMapping("/v1")
public class AuthController {

    private static final String REFRESH_COOKIE = "refresh_token";
    // Only the refresh endpoint receives the cookie, so other requests (and other sites) never carry it.
    private static final String REFRESH_PATH = "/v1/auth/refresh";

    private final AuthService authService;
    private final Duration refreshTtl;
    private final boolean cookieSecure;

    public AuthController(AuthService authService, @Value("${shipsafe.jwt.refresh-ttl}") Duration refreshTtl,
                          @Value("${shipsafe.jwt.cookie-secure}") boolean cookieSecure) {
        this.authService = authService;
        this.refreshTtl = refreshTtl;
        this.cookieSecure = cookieSecure;
    }

    @PostMapping("/auth/otp/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestOtp(@Valid @RequestBody OtpRequest request) {
        authService.requestOtp(request.email());
    }

    @PostMapping("/auth/otp/verify")
    public AccessTokenResponse verifyOtp(@Valid @RequestBody OtpVerifyRequest request, HttpServletResponse response) {
        return withRefreshCookie(authService.verifyOtp(request.email(), request.code()), response);
    }

    @PostMapping("/auth/refresh")
    public AccessTokenResponse refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
                                       HttpServletResponse response) {
        if (refreshToken == null) {
            throw new UnauthorizedException("Missing refresh cookie");
        }
        return withRefreshCookie(authService.refresh(refreshToken), response);
    }

    // Same path as the cookie, so the browser sends the cookie here too.
    @DeleteMapping("/auth/refresh")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
                       HttpServletResponse response) {
        if (refreshToken != null) {
            authService.logout(refreshToken);
        }
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString());
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return new MeResponse(CurrentUser.id(jwt), jwt.getClaimAsString("email"));
    }

    private AccessTokenResponse withRefreshCookie(TokenResponse tokens, HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie(tokens.refreshToken(), refreshTtl).toString());
        return new AccessTokenResponse(tokens.accessToken(), tokens.expiresInSeconds());
    }

    private ResponseCookie refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true).secure(cookieSecure).sameSite("Lax").path(REFRESH_PATH).maxAge(maxAge).build();
    }
}
