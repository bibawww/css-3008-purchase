package com.css.purchase.client;

import com.css.purchase.config.DownstreamProperties;
import org.slf4j.MDC;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Builds the RestClient from DownstreamProperties. One Duration is both timeouts. */
public final class DownstreamRestClient {

  private DownstreamRestClient() {
  }

  public static RestClient create(RestClient.Builder builder, DownstreamProperties props) {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(props.timeout());
    factory.setReadTimeout(props.timeout());
    return builder
        .baseUrl(props.baseUrl())
        .requestFactory(factory)
        .requestInterceptor((request, body, execution) -> {
          String id = MDC.get("correlationId");
          if (id != null) {
            request.getHeaders().set("X-Correlation-Id", id);
          }
          return execution.execute(request, body);
        })
        .build();
  }
}
