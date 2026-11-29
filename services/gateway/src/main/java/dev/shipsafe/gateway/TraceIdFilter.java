package dev.shipsafe.gateway;

import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Gives every request a trace id, passes it to core-service in X-Trace-Id and returns it in the response,
 * so one id links the browser, the gateway log and the service error body.
 * It also writes one access-log line. The line has the path only, never the query string,
 * because the SSE stream carries the API key there.
 */
@Component
public class TraceIdFilter implements WebFilter, Ordered {

    static final String HEADER = "X-Trace-Id";
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9-]{8,64}");
    private static final Logger log = LoggerFactory.getLogger(TraceIdFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String incoming = exchange.getRequest().getHeaders().getFirst(HEADER);
        // keep the caller's id only if it looks like an id (stops log injection with newlines or huge values)
        String traceId = incoming != null && SAFE_ID.matcher(incoming).matches() ? incoming : UUID.randomUUID().toString();
        long start = System.nanoTime();

        exchange.getResponse().getHeaders().set(HEADER, traceId);
        ServerWebExchange traced = exchange.mutate().request(r -> r.headers(h -> h.set(HEADER, traceId))).build();

        return chain.filter(traced).doFinally(signal -> log.info("{} {} -> {} in {} ms trace={}",
                exchange.getRequest().getMethod(), exchange.getRequest().getPath().value(),
                exchange.getResponse().getStatusCode() != null ? exchange.getResponse().getStatusCode().value() : "-",
                (System.nanoTime() - start) / 1_000_000, traceId));
    }

    /** Before Spring Security, so even a 401 or a CORS answer carries the trace id. */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
