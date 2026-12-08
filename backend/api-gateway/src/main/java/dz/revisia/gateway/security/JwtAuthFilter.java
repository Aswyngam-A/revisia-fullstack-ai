package dz.revisia.gateway.security;

import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Runs on every request going through the gateway:
 * 1. removes any X-User-Id / X-User-Role sent by the client (they could be forged),
 * 2. lets the public path through,
 * 3. otherwise checks the JWT (signature + expiry) and forwards the user id and role to the service as headers.
 * The services trust these headers because only the gateway can reach them from outside.
 */
@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private static final String PUBLIC_PATH = "/api/auth/login";

    private final byte[] secret;

    public JwtAuthFilter(@Value("${jwt.secret}") String secret) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        // Step 1: never trust identity headers coming from the outside
        ServerHttpRequest.Builder cleaned = request.mutate().headers(h -> {
            h.remove("X-User-Id");
            h.remove("X-User-Role");
        });

        // Step 2: login is public; CORS preflight (OPTIONS) carries no token
        if (PUBLIC_PATH.equals(request.getPath().value()) || request.getMethod() == HttpMethod.OPTIONS) {
            return chain.filter(exchange.mutate().request(cleaned.build()).build());
        }

        // Step 3: check the token
        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return unauthorized(exchange);
        }
        try {
            SignedJWT jwt = SignedJWT.parse(header.substring("Bearer ".length()));
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            boolean valid = jwt.verify(new MACVerifier(secret))
                    && claims.getExpirationTime() != null
                    && claims.getExpirationTime().after(new Date());
            if (!valid) {
                return unauthorized(exchange);
            }
            cleaned.header("X-User-Id", claims.getSubject());
            cleaned.header("X-User-Role", claims.getStringClaim("role"));
            return chain.filter(exchange.mutate().request(cleaned.build()).build());
        } catch (Exception e) { // malformed token, bad signature...
            return unauthorized(exchange);
        }
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return -1; // before the routing filters
    }
}
