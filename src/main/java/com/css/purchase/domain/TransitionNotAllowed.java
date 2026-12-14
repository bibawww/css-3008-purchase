package com.css.purchase.domain;

/** The status policy forbids this move. The row does not change. */
public class TransitionNotAllowed extends RuntimeException {

  public TransitionNotAllowed(RequestStatus from, RequestStatus to) {
    super("move not allowed: " + from + " -> " + to);
  }
}
