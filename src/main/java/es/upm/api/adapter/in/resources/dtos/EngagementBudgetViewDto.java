package es.upm.api.adapter.in.resources.dtos;

import es.upm.api.domain.model.EngagementLetter;
import es.upm.api.domain.model.external.CompanyProfileSnapshot;
import org.springframework.util.StringUtils;
import es.upm.miw.pdf.TextDictionary;

import java.util.List;
import java.util.Map;

public record EngagementBudgetViewDto(
        String title,
        String dateText,
        String introduction,
        String servicesTitle,
        List<ProcedureDto> procedures,
        String legalClause,
        String validityNotice,
        String preparedBy
) {
    public static EngagementBudgetViewDto from(EngagementLetter letter, CompanyProfileSnapshot company) {
        TextDictionary dictionary = new TextDictionary("templates/engagement-letter-texts.yml");
        return new EngagementBudgetViewDto(
                dictionary.getTitle("presupuesto"),
                letter.buildCreationDate(),
                dictionary.getText("responsable", Map.of("solicitante", letter.getOwner().getFirstName())),
                dictionary.getTitle("servicios"),
                letter.getLegalProcedures().stream()
                        .map(procedure -> new ProcedureDto(
                                procedure.getTitle(), procedure.buildFormatBudget(), procedure.getLegalTasks()))
                        .toList(),
                letter.getLegalClause(),
                dictionary.getText("aviso_presupuesto"),
                company != null && StringUtils.hasText(company.legalName())
                        ? dictionary.getText("firma", Map.of("nombreLegal", company.legalName()))
                        : null
        );
    }

    public record ProcedureDto(String title, String feeText, List<String> legalTasks) {
    }
}

