package es.upm.api.domain.ports.out.user;

import es.upm.api.domain.model.external.AccessLinkSnapshot;

import java.time.LocalDateTime;
import java.util.UUID;

public interface AccessLinkGateway {
    AccessLinkSnapshot create(String scope, String mobile, UUID documentId, LocalDateTime expiresAt);

    AccessLinkSnapshot consume(String scope, String urlId, String token);
}
