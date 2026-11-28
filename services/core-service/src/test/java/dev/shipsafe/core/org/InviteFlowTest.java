package dev.shipsafe.core.org;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import dev.shipsafe.core.auth.TokenService;
import dev.shipsafe.core.auth.User;
import dev.shipsafe.core.auth.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Real app + real MySQL; the mail sender is faked so we can read the token. Rolls back after each test. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class InviteFlowTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    UserRepository users;
    @Autowired
    TokenService tokenService;
    @MockitoBean
    JavaMailSender mailSender;

    @Test
    void invitedViewerJoinsCanReadButCannotWrite() throws Exception {
        User alice = newUser("alice");
        User bob = newUser("bob");
        String aliceToken = tokenService.createAccessToken(alice);
        String bobToken = tokenService.createAccessToken(bob);
        long orgId = createOrg(aliceToken);

        mockMvc.perform(json(post("/v1/orgs/" + orgId + "/invites"), aliceToken,
                        "{\"email\":\"" + bob.getEmail() + "\",\"role\":\"VIEWER\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/v1/orgs/" + orgId + "/invites").header("Authorization", "Bearer " + aliceToken))
                .andExpect(jsonPath("$", hasSize(1)));
        String inviteToken = emailedToken();

        mockMvc.perform(get("/v1/orgs/" + orgId + "/projects").header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(json(post("/v1/invites/accept"), bobToken, "{\"token\":\"" + inviteToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("VIEWER"));

        mockMvc.perform(get("/v1/orgs/" + orgId + "/projects").header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk());
        mockMvc.perform(json(post("/v1/orgs/" + orgId + "/projects"), bobToken, "{\"name\":\"X\",\"key\":\"xx\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/orgs/" + orgId + "/invites").header("Authorization", "Bearer " + aliceToken))
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(json(post("/v1/invites/accept"), bobToken, "{\"token\":\"" + inviteToken + "\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void someoneElseCannotUseTheInvite() throws Exception {
        String aliceToken = tokenService.createAccessToken(newUser("alice"));
        User bob = newUser("bob");
        String carolToken = tokenService.createAccessToken(newUser("carol"));
        long orgId = createOrg(aliceToken);
        mockMvc.perform(json(post("/v1/orgs/" + orgId + "/invites"), aliceToken,
                "{\"email\":\"" + bob.getEmail() + "\",\"role\":\"DEVELOPER\"}")).andExpect(status().isCreated());

        mockMvc.perform(json(post("/v1/invites/accept"), carolToken, "{\"token\":\"" + emailedToken() + "\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerRoleCannotBeGivenByInvite() throws Exception {
        String aliceToken = tokenService.createAccessToken(newUser("alice"));
        long orgId = createOrg(aliceToken);

        mockMvc.perform(json(post("/v1/orgs/" + orgId + "/invites"), aliceToken,
                        "{\"email\":\"bob@test.com\",\"role\":\"OWNER\"}"))
                .andExpect(status().isBadRequest());
    }

    private String emailedToken() {
        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        return mail.getValue().getText().split("\n")[2];
    }

    private long createOrg(String token) throws Exception {
        String body = mockMvc.perform(json(post("/v1/orgs"), token, "{\"name\":\"Acme\"}"))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private User newUser(String name) {
        return users.save(new User(name + "-" + UUID.randomUUID() + "@test.com"));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String token, String body) {
        return request.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
