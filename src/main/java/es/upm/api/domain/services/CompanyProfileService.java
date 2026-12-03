package es.upm.api.domain.services;

import es.upm.api.domain.model.external.CompanyProfileFullSnapshot;
import es.upm.api.domain.model.external.CompanyProfileSnapshot;
import es.upm.api.domain.ports.out.support.CompanyProfileFinder;
import es.upm.miw.exception.BadGatewayException;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
@Log4j2
public class CompanyProfileService {
    private static final Duration CACHE_DURATION = Duration.ofHours(24);

    private final CompanyProfileFinder companyProfileFinder;
    private CompanyProfileSnapshot profile;
    private Instant expiresAt;
    private CompanyProfileFullSnapshot fullProfile;
    private Instant fullProfileExpiresAt;

    public synchronized CompanyProfileFullSnapshot readFull() {
        if (this.fullProfile != null && Instant.now().isBefore(this.fullProfileExpiresAt)) {
            return this.fullProfile;
        }

        try {
            CompanyProfileFullSnapshot updated = this.companyProfileFinder.readFull();
            if (updated != null) {
                this.fullProfile = updated;
                this.fullProfileExpiresAt = Instant.now().plus(CACHE_DURATION);
            }
        } catch (BadGatewayException exception) {
            log.warn("No se pudo actualizar el perfil completo de goa-support: {}", exception.getMessage());
        }
        return this.fullProfile;
    }

    public synchronized CompanyProfileSnapshot read() {
        if (this.profile != null && Instant.now().isBefore(this.expiresAt)) {
            return this.profile;
        }

        try {
            CompanyProfileSnapshot updated = this.companyProfileFinder.read();
            if (updated != null) {
                this.profile = updated;
                this.expiresAt = Instant.now().plus(CACHE_DURATION);
            }
        } catch (BadGatewayException exception) {
            log.warn("No se pudo actualizar el perfil de goa-support: {}", exception.getMessage());
        }
        return this.profile;
    }
}
