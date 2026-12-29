package es.upm.api.domain.services;

import es.upm.api.domain.model.external.CompanyProfileSnapshot;
import es.upm.miw.exception.InfrastructureException;
import es.upm.miw.mail.Email;
import es.upm.miw.mail.EmailTemplateRenderer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SignedEngagementLetterEmailTemplateService {
    private static final String SUBJECT = "Firmado Hoja de Encargo";
    private static final String HTML_TEMPLATE_PATH = "templates/signed-engagement-letter.html";
    private static final String STORAGE_ERROR_SUBJECT = "[GOA] Error de almacenamiento en S3 - Hoja de encargo firmada";
    private static final String STORAGE_ERROR_TEMPLATE_PATH = "templates/engagement-letter-storage-error.html";

    private final CompanyProfileService companyProfileService;

    public Email buildHtmlEmail(String to, String firstName) {
        CompanyProfileSnapshot company = this.companyProfileService.read();
        if (company == null) {
            throw new InfrastructureException("El perfil de empresa no está disponible");
        }
        String body = EmailTemplateRenderer.render(HTML_TEMPLATE_PATH, Map.of(
                "FIRST_NAME", firstName,
                "COMPANY_NAME", HtmlUtils.htmlEscape(company.tradeName()),
                "COMPANY_ADDRESS", HtmlUtils.htmlEscape(company.streetAddress()),
                "COMPANY_PHONE", HtmlUtils.htmlEscape(company.phone()),
                "PRIVACY_EMAIL", HtmlUtils.htmlEscape(company.privacyEmail())
        ));
        return Email.builder().to(to).subject(SUBJECT).body(body).build();
    }

    public Email buildStorageErrorEmail(String to, UUID engagementLetterId) {
        String body = EmailTemplateRenderer.render(STORAGE_ERROR_TEMPLATE_PATH, Map.of(
                "ENGAGEMENT_LETTER_ID", engagementLetterId.toString()
        ));
        return Email.builder().to(to).subject(STORAGE_ERROR_SUBJECT).body(body).build();
    }
}
