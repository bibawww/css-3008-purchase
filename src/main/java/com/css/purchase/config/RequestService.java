package com.css.purchase.config;

import com.css.purchase.domain.ApprovalNotifier;
import com.css.purchase.domain.BudgetChecker;
import com.css.purchase.domain.DuplicateRequest;
import com.css.purchase.domain.PurchaseRequest;
import com.css.purchase.domain.RequestId;
import com.css.purchase.domain.RequestNotFound;
import com.css.purchase.domain.RequestStatus;
import com.css.purchase.domain.Rule;
import com.css.purchase.domain.TransitionNotAllowed;
import com.css.purchase.persistence.RequestJdbc;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RequestService {

  private static final Logger log = LoggerFactory.getLogger(RequestService.class);
  private static final String INSERT_STATUS = RequestStatus.DRAFT.name();

  private final Rule rules;
  private final RequestJdbc requests;
  private final ApprovalNotifier notifier;
  private final BudgetChecker budget;

  /** Kept for the Lab 3 tests: no budget system, so the check does nothing. */
  public RequestService(Rule rules, RequestJdbc requests, ApprovalNotifier notifier) {
    this(rules, requests, notifier, key -> { });
  }

  @Autowired
  public RequestService(
      Rule rules, RequestJdbc requests, ApprovalNotifier notifier, BudgetChecker budget) {
    this.rules = rules;
    this.requests = requests;
    this.notifier = notifier;
    this.budget = budget;
  }

  /** Checks the rules, then tells the outside world when the request is approved. */
  public RequestStatus move(String businessKey, RequestStatus from, RequestStatus to) {
    rules.check(from, to);
    if (to == RequestStatus.APPROVED) {
      notifier.approved(businessKey);
    }
    return to;
  }

  /** One transaction per call. Duplicate business key -> DuplicateRequest, first row stays. */
  @Transactional
  public void register(RequestId id, String businessKey, String title) {
    requireKey(businessKey);
    try {
      requests.insert(UUID.fromString(id.value()), businessKey, INSERT_STATUS, title);
    } catch (DuplicateKeyException ex) { // SQLState 23505
      throw new DuplicateRequest(businessKey); // unchecked -> rollback
    }
  }

  /** Lab 4: registers one row under a fresh UUID and returns it. */
  @Transactional
  public PurchaseRequest create(String businessKey, String title) {
    RequestId id = RequestId.newId();
    register(id, businessKey, title);
    return new PurchaseRequest(
        UUID.fromString(id.value()), businessKey, RequestStatus.fromText(INSERT_STATUS), title);
  }

  /** Lab 4: reads one row by UUID. Does not change anything. */
  @Transactional(readOnly = true)
  public PurchaseRequest getById(UUID id) {
    return requests.findById(id).orElseThrow(() -> new RequestNotFound(id));
  }

  /**
   * Lab 5 + 6: the locked action. Only MANAGER. The budget check is a REQUIRED call: it runs
   * before the status change, and when it fails the row stays as it was.
   * No @Transactional on purpose: no database transaction is held open during the HTTP call.
   */
  @PreAuthorize("hasRole('MANAGER')")
  public PurchaseRequest approve(UUID id, String actor) {
    PurchaseRequest current = getById(id);
    if (current.status() == RequestStatus.APPROVED) {
      return current; // second approve: nothing to do, the budget system is not called again
    }
    try {
      rules.check(current.status(), RequestStatus.APPROVED);
    } catch (IllegalStateException ex) {
      throw new TransitionNotAllowed(current.status(), RequestStatus.APPROVED);
    }
    budget.check(current.businessKey()); // DownstreamUnavailable / DownstreamRejected stop here
    int changed = requests.updateStatus(
        id, current.status().name(), RequestStatus.APPROVED.name());
    if (changed == 0) {
      throw new TransitionNotAllowed(current.status(), RequestStatus.APPROVED);
    }
    log.info("purchase request {} approved by {}", id, actor);
    notifier.approved(current.businessKey());
    return new PurchaseRequest(id, current.businessKey(), RequestStatus.APPROVED, current.title());
  }

  /** ONE transaction, two INSERTs. The second fails, so the first is rolled back too. */
  @Transactional
  public void insertTwice(String businessKey) {
    requireKey(businessKey);
    requests.insert(UUID.randomUUID(), businessKey, INSERT_STATUS, "Laptops for the lab");
    try {
      requests.insert(UUID.randomUUID(), businessKey, INSERT_STATUS, "Laptops again");
    } catch (DuplicateKeyException ex) {
      throw new DuplicateRequest(businessKey); // unchecked -> rollback
    }
  }

  public int count(String businessKey) {
    return requests.count(businessKey);
  }

  private static void requireKey(String businessKey) {
    if (businessKey == null || businessKey.isBlank()) {
      throw new IllegalArgumentException("business key must not be null or blank");
    }
  }
}
