package es.upm.api.domain.model;

import com.fasterxml.jackson.annotation.JsonIncludeProperties;
import es.upm.api.domain.model.external.UserSnapshot;

import java.util.List;
import java.util.UUID;

public record EngagementLetterSummary(UUID id,
                                      @JsonIncludeProperties({"id", "firstName", "familyName"}) UserSnapshot owner,
                                      List<String> procedureTitles) {
}
