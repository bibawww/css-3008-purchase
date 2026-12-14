package com.css.purchase.handler;

import com.css.purchase.config.RequestService;
import com.css.purchase.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Uses a 400 from the advice. The 401 and 403 ids are proven on a real server in SecurityIntegrationTest. */
@WebMvcTest(PurchaseRequestController.class)
@ContextConfiguration(classes = {
        PurchaseRequestController.class, ApiExceptionHandler.class,
        SecurityConfig.class, CorrelationFilter.class})
class CorrelationFilterTest {

    private static final String BAD_ID_URL = "/api/v1/purchase-requests/PR-1";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    RequestService service;

    @MockitoBean
    JwtDecoder jwtDecoder;

    private static RequestPostProcessor employee() {
        return jwt().jwt(j -> j.subject("employee"))
                .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
    }

    @Test
    void cleanHeaderIsEchoedInHeaderAndBody() throws Exception {
        mvc.perform(get(BAD_ID_URL).with(employee()).header("X-Correlation-Id", "purch-4421"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("X-Correlation-Id", "purch-4421"))
                .andExpect(jsonPath("$.correlationId").value("purch-4421"));
    }

    @Test
    void missingHeaderGetsOneGeneratedIdEverywhere() throws Exception {
        MvcResult result = mvc.perform(get(BAD_ID_URL).with(employee()))
                .andExpect(status().isBadRequest())
                .andReturn();

        String fromHeader = result.getResponse().getHeader("X-Correlation-Id");
        assertTrue(fromHeader != null && fromHeader.matches("[0-9a-f-]{36}"));
        assertTrue(result.getResponse().getContentAsString().contains("\"correlationId\":\"" + fromHeader + "\""));
    }

    @Test
    void headerOf65CharsIsReplacedAndBothPlacesMatch() throws Exception {
        String tooLong = "x".repeat(65);
        MvcResult result = mvc.perform(get(BAD_ID_URL).with(employee()).header("X-Correlation-Id", tooLong))
                .andExpect(status().isBadRequest())
                .andReturn();

        String fromHeader = result.getResponse().getHeader("X-Correlation-Id");
        assertNotEquals(tooLong, fromHeader);
        assertTrue(result.getResponse().getContentAsString().contains("\"correlationId\":\"" + fromHeader + "\""));
    }

    @Test
    void headerWithASpaceIsReplaced() {
        String cleaned = Correlation.clean("has space");
        assertNotEquals("has space", cleaned);
        assertEquals("purch-1", Correlation.clean("purch-1"));
    }
}
