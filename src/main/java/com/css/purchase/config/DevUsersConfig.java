package com.css.purchase.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/** Two classroom users for the laptop. Not shipped in prod. Passwords are stored as hashes. */
@Configuration
@Profile("dev")
public class DevUsersConfig {

  @Bean
  UserDetailsService devUsers(PasswordEncoder encoder) {
    UserDetails employee = User.withUsername("employee")
        .password(encoder.encode("employee-dev"))
        .roles("EMPLOYEE")
        .build();
    UserDetails manager = User.withUsername("manager")
        .password(encoder.encode("manager-dev"))
        .roles("MANAGER")
        .build();
    return new InMemoryUserDetailsManager(employee, manager);
  }
}
