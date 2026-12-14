package com.css.purchase.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** secret: dev yaml or CSS_JWT_SECRET in prod. issuer and ttl: shared yaml. */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, String issuer, Duration ttl) {
}
