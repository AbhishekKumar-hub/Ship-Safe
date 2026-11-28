package dev.shipsafe.core.sdk;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import dev.shipsafe.core.auth.TokenService;
import dev.shipsafe.core.auth.User;
import dev.shipsafe.core.auth.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/**
 * Real app + real MySQL, cache switched off (these tests roll back, so "after commit" never runs;
 * the cache itself is covered by the unit tests). Rolls back after each test.
 */
@SpringBootTest(properties = "shipsafe.perf.config-cache-enabled=false")
@AutoConfigureMockMvc
@Transactional
class SdkConfigApiTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    UserRepository users;
    @Autowired
    TokenService tokenService;

    String token;
    long orgId;
    long flagId;
    long configId;
    long keyId;
    String apiKey;

    @BeforeEach
    void createFlagAndKeyForTheProductionEnvironment() throws Exception {
        token = tokenService.createAccessToken(users.save(new User("a-" + UUID.randomUUID() + "@test.com")));
        orgId = id(send(post("/v1/orgs"), "{\"name\":\"Acme\"}"));
        String project = send(post("/v1/orgs/" + orgId + "/projects"), "{\"name\":\"Shop\",\"key\":\"shop\"}");
        long projectId = id(project);
        long productionEnvId = ((Number) JsonPath.read(project, "$.environments[2].id")).longValue();
        flagId = id(send(post("/v1/orgs/" + orgId + "/projects/" + projectId + "/flags"), "{\"key\":\"new-checkout\",\"name\":\"New checkout\"}"));
        String flagConfigs = mockMvc.perform(get("/v1/orgs/" + orgId + "/flags/" + flagId + "/configs").header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
        java.util.List<Number> matching = JsonPath.read(flagConfigs, "$[?(@.environmentId==" + productionEnvId + ")].id");
        configId = matching.get(0).longValue();
        String created = send(post("/v1/orgs/" + orgId + "/environments/" + productionEnvId + "/api-keys"), "{\"name\":\"web\"}");
        apiKey = JsonPath.read(created, "$.key");
        keyId = id(created);
    }

    @Test
    void sdkGetsTheFlagsOfItsEnvironmentWithAnEtag() throws Exception {
        mockMvc.perform(get("/v1/sdk/config").header("X-API-Key", apiKey))
                .andExpect(status().isOk())
                .andExpect(header().exists("ETag"))
                .andExpect(jsonPath("$.flags", hasSize(1)))
                .andExpect(jsonPath("$.flags[0].key").value("new-checkout"))
                .andExpect(jsonPath("$.flags[0].enabled").value(false))
                .andExpect(jsonPath("$.flags[0].salt").isNotEmpty());
    }

    @Test
    void sameEtagGives304AndAChangeGivesANewEtag() throws Exception {
        String etag = mockMvc.perform(get("/v1/sdk/config").header("X-API-Key", apiKey))
                .andReturn().getResponse().getHeader("ETag");

        mockMvc.perform(get("/v1/sdk/config").header("X-API-Key", apiKey).header("If-None-Match", etag))
                .andExpect(status().isNotModified());

        mockMvc.perform(put("/v1/orgs/" + orgId + "/flags/" + flagId + "/configs/" + configId)
                        .header("If-Match", "0").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"defaultVariant\":\"on\",\"offVariant\":\"off\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/v1/sdk/config").header("X-API-Key", apiKey).header("If-None-Match", etag))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flags[0].enabled").value(true))
                .andExpect(header().string("ETag", org.hamcrest.Matchers.not(etag)));
    }

    @Test
    void killSwitchTurnsTheFlagOffEvenWhenTheVersionIsStale() throws Exception {
        mockMvc.perform(put("/v1/orgs/" + orgId + "/flags/" + flagId + "/configs/" + configId)
                        .header("If-Match", "0").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"defaultVariant\":\"on\",\"offVariant\":\"off\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/v1/orgs/" + orgId + "/flags/" + flagId + "/configs/" + configId + "/kill")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.version").value(2));

        mockMvc.perform(get("/v1/sdk/config").header("X-API-Key", apiKey))
                .andExpect(jsonPath("$.flags[0].enabled").value(false));
    }

    @Test
    void missingWrongOrRevokedKeyIsUnauthorized() throws Exception {
        mockMvc.perform(get("/v1/sdk/config")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v1/sdk/config").header("X-API-Key", "ss_nope")).andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/v1/orgs/" + orgId + "/api-keys/" + keyId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/v1/sdk/config").header("X-API-Key", apiKey)).andExpect(status().isUnauthorized());
    }

    @Test
    void aJwtIsNotAnApiKey() throws Exception {
        mockMvc.perform(get("/v1/sdk/config").header("X-API-Key", token)).andExpect(status().isUnauthorized());
    }

    private String send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
    }

    private static long id(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
