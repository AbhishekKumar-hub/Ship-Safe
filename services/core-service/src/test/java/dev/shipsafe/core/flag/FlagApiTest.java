package dev.shipsafe.core.flag;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

/** Real app + real MySQL. Rolls back after each test. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FlagApiTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    UserRepository users;
    @Autowired
    TokenService tokenService;

    String token;
    long orgId;
    long projectId;
    long flagId;
    long configId;

    @BeforeEach
    void createOrgProjectAndFlag() throws Exception {
        token = tokenService.createAccessToken(users.save(new User("a-" + UUID.randomUUID() + "@test.com")));
        orgId = id(send(post("/v1/orgs"), "{\"name\":\"Acme\"}", 201));
        projectId = id(send(post("/v1/orgs/" + orgId + "/projects"), "{\"name\":\"Shop\",\"key\":\"shop\"}", 201));
        flagId = id(send(post("/v1/orgs/" + orgId + "/projects/" + projectId + "/flags"),
                "{\"key\":\"new-checkout\",\"name\":\"New checkout\"}", 201));
        String configs = mockMvc.perform(get("/v1/orgs/" + orgId + "/flags/" + flagId + "/configs").header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
        configId = ((Number) JsonPath.read(configs, "$[0].id")).longValue();
    }

    @Test
    void newFlagHasThreeSwitchedOffConfigsAtVersionZero() throws Exception {
        mockMvc.perform(get("/v1/orgs/" + orgId + "/flags/" + flagId + "/configs").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].enabled").value(false))
                .andExpect(jsonPath("$[0].version").value(0));
    }

    @Test
    void savingWithTheRightVersionBumpsIt_andReusingTheOldVersionGives409() throws Exception {
        String body = "{\"enabled\":true,\"defaultVariant\":\"on\",\"offVariant\":\"off\","
                + "\"rules\":[{\"when\":{\"type\":\"attribute\",\"name\":\"country\",\"op\":\"EQ\",\"value\":\"IN\"},"
                + "\"serve\":{\"split\":[{\"variant\":\"on\",\"percent\":20},{\"variant\":\"off\",\"percent\":80}]}}]}";

        mockMvc.perform(put(configUrl()).header("If-Match", "0").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.rules[0].when.name").value("country"))
                .andExpect(jsonPath("$.rules[0].serve.split[0].percent").value(20));

        mockMvc.perform(put(configUrl()).header("If-Match", "\"0\"").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void invalidRuleReturns400AndSavesNothing() throws Exception {
        String badSplit = "{\"enabled\":true,\"defaultVariant\":\"on\",\"offVariant\":\"off\","
                + "\"rules\":[{\"when\":{\"type\":\"attribute\",\"name\":\"a\",\"op\":\"EQ\",\"value\":\"x\"},"
                + "\"serve\":{\"split\":[{\"variant\":\"on\",\"percent\":50},{\"variant\":\"off\",\"percent\":40}]}}]}";

        mockMvc.perform(put(configUrl()).header("If-Match", "0").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(badSplit))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/v1/orgs/" + orgId + "/flags/" + flagId + "/configs").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$[0].version").value(0));
    }

    @Test
    void missingOrMalformedInputGives400NotAServerError() throws Exception {
        mockMvc.perform(put(configUrl()).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put(configUrl()).header("If-Match", "abc").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"defaultVariant\":\"on\",\"offVariant\":\"off\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/v1/orgs").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateFlagKeyReturns409_andDeleteRemovesTheFlag() throws Exception {
        mockMvc.perform(post("/v1/orgs/" + orgId + "/projects/" + projectId + "/flags").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"key\":\"new-checkout\",\"name\":\"Again\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/v1/orgs/" + orgId + "/flags/" + flagId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/v1/orgs/" + orgId + "/projects/" + projectId + "/flags").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    private String configUrl() {
        return "/v1/orgs/" + orgId + "/flags/" + flagId + "/configs/" + configId;
    }

    private String send(MockHttpServletRequestBuilder request, String body, int expectedStatus) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(expectedStatus)).andReturn().getResponse().getContentAsString();
    }

    private static long id(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
