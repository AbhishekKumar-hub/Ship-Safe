package dev.shipsafe.core.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.shipsafe.core.common.UnauthorizedException;
import dev.shipsafe.core.project.ApiKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * The stream endpoint with the config service faked, so no database is needed.
 * The Redis test uses the real Redis, to prove the pub/sub wiring.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SseStreamTest {

    static final long ORG = 1L;
    static final long ENV = 424242L; // unlikely to clash with a real environment id in Redis

    @Autowired
    MockMvc mockMvc;
    @Autowired
    SseHub hub;
    @Autowired
    StringRedisTemplate redis;
    @MockitoBean
    SdkConfigService configService;

    @BeforeEach
    void keyAndSnapshots() {
        when(configService.authenticate("ss_ok")).thenReturn(new ApiKey(ORG, ENV, "web", "ss_ok", "hash"));
        when(configService.authenticate("ss_bad")).thenThrow(new UnauthorizedException("Invalid API key"));
        when(configService.forEnvironment(eq(ORG), eq(ENV), any())).thenReturn(new SdkConfigService.Result(false, 5, "{\"version\":5}"));
    }

    @Test
    void firstConnectSendsConnectedCommentThenTheFullSnapshotWithItsVersionAsId() throws Exception {
        MvcResult result = mockMvc.perform(get("/v1/sdk/stream").param("apiKey", "ss_ok"))
                .andExpect(request().asyncStarted()).andReturn();

        String stream = result.getResponse().getContentAsString();
        assertTrue(stream.contains(": connected") || stream.contains(":connected"), stream);
        assertTrue(stream.contains("event:config"), stream);
        assertTrue(stream.contains("id:5"), stream);
        assertTrue(stream.contains("data: {\"version\":5}"), stream);
    }

    @Test
    void reconnectWithTheCurrentVersionGetsNoSnapshot() throws Exception {
        when(configService.forEnvironment(ORG, ENV, 5L)).thenReturn(new SdkConfigService.Result(true, 5, null));

        MvcResult result = mockMvc.perform(get("/v1/sdk/stream").param("apiKey", "ss_ok").header("Last-Event-ID", "5"))
                .andExpect(request().asyncStarted()).andReturn();

        String stream = result.getResponse().getContentAsString();
        assertTrue(stream.contains("connected"), stream);
        assertFalse(stream.contains("event:config"), stream);
    }

    @Test
    void reconnectWithAnOldVersionGetsTheNewSnapshot() throws Exception {
        when(configService.forEnvironment(ORG, ENV, 3L)).thenReturn(new SdkConfigService.Result(false, 5, "{\"version\":5}"));

        MvcResult result = mockMvc.perform(get("/v1/sdk/stream").param("apiKey", "ss_ok").param("since", "3"))
                .andExpect(request().asyncStarted()).andReturn();

        assertTrue(result.getResponse().getContentAsString().contains("id:5"));
    }

    @Test
    void heartbeatIsACommentLineAndBroadcastPushesToEveryConnectedClient() throws Exception {
        MvcResult first = mockMvc.perform(get("/v1/sdk/stream").param("apiKey", "ss_ok")).andReturn();
        MvcResult second = mockMvc.perform(get("/v1/sdk/stream").param("apiKey", "ss_ok")).andReturn();
        int before = hub.connectionCount();

        hub.sendHeartbeats();
        when(configService.forEnvironment(ORG, ENV, null)).thenReturn(new SdkConfigService.Result(false, 6, "{\"version\":6}"));
        hub.broadcast(ENV);

        for (MvcResult client : new MvcResult[]{first, second}) {
            String stream = client.getResponse().getContentAsString();
            assertTrue(stream.contains("heartbeat"), stream);
            assertTrue(stream.contains("id:6"), stream);
        }
        assertTrue(before >= 2);
    }

    @Test
    void invalidOrMissingKeyIsRejectedWithJson401() throws Exception {
        mockMvc.perform(get("/v1/sdk/stream").param("apiKey", "ss_bad")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v1/sdk/stream")).andExpect(status().isUnauthorized());
    }

    @Test
    void aRedisPubSubMessageReachesTheConnectedClient() throws Exception {
        MvcResult result = mockMvc.perform(get("/v1/sdk/stream").param("apiKey", "ss_ok")).andReturn();
        when(configService.forEnvironment(ORG, ENV, null)).thenReturn(new SdkConfigService.Result(false, 9, "{\"version\":9}"));

        redis.convertAndSend(ConfigChangeNotifier.CHANNEL, String.valueOf(ENV));

        String stream = "";
        for (int i = 0; i < 40 && !stream.contains("id:9"); i++) { // wait up to 4 s for the listener thread
            Thread.sleep(100);
            stream = result.getResponse().getContentAsString();
        }
        assertEquals(true, stream.contains("id:9"), stream);
    }
}
