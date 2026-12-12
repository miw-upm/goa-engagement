package es.upm.api.domain.model;

import java.util.List;
import java.util.UUID;

public record EngagementLetterSummary(UUID id, List<String> procedureTitles) {
}
