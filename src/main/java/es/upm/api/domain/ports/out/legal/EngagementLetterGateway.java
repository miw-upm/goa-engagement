package es.upm.api.domain.ports.out.legal;

import es.upm.api.domain.model.EngagementLetter;
import es.upm.api.domain.model.EngagementLetterSummary;
import es.upm.api.domain.model.criteria.EngagementLetterFindCriteria;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Repository
public interface EngagementLetterGateway {
    List<EngagementLetterSummary> readByIds(List<UUID> ids);

    EngagementLetter read(UUID id);

    EngagementLetter create(EngagementLetter engagementLetter);

    void delete(UUID id);

    void updateIfUnsigned(EngagementLetter document);

    void update(UUID id, EngagementLetter engagementLetter);

    Stream<EngagementLetter> find(EngagementLetterFindCriteria criteria);
}
