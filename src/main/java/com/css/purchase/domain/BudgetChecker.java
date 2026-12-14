package com.css.purchase.domain;

/** Outbound port: ask the budget system before a request is approved. Implemented in `client`. */
@FunctionalInterface
public interface BudgetChecker {
  void check(String businessKey);
}
