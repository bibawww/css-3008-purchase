package com.css.purchase.domain;

/** The other system answered, and said our request was wrong (4xx except 429). */
public class DownstreamRejected extends RuntimeException {

  public DownstreamRejected(String message) {
    super(message);
  }
}
