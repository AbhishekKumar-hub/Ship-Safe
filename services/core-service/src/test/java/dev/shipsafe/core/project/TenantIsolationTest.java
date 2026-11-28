package dev.shipsafe.core.project;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import dev.shipsafe.core.auth.TokenService;
import dev.shipsafe.core.auth.User;
import dev.shipsafe.core.auth.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Real app + real MySQL. Everything rolls back after each test. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TenantIsolationTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    UserRepository users;
    @Autowired
    TokenService tokenService;

    @Test
    void ownerCreatesOrgProjectAndKeyThroughTheApi() throws Exception {
        String alice = tokenFor("alice");
        long orgId = createOrg(alice, "Acme");

        String project = mockMvc.perform(withJson(post("/v1/orgs/" + orgId + "/projects"), alice,
                        "{\"name\":\"Checkout\",\"key\":\"checkout\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.environments", hasSize(3)))
                .andReturn().getResponse().getContentAsString();
        long envId = ((Number) JsonPath.read(project, "$.environments[2].id")).longValue();

        String created = mockMvc.perform(withJson(post("/v1/orgs/" + orgId + "/environments/" + envId + "/api-keys"),
                        alice, "{\"name\":\"web\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String fullKey = JsonPath.read(created, "$.key");

        mockMvc.perform(get("/v1/orgs/" + orgId + "/environments/" + envId + "/api-keys").header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(content().string(not(containsString(fullKey))));
    }

    @Test
    void duplicateProjectKeyReturns409() throws Exception {
        String alice = tokenFor("alice");
        long orgId = createOrg(alice, "Acme");
        String body = "{\"name\":\"Checkout\",\"key\":\"checkout\"}";
        mockMvc.perform(withJson(post("/v1/orgs/" + orgId + "/projects"), alice, body)).andExpect(status().isCreated());

        mockMvc.perform(withJson(post("/v1/orgs/" + orgId + "/projects"), alice, body)).andExpect(status().isConflict());
    }

    @Test
    void anotherOrgsUserCannotReadOrWriteMyOrg() throws Exception {
        String alice = tokenFor("alice");
        String bob = tokenFor("bob");
        long aliceOrg = createOrg(alice, "Alice Org");
        createOrg(bob, "Bob Org");

        mockMvc.perform(get("/v1/orgs/" + aliceOrg + "/projects").header("Authorization", "Bearer " + bob))
                .andExpect(status().isForbidden());
        mockMvc.perform(withJson(post("/v1/orgs/" + aliceOrg + "/projects"), bob, "{\"name\":\"X\",\"key\":\"xx\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/orgs").header("Authorization", "Bearer " + bob))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Bob Org"));
    }

    @Test
    void anotherOrgsEnvironmentIsNotFoundEvenForAnOwner() throws Exception {
        String alice = tokenFor("alice");
        String bob = tokenFor("bob");
        long aliceOrg = createOrg(alice, "Alice Org");
        long bobOrg = createOrg(bob, "Bob Org");
        String project = mockMvc.perform(withJson(post("/v1/orgs/" + aliceOrg + "/projects"), alice,
                        "{\"name\":\"P\",\"key\":\"pp\"}")).andReturn().getResponse().getContentAsString();
        long aliceEnv = ((Number) JsonPath.read(project, "$.environments[0].id")).longValue();

        // Bob is a real OWNER of his own org, but uses Alice's environment id inside his own org path
        mockMvc.perform(withJson(post("/v1/orgs/" + bobOrg + "/environments/" + aliceEnv + "/api-keys"), bob, "{\"name\":\"k\"}"))
                .andExpect(status().isNotFound());
    }

    private long createOrg(String token, String name) throws Exception {
        String body = mockMvc.perform(withJson(post("/v1/orgs"), token, "{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String tokenFor(String name) {
        User user = users.save(new User(name + "-" + UUID.randomUUID() + "@test.com"));
        return tokenService.createAccessToken(user);
    }

    private static MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder request, String token, String json) {
        return request.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content(json);
    }
}
