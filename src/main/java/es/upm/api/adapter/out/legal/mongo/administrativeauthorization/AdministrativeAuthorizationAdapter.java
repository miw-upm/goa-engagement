package es.upm.api.adapter.out.legal.mongo.administrativeauthorization;

import es.upm.api.domain.model.AdministrativeAuthorization;
import es.upm.api.domain.model.AdministrativeAuthorizationSignature;
import es.upm.api.domain.model.criteria.AdministrativeAuthorizationFindCriteria;
import es.upm.api.domain.ports.out.legal.AdministrativeAuthorizationGateway;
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

import java.util.UUID;
import java.util.stream.Stream;

@Repository
@RequiredArgsConstructor
public class AdministrativeAuthorizationAdapter implements AdministrativeAuthorizationGateway {
    private final AdministrativeAuthorizationRepository administrativeAuthorizationRepository;

    @Override
    public void create(AdministrativeAuthorization administrativeAuthorization) {
        this.administrativeAuthorizationRepository.save(
                new AdministrativeAuthorizationEntity(administrativeAuthorization)
        );
    }

    @Override
    public AdministrativeAuthorization read(UUID id) {
        return this.administrativeAuthorizationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("The AdministrativeAuthorization ID doesn't exist: " + id))
                .toDomain();
    }

    private final MongoTemplate mongoTemplate;

    @Override
    public void updateIfUnsigned(AdministrativeAuthorization document) {
        Query unsigned = Query.query(Criteria.where("_id").is(document.getId())
                .and("signatureEntities.0").exists(false));
        if (mongoTemplate.replace(unsigned, new AdministrativeAuthorizationEntity(document), ReplaceOptions.none())
                .getMatchedCount() == 0) {
            throw new ConflictException("El documento ya no admite modificaciones");
        }
    }

    @Override
    public void update(UUID id, AdministrativeAuthorization administrativeAuthorization) {
        if (!id.equals(administrativeAuthorization.getId()) || !this.administrativeAuthorizationRepository.existsById(id)) {
            throw new NotFoundException("For update The AdministrativeAuthorization must exist: " + id);
        }
        this.administrativeAuthorizationRepository.save(
                new AdministrativeAuthorizationEntity(administrativeAuthorization)
        );
    }

    @Override
    public void delete(UUID id) {
        this.administrativeAuthorizationRepository.deleteById(id);
    }

    @Override
    public void signWithToken(UUID id, AdministrativeAuthorizationSignature signature) {
        AdministrativeAuthorization administrativeAuthorization = this.read(id);
        administrativeAuthorization.add(signature);
        this.administrativeAuthorizationRepository.save(
                new AdministrativeAuthorizationEntity(administrativeAuthorization)
        );
    }

    @Override
    public Stream<AdministrativeAuthorization> find(AdministrativeAuthorizationFindCriteria criteria) {
        Stream<AdministrativeAuthorization> administrativeAuthorizations = this.administrativeAuthorizationRepository
                .findAll(Sort.by(Sort.Direction.DESC, "lastUpdatedDate"))
                .stream()
                .map(AdministrativeAuthorizationEntity::toDomain);

        if (StringUtils.hasText(criteria.getPurpose())) {
            String purpose = criteria.getPurpose().toLowerCase();
            administrativeAuthorizations = administrativeAuthorizations
                    .filter(authorization -> authorization.getPurpose() != null &&
                            authorization.getPurpose().toLowerCase().contains(purpose));
        }
        if (criteria.getIsSigned() != null) {
            administrativeAuthorizations = administrativeAuthorizations
                    .filter(authorization -> criteria.getIsSigned().equals(authorization.isSigned()));
        }
        return administrativeAuthorizations;
    }
}
