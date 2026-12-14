package com.css.purchase.handler;

import com.css.purchase.config.RequestService;
import com.css.purchase.config.SecurityConfig;
import com.css.purchase.domain.PurchaseRequest;
import com.css.purchase.domain.RequestStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = {
        PurchaseRequestController.class, MeController.class, ApiExceptionHandler.class,
        SecurityConfig.class, CorrelationFilter.class})
class SecurityWebTest {

    private static final String BASE = "/api/v1/purchase-requests";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    RequestService service;

    @MockitoBean
    JwtDecoder jwtDecoder;

    private static RequestPostProcessor as(String name, String role) {
        return jwt().jwt(j -> j.subject(name))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void noTokenIs401AndServiceIsNotCalled() throws Exception {
        mvc.perform(get(BASE + "/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("valid token required"));

        verifyNoInteractions(service);
    }

    @Test
    void juniorOnLockedActionIs403AndServiceIsNotCalled() throws Exception {
        mvc.perform(post(BASE + "/" + UUID.randomUUID() + "/approve").with(as("employee", "EMPLOYEE")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("not allowed for your role"));

        verifyNoInteractions(service);
    }

    @Test
    void seniorOnLockedActionSucceedsAndServiceIsCalled() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.approve(id, "manager"))
                .thenReturn(new PurchaseRequest(id, "PR-1", RequestStatus.APPROVED, "Laptops"));

        mvc.perform(post(BASE + "/" + id + "/approve").with(as("manager", "MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        verify(service).approve(id, "manager");
    }

    @Test
    void noTokenOnLockedActionIs401() throws Exception {
        mvc.perform(post(BASE + "/" + UUID.randomUUID() + "/approve"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        verifyNoInteractions(service);
    }

    @Test
    void juniorMayReadTheResource() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.getById(id)).thenReturn(new PurchaseRequest(id, "PR-1", RequestStatus.DRAFT, "Laptops"));

        mvc.perform(get(BASE + "/" + id).with(as("employee", "EMPLOYEE")))
                .andExpect(status().isOk());
    }

    @Test
    void meReturnsTheNameFromTheToken() throws Exception {
        mvc.perform(get("/api/me").with(as("manager", "MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("manager"))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_MANAGER"));
    }

    @Test
    void meWithoutTokenIs401() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized());
    }
}
