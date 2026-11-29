package dev.shipsafe.gateway;

import org.springframework.cloud.gateway.support.ipresolver.XForwardedRemoteAddressResolver;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.util.DigestUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Decides who a request "belongs to" for rate limiting. The prefix keeps the buckets of different routes apart,
 * because Redis stores the buckets by this key only.
 */
@Configuration
public class RateLimitConfig {

    /** Behind Nginx the real address is the last X-Forwarded-For entry (the one Nginx added). Otherwise the socket address. */
    private final XForwardedRemoteAddressResolver addressResolver = XForwardedRemoteAddressResolver.maxTrustedIndex(1);

    @Bean
    KeyResolver ipKeyResolver() {
        return exchange -> Mono.just("auth:" + clientAddress(exchange));
    }

    /** One app has one API key but many end users, so the key alone would limit all users together. Key + address does not. */
    @Bean
    KeyResolver sdkKeyResolver() {
        return exchange -> {
            String apiKey = exchange.getRequest().getHeaders().getFirst("X-API-Key");
            if (apiKey == null) {
                apiKey = exchange.getRequest().getQueryParams().getFirst("apiKey"); // EventSource cannot send headers
            }
            String keyId = apiKey == null ? "none" : DigestUtils.md5DigestAsHex(apiKey.getBytes()); // not stored in clear in Redis
            return Mono.just("sdk:" + keyId + ":" + clientAddress(exchange));
        };
    }

    /**
     * Logged-in users are limited by user id; if there is no user (rejected anyway), by address.
     * @Primary because Spring's rate limiter filter needs one default resolver; each route still names its own in application.yml.
     */
    @Bean
    @Primary
    KeyResolver userKeyResolver() {
        return exchange -> ReactiveSecurityContextHolder.getContext()
                .map(context -> "api:" + context.getAuthentication().getName())
                .defaultIfEmpty("api:" + clientAddress(exchange));
    }

    private String clientAddress(ServerWebExchange exchange) {
        var address = addressResolver.resolve(exchange);
        return address.getAddress() != null ? address.getAddress().getHostAddress() : "unknown";
    }
}
