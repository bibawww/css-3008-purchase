package com.css.purchase.domain;

/** The other system did not answer in time, or said "try later" (429, 5xx). */
public class DownstreamUnavailable extends RuntimeException {

  public DownstreamUnavailable(String message) {
    super(message);
  }
}
