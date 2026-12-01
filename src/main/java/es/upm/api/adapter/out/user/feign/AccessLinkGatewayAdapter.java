package es.upm.api.adapter.out.user.feign;

import es.upm.api.domain.model.external.AccessLinkSnapshot;
import es.upm.api.domain.ports.out.user.AccessLinkGateway;
import es.upm.miw.exception.BadGatewayException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AccessLinkGatewayAdapter implements AccessLinkGateway {
    private final GoaUserClient goaUserClient;

    @Override
    public AccessLinkSnapshot create(String scope, String mobile, UUID documentId, LocalDateTime expiresAt) {
        try {
            return this.goaUserClient.createAccessLink(
                    new GoaUserClient.AccessLinkCreationRequest(scope, mobile, documentId, expiresAt));
        } catch (Exception exception) {
            throw new BadGatewayException(exception.getMessage() + " on create access link", exception.getCause());
        }
    }

    @Override
    public AccessLinkSnapshot consume(String scope, String urlId, String token) {
        try {
            return this.goaUserClient.consumeAccessLinkToken(scope, urlId, token);
        } catch (Exception exception) {
            throw new BadGatewayException(exception.getMessage() + " on consume", exception.getCause());
        }
    }
}
