package com.css.purchase.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * The rules table from the README, in the same order. The first match wins.
 * Roles: EMPLOYEE (junior), MANAGER (senior). Locked action: approve.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

  @Bean
  ApiAuthenticationEntryPoint apiAuthenticationEntryPoint(ObjectMapper mapper) {
    return new ApiAuthenticationEntryPoint(mapper);
  }

  @Bean
  ApiAccessDeniedHandler apiAccessDeniedHandler(ObjectMapper mapper) {
    return new ApiAccessDeniedHandler(mapper);
  }

  @Bean
  SecurityFilterChain apiChain(HttpSecurity http,
      ApiAuthenticationEntryPoint entryPoint, ApiAccessDeniedHandler deniedHandler)
      throws Exception {
    http
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .authorizeHttpRequests(auth -> auth
            .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
            // only health and info are exposed; env, heapdump and the rest answer 404
            .requestMatchers("/actuator/**").permitAll()
            .requestMatchers("/", "/index.html", "/app.css", "/app.js", "/favicon.ico").permitAll()
            .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
            .requestMatchers("/error").permitAll()
            .requestMatchers(HttpMethod.POST, "/api/v1/purchase-requests/*/approve")
                .hasRole("MANAGER")
            .requestMatchers("/api/v1/**", "/api/me").hasAnyRole("EMPLOYEE", "MANAGER")
            .anyRequest().denyAll())
        .oauth2ResourceServer(oauth -> oauth
            .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
            .authenticationEntryPoint(entryPoint)
            .accessDeniedHandler(deniedHandler))
        .exceptionHandling(e -> e
            .authenticationEntryPoint(entryPoint)
            .accessDeniedHandler(deniedHandler));
    return http.build();
  }

  /** The roles live in the "roles" claim. hasRole("MANAGER") looks for ROLE_MANAGER. */
  private static JwtAuthenticationConverter jwtAuthenticationConverter() {
    JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
    authorities.setAuthoritiesClaimName("roles");
    authorities.setAuthorityPrefix("ROLE_");
    JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(authorities);
    return converter;
  }
}
