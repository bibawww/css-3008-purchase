package com.css.purchase.client;

import com.css.purchase.domain.BudgetChecker;
import com.css.purchase.domain.DownstreamRejected;
import com.css.purchase.domain.DownstreamUnavailable;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/** Adapter for the budget port. One POST, never repeated. Spring types stop here. */
@Component
public class HttpBudgetChecker implements BudgetChecker {

  private final RestClient client;

  public HttpBudgetChecker(RestClient downstreamRestClient) {
    this.client = downstreamRestClient;
  }

  @Override
  public void check(String businessKey) {
    try {
      client.post()
          .uri("/budget/check")
          .contentType(MediaType.APPLICATION_JSON)
          .body(Map.of("businessKey", businessKey))
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientResponseException ex) {
      throw map(ex.getStatusCode().value());
    } catch (ResourceAccessException ex) {
      throw new DownstreamUnavailable("downstream timeout or unreachable");
    }
  }

  static RuntimeException map(int status) {
    if (status == 429 || status >= 500) {
      return new DownstreamUnavailable("downstream " + status);
    }
    return new DownstreamRejected("downstream " + status);
  }
}
