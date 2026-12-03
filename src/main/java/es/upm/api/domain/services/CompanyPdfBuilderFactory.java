package es.upm.api.domain.services;

import es.upm.api.domain.model.external.CompanyProfileSnapshot;
import es.upm.api.domain.ports.out.support.CompanyProfileFinder;
import es.upm.miw.exception.BadGatewayException;
import es.upm.miw.exception.InfrastructureException;
import es.upm.miw.pdf.PdfBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
@Log4j2
public class CompanyPdfBuilderFactory {
    private static final Duration CACHE_DURATION = Duration.ofHours(24);

    private final CompanyProfileFinder companyProfileFinder;
    private Images images;

    public PdfBuilder create(CompanyProfileSnapshot company) {
        Images current = this.readImages();
        return new PdfBuilder(this.details(company), current.logo(), current.stamp());
    }

    public PdfBuilder createWithoutImages(CompanyProfileSnapshot company) {
        return new PdfBuilder(this.details(company), null, null);
    }

    private PdfBuilder.CompanyDetails details(CompanyProfileSnapshot company) {
        String address = "%s, %s %s".formatted(company.streetAddress(), company.postalCode(), company.city());
        return new PdfBuilder.CompanyDetails(company.tradeName(), company.legalName(), company.taxId(), address,
                company.phone(), company.contactEmail(), company.website());
    }

    private synchronized Images readImages() {
        if (this.images != null && Instant.now().isBefore(this.images.expiresAt())) {
            return this.images;
        }

        try {
            byte[] logo = this.companyProfileFinder.readLogo();
            byte[] stamp = this.companyProfileFinder.readStamp();
            if (logo != null && logo.length > 0 && stamp != null && stamp.length > 0) {
                this.images = new Images(logo, stamp, Instant.now().plus(CACHE_DURATION));
            }
        } catch (BadGatewayException exception) {
            log.warn("No se pudieron actualizar las imágenes del despacho: {}", exception.getMessage());
        }

        if (this.images == null) {
            throw new InfrastructureException("El logo o el sello del despacho no está disponible");
        }
        return this.images;
    }

    private record Images(byte[] logo, byte[] stamp, Instant expiresAt) {
    }
}
