package es.upm.api.domain.ports.out.support;

import es.upm.api.domain.model.external.CompanyProfileSnapshot;

public interface CompanyProfileFinder {
    CompanyProfileSnapshot read();
}
