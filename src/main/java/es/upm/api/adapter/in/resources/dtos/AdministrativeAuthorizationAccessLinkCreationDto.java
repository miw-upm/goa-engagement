package es.upm.api.adapter.in.resources.dtos;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AdministrativeAuthorizationAccessLinkCreationDto(@NotNull UUID signerId) {
}
