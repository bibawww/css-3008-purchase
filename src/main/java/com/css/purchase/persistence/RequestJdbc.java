package com.css.purchase.persistence;

import com.css.purchase.domain.PurchaseRequest;
import com.css.purchase.domain.RequestStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RequestJdbc {

  private final JdbcTemplate jdbc;

  public RequestJdbc(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public void insert(UUID id, String businessKey, String status, String title) {
    jdbc.update("""
        INSERT INTO purchase_request (id, business_key, status, title)
        VALUES (?, ?, ?, ?)
        """, id, businessKey, status, title);
  }

  public int count(String businessKey) {
    Integer n = jdbc.queryForObject(
        "SELECT count(*) FROM purchase_request WHERE business_key = ?",
        Integer.class,
        businessKey);
    return n == null ? 0 : n;
  }

  /** Reads the status back. Unknown text in the column throws, it never becomes a new status. */
  public Optional<RequestStatus> findStatus(String businessKey) {
    List<String> rows = jdbc.queryForList(
        "SELECT status FROM purchase_request WHERE business_key = ?",
        String.class,
        businessKey);
    return rows.stream().findFirst().map(RequestStatus::fromText);
  }

  /** Lab 4: read one row by its UUID. Empty when there is no such row. */
  public Optional<PurchaseRequest> findById(UUID id) {
    List<PurchaseRequest> rows = jdbc.query("""
        SELECT id, business_key, status, title
        FROM purchase_request
        WHERE id = ?
        """,
        (rs, i) -> new PurchaseRequest(
            rs.getObject("id", UUID.class),
            rs.getString("business_key"),
            RequestStatus.fromText(rs.getString("status")),
            rs.getString("title")),
        id);
    return rows.stream().findFirst();
  }

  /** Lab 5: one atomic UPDATE. Returns 0 when the row is not in the expected status any more. */
  public int updateStatus(UUID id, String fromStatus, String toStatus) {
    return jdbc.update(
        "UPDATE purchase_request SET status = ? WHERE id = ? AND status = ?",
        toStatus, id, fromStatus);
  }
}
