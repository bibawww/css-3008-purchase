package com.css.purchase.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

@Configuration
public class AuthConfig {

  /** Delegating encoder: new hashes are BCrypt. */
  @Bean
  PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }

  /** Checks the name and the hash. Without users (prod) every login is a 401. */
  @Bean
  AuthenticationManager authenticationManager(
      ObjectProvider<UserDetailsService> users, PasswordEncoder encoder) {
    UserDetailsService service = users.getIfAvailable(() -> new InMemoryUserDetailsManager());
    DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
    provider.setUserDetailsService(service);
    provider.setPasswordEncoder(encoder);
    return new ProviderManager(provider);
  }
}
