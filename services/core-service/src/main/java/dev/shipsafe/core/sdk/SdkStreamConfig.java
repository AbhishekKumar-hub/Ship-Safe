package dev.shipsafe.core.sdk;

import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Listens to the Redis channel so every core-service instance pushes changes to its own SSE clients. */
@Configuration
@EnableScheduling
public class SdkStreamConfig {

    @Bean
    RedisMessageListenerContainer configChangeListener(RedisConnectionFactory connectionFactory, SseHub hub) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener((message, pattern) ->
                hub.broadcast(Long.valueOf(new String(message.getBody(), StandardCharsets.UTF_8))),
                new ChannelTopic(ConfigChangeNotifier.CHANNEL));
        return container;
    }
}
