package es.upm.api.adapter.out.legal.mongo.engagementletter;

import es.upm.api.domain.model.EngagementLetter;
import es.upm.api.domain.model.EngagementLetterSummary;
import es.upm.api.domain.model.criteria.EngagementLetterFindCriteria;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.legal.EngagementLetterGateway;
import es.upm.miw.exception.ConflictException;
import es.upm.miw.exception.NotFoundException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.ReplaceOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Repository
@RequiredArgsConstructor
public class EngagementLetterAdapter implements EngagementLetterGateway {

    private final EngagementLetterRepository engagementLetterRepository;

    @Override
    public EngagementLetter create(EngagementLetter engagementLetter) {
        return this.engagementLetterRepository.save(new EngagementLetterEntity(engagementLetter)).toDomain();
    }

    @Override
    public void delete(UUID id) {
        this.engagementLetterRepository.deleteById(id);
    }

    private final MongoTemplate mongoTemplate;

    @Override
    public void updateIfUnsigned(EngagementLetter document) {
        Query unsigned = Query.query(Criteria.where("_id").is(document.getId())
                .and("acceptanceEngagementEntities.0").exists(false).and("wetSignature").ne(true));
        if (mongoTemplate.replace(unsigned, new EngagementLetterEntity(document), ReplaceOptions.none())
                .getMatchedCount() == 0) {
            throw new ConflictException("El documento ya no admite modificaciones");
        }
    }

    @Override
    public void update(UUID id, EngagementLetter engagementLetter) {
        if (!id.equals(engagementLetter.getId()) || !this.engagementLetterRepository.existsById(id)) {
            throw new NotFoundException("For update The EngagementLetter must exist: " + id);
        }
        this.engagementLetterRepository.save(new EngagementLetterEntity(engagementLetter));
    }

    @Override
    public Stream<EngagementLetter> find(EngagementLetterFindCriteria criteria) {
        Stream<EngagementLetterEntity> letters = this.engagementLetterRepository
                .findAll(Sort.by(Sort.Direction.DESC, "lastUpdatedDate")).stream();

        if (criteria.getOpened() != null) {
            letters = letters.filter(letter -> criteria.getOpened() == (letter.getClosingDate() == null));
        }

        if (criteria.getBudgetOnly() != null) {
            letters = letters.filter(letter -> criteria.getBudgetOnly().equals(letter.getBudgetOnly()));
        }

        if (StringUtils.hasText(criteria.getId())) {
            letters = letters.filter(letter -> letter.getId() != null
                    && letter.getId().toString().startsWith(criteria.getId()));
        }

        if (StringUtils.hasText(criteria.getLegalProcedureTitle())) {
            String titleLower = criteria.getLegalProcedureTitle().toLowerCase();
            letters = letters.filter(letter -> letter.getLegalProcedureEntities() != null &&
                    letter.getLegalProcedureEntities().stream()
                            .anyMatch(proc -> proc.getTitle() != null &&
                                    proc.getTitle().toLowerCase().contains(titleLower)));
        }

        return letters.map(EngagementLetterEntity::toDomain);
    }

    @Override
    public List<EngagementLetterSummary> readByIds(List<UUID> ids) {
        return this.engagementLetterRepository.readByIds(ids).stream()
                .map(letter -> new EngagementLetterSummary(letter.getId(),
                        UserSnapshot.builder().id(letter.getOwnerId()).build(),
                        letter.getLegalProcedureEntities().stream().map(LegalProcedureEntity::getTitle).toList()))
                .toList();
    }

    @Override
    public EngagementLetter read(UUID id) {
        return this.engagementLetterRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("The EngagementLetter ID doesn't exist: " + id))
                .toDomain();
    }

}
