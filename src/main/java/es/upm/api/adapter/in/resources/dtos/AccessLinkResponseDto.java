package es.upm.api.adapter.in.resources.dtos;

import es.upm.api.domain.model.external.AccessLinkSnapshot;

import java.util.UUID;

public record AccessLinkResponseDto(String scope, String urlId, String token, UUID documentId) {
    public AccessLinkResponseDto(AccessLinkSnapshot link) {
        this(link.getScope(), link.getUrlId(), link.getToken(), link.getDocumentId());
    }
}
