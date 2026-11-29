package dev.shipsafe.core.auth;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.shipsafe.core.auth.dto.TokenResponse;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** The refresh token lives in an httpOnly cookie, scoped to the refresh endpoint. Never in the JSON body. */
@SpringBootTest
@AutoConfigureMockMvc
class RefreshCookieTest {

    @Autowired
    MockMvc mockMvc;
    @MockitoBean
    AuthService authService;

    @Test
    void verifySetsAnHttpOnlyCookieScopedToRefreshAndKeepsTheTokenOutOfTheBody() throws Exception {
        when(authService.verifyOtp("a@x.com", "123456")).thenReturn(new TokenResponse("access-1", "refresh-1", 900));

        mockMvc.perform(post("/v1/auth/otp/verify").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@x.com\",\"code\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-1"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(cookie().value("refresh_token", "refresh-1"))
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().path("refresh_token", "/v1/auth/refresh"))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Lax")));
    }

    @Test
    void refreshReadsTheCookieAndRotatesIt() throws Exception {
        when(authService.refresh("refresh-1")).thenReturn(new TokenResponse("access-2", "refresh-2", 900));

        mockMvc.perform(post("/v1/auth/refresh").cookie(new Cookie("refresh_token", "refresh-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-2"))
                .andExpect(cookie().value("refresh_token", "refresh-2"));
        verify(authService).refresh("refresh-1");
    }

    @Test
    void refreshWithoutCookieIs401() throws Exception {
        mockMvc.perform(post("/v1/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Set-Cookie", not(containsString("refresh_token=r"))));
    }

    @Test
    void logoutRevokesTheTokenAndExpiresTheCookie() throws Exception {
        mockMvc.perform(delete("/v1/auth/refresh").cookie(new Cookie("refresh_token", "refresh-1")))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("refresh_token", 0))
                .andExpect(cookie().path("refresh_token", "/v1/auth/refresh"));
        verify(authService).logout("refresh-1");
    }
}
