package com.css.purchase.config;

import com.css.purchase.client.DownstreamRestClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** Registers the downstream settings and builds the one RestClient from them. */
@Configuration
@EnableConfigurationProperties(DownstreamProperties.class)
public class DownstreamConfig {

  @Bean
  RestClient downstreamRestClient(RestClient.Builder builder, DownstreamProperties props) {
    return DownstreamRestClient.create(builder, props);
  }
}
