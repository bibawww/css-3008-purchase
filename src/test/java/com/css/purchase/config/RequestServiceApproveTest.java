package com.css.purchase.config;

import com.css.purchase.domain.ApprovalNotifier;
import com.css.purchase.domain.BudgetChecker;
import com.css.purchase.domain.DownstreamRejected;
import com.css.purchase.domain.DownstreamUnavailable;
import com.css.purchase.domain.PurchaseRequest;
import com.css.purchase.domain.RequestNotFound;
import com.css.purchase.domain.RequestStatus;
import com.css.purchase.domain.Rule;
import com.css.purchase.domain.TransitionNotAllowed;
import com.css.purchase.domain.TransitionRule;
import com.css.purchase.domain.UnapprovedCannotOrder;
import com.css.purchase.persistence.RequestJdbc;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** README column: the budget call is REQUIRED. A failure keeps the row as it was. */
class RequestServiceApproveTest {

    private final Rule rules = new UnapprovedCannotOrder(new TransitionRule());
    private final RequestJdbc requests = mock(RequestJdbc.class);
    private final ApprovalNotifier notifier = mock(ApprovalNotifier.class);
    private final BudgetChecker budget = mock(BudgetChecker.class);
    private final RequestService service = new RequestService(rules, requests, notifier, budget);
    private final UUID id = UUID.randomUUID();

    private void stored(RequestStatus status) {
        when(requests.findById(id)).thenReturn(Optional.of(new PurchaseRequest(id, "PR-1", status, "Laptops")));
    }

    @Test
    void budgetOkApprovesTheRow() {
        stored(RequestStatus.DRAFT);
        when(requests.updateStatus(id, "DRAFT", "APPROVED")).thenReturn(1);

        PurchaseRequest result = service.approve(id, "manager");

        assertEquals(RequestStatus.APPROVED, result.status());
        verify(budget).check("PR-1");
        verify(requests).updateStatus(id, "DRAFT", "APPROVED");
        verify(notifier).approved("PR-1");
    }

    @Test
    void timeoutKeepsTheRowUnchanged() {
        stored(RequestStatus.DRAFT);
        doThrow(new DownstreamUnavailable("timeout")).when(budget).check("PR-1");

        assertThrows(DownstreamUnavailable.class, () -> service.approve(id, "manager"));

        verify(requests, never()).updateStatus(any(), any(), any());
        verifyNoInteractions(notifier);
    }

    @Test
    void rejectedKeepsTheRowUnchanged() {
        stored(RequestStatus.DRAFT);
        doThrow(new DownstreamRejected("downstream 400")).when(budget).check("PR-1");

        assertThrows(DownstreamRejected.class, () -> service.approve(id, "manager"));

        verify(requests, never()).updateStatus(any(), any(), any());
    }

    @Test
    void secondApproveDoesNotCallTheBudgetAgain() {
        stored(RequestStatus.APPROVED);

        PurchaseRequest result = service.approve(id, "manager");

        assertEquals(RequestStatus.APPROVED, result.status());
        verifyNoInteractions(budget);
        verify(requests, never()).updateStatus(any(), any(), any());
    }

    @Test
    void orderedRequestCannotBeApproved() {
        stored(RequestStatus.ORDERED);

        assertThrows(TransitionNotAllowed.class, () -> service.approve(id, "manager"));

        verifyNoInteractions(budget);
        verify(requests, never()).updateStatus(any(), any(), any());
    }

    @Test
    void missingRowIsNotFound() {
        when(requests.findById(id)).thenReturn(Optional.empty());

        assertThrows(RequestNotFound.class, () -> service.approve(id, "manager"));

        verifyNoInteractions(budget);
    }
}
