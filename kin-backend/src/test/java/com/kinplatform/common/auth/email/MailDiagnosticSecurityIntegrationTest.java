package com.kinplatform.common.auth.email;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kinplatform.test.PostgresTestSupport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class MailDiagnosticSecurityIntegrationTest extends PostgresTestSupport {

    private static final String DIAGNOSTIC_PATH = "/admin/health/email/diagnostic";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MailDiagnosticService mailDiagnosticService;

    @Test
    void diagnostic_sinAutenticacion_devuelve403() throws Exception {
        mockMvc.perform(get(DIAGNOSTIC_PATH).param("to", "test@kin.test"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@kin.test", roles = "ADMIN")
    void diagnostic_conAdmin_esPermitido() throws Exception {
        when(mailDiagnosticService.diagnose("test@kin.test"))
                .thenReturn(new MailDiagnosticService.DiagnosticResult(
                        Map.of("enabled", false), false, null, false, null, List.of()));

        mockMvc.perform(get(DIAGNOSTIC_PATH).param("to", "test@kin.test"))
                .andExpect(status().isOk());
    }
}
