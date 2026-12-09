package com.kinplatform.common.pricing.stripe;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kinplatform.test.PostgresTestSupport;
import com.stripe.model.Event;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class StripeSecurityIntegrationTest extends PostgresTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private StripeService stripeService;

    @Test
    void checkout_sinAutenticacion_esRechazado() throws Exception {
        mockMvc.perform(post("/stripe/create-checkout-session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void webhook_sinFirma_devuelve400() throws Exception {
        when(stripeService.constructWebhookEvent("{}", null))
                .thenThrow(new RuntimeException("missing signature"));

        mockMvc.perform(post("/stripe/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void webhook_conFirmaValida_devuelve200() throws Exception {
        Event event = mock(Event.class);
        when(stripeService.constructWebhookEvent("{}", "sig")).thenReturn(event);
        when(stripeService.processWebhookEvent(event)).thenReturn(true);

        mockMvc.perform(post("/stripe/webhook")
                        .header("Stripe-Signature", "sig")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }
}
