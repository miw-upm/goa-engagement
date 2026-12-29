package es.upm.api.domain.services;

import es.upm.api.domain.model.external.CompanyProfileSnapshot;
import es.upm.miw.mail.Email;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@SpringBootTest
@ActiveProfiles("test")
class SignedEngagementLetterEmailTemplateServiceIT {

    @Autowired
    private SignedEngagementLetterEmailTemplateService signedEngagementLetterEmailTemplateService;

    @MockitoBean
    private CompanyProfileService companyProfileService;

    @Test
    void testBuildStorageErrorEmail() {
        UUID id = UUID.randomUUID();
        Email email = signedEngagementLetterEmailTemplateService.buildStorageErrorEmail("admin@example.com", id);

        assertThat(email.getTo()).isEqualTo("admin@example.com");
        assertThat(email.getSubject()).isEqualTo("[GOA] Error de almacenamiento en S3 - Hoja de encargo firmada");
        assertThat(email.getBody()).contains(id.toString(), "PDF adjunto").doesNotContain("{{");
    }

    @Test
    void testBuildHtmlEmailSuccess() {
        given(this.companyProfileService.read()).willReturn(new CompanyProfileSnapshot(
                "Despacho de prueba", "Responsable de prueba", "00000000T", "Calle de prueba", "28000",
                "Madrid", "Madrid", "ES", "+34 600 000 000", "contacto@example.com",
                "privacidad@example.com", "https://example.com", "https://example.com/privacidad", "000 del ICAM"
        ));
        Email email = signedEngagementLetterEmailTemplateService.buildHtmlEmail(
                "client@example.com",
                "John"
        );

        assertThat(email)
                .isNotNull()
                .satisfies(result -> {
                    assertThat(result.getTo()).isEqualTo("client@example.com");
                    assertThat(result.getSubject()).isEqualTo("Firmado Hoja de Encargo");
                    assertThat(result.getBody()).isNotBlank();
                    assertThat(result.getBody()).contains("John", "Despacho de prueba", "privacidad@example.com");
                    assertThat(result.getBody()).doesNotContain("FIRST_NAME");
                });
    }
}
