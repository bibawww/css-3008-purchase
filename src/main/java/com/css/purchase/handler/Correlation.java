package com.css.purchase.handler;

import java.util.UUID;
import org.slf4j.MDC;

/** One correlation id per request. The filter chooses it, everybody else only reads it. */
public final class Correlation {

  public static final String HEADER = "X-Correlation-Id";
  public static final String MDC_KEY = "correlationId";

  private Correlation() {
  }

  /** Keeps a clean caller id. Blank, longer than 64, or with a space: a new UUID. */
  public static String clean(String raw) {
    if (raw == null || raw.isBlank() || raw.length() > 64) {
      return UUID.randomUUID().toString();
    }
    if (raw.chars().anyMatch(Character::isWhitespace)) {
      return UUID.randomUUID().toString();
    }
    return raw;
  }

  /** "missing" means the filter did not run. */
  public static String current() {
    String id = MDC.get(MDC_KEY);
    return id == null || id.isBlank() ? "missing" : id;
  }
}
