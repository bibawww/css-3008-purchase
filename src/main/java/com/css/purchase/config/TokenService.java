package com.css.purchase.config;

import java.time.Instant;
import java.util.Collection;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Signs the access token. Claims: iss, sub, iat, exp, roles. No password, no personal data. */
@Service
public class TokenService {

  private final JwtEncoder encoder;
  private final JwtProperties props;

  public TokenService(JwtEncoder encoder, JwtProperties props) {
    this.encoder = encoder;
    this.props = props;
  }

  /** roles are names without the ROLE_ prefix. */
  public String issue(String username, Collection<String> roles) {
    Instant now = Instant.now();
    JwtClaimsSet claims = JwtClaimsSet.builder()
        .issuer(props.issuer())
        .subject(username)
        .issuedAt(now)
        .expiresAt(now.plus(props.ttl()))
        .claim("roles", roles)
        .build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  public long expiresInSeconds() {
    return props.ttl().toSeconds();
  }
}
