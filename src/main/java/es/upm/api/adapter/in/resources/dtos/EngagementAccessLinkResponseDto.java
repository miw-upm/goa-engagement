package es.upm.api.adapter.in.resources.dtos;

import es.upm.api.domain.model.external.AccessLinkSnapshot;

import java.util.UUID;

public record EngagementAccessLinkResponseDto(String scope, String urlId, String token, UUID documentId) {
    public EngagementAccessLinkResponseDto(AccessLinkSnapshot link) {
        this(link.getScope(), link.getUrlId(), link.getToken(), link.getDocumentId());
    }
}
