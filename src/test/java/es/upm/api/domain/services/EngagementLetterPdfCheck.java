package es.upm.api.domain.services;

import es.upm.api.adapter.out.user.feign.GoaUserClient;
import es.upm.api.domain.model.external.CompanyProfileFullSnapshot;
import es.upm.api.domain.model.external.CompanyProfileSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.support.CompanyProfileFinder;
import lombok.extern.log4j.Log4j2;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.BDDMockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.UUID;

import static es.upm.api.configurations.DatabaseSeederDev.*;
import static org.mockito.ArgumentMatchers.any;

@Log4j2
@SpringBootTest
@ActiveProfiles("test")
class EngagementLetterPdfCheck {

    @Autowired
    private EngagementLetterService engagementLetterService;

    @MockitoBean
    private GoaUserClient userFinderClient;

    @MockitoBean
    private CompanyProfileFinder companyProfileFinder;

    @BeforeEach
    void setUpCompanyProfile() {
        BDDMockito.given(this.companyProfileFinder.read()).willReturn(new CompanyProfileSnapshot(
                "Despacho de prueba", "Responsable de prueba", "00000000T", "Calle de prueba", "28000",
                "Madrid", "Madrid", "ES", "+34 600 000 000", "contacto@example.com",
                "privacidad@example.com", "https://example.com", "https://example.com/privacidad", "000 del ICAM"
        ));
        BDDMockito.given(this.companyProfileFinder.readFull()).willReturn(new CompanyProfileFullSnapshot(
                "Administración", "administracion@example.com",
                new CompanyProfileFullSnapshot.BankAccount("ES0000000000000000000000", "Banco de prueba", "Despacho de prueba")
        ));
        byte[] image = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a5ioAAAAASUVORK5CYII=");
        BDDMockito.given(this.companyProfileFinder.readLogo()).willReturn(image);
        BDDMockito.given(this.companyProfileFinder.readStamp()).willReturn(image);
    }

    @Test
    void testGenerateBudgePdfCheck() throws Exception {
        BDDMockito.given(this.userFinderClient.readUserById(any(UUID.class)))
                .willReturn(mockedC0User());
        byte[] pdf = this.engagementLetterService.generatePdf(ID_0);
        Path output = Path.of("target", "presupuesto-check.pdf");
        Files.write(output, pdf);
        log.info("PDF generado en: {}", output.toAbsolutePath());
    }

    @Test
    void testGenerateLetterPdfCheck() throws Exception {
        BDDMockito.given(this.userFinderClient.readUserById(any(UUID.class)))
                .willReturn(mockedC0User());
        byte[] pdf = this.engagementLetterService.generatePdf(ID_4);
        Path output = Path.of("target", "hoja-check.pdf");
        Files.write(output, pdf);
        log.info("PDF generado en: {}", output.toAbsolutePath());
    }

    private UserSnapshot mockedC0User() {
        return UserSnapshot.builder()
                .id(C_0)
                .firstName("c1")
                .familyName("family-c1")
                .mobile("666666000")
                .identity("66666603E")
                .email("c1@gmail.com")
                .build();
    }
}
