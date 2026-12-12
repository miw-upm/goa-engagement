package es.upm.api.adapter.in.resources;

import es.upm.api.adapter.in.resources.dtos.AcceptanceEngagementCreationDto;
import es.upm.api.adapter.in.resources.dtos.EngagementBudgetViewDto;
import es.upm.api.adapter.in.resources.dtos.EngagementAccessLinkCreationDto;
import es.upm.api.adapter.in.resources.dtos.AccessLinkResponseDto;
import es.upm.api.adapter.in.resources.dtos.ReadStatusDto;
import es.upm.api.domain.model.AcceptanceEngagement;
import es.upm.api.domain.model.EngagementLetter;
import es.upm.api.domain.model.EngagementLetterSummary;
import es.upm.api.domain.model.criteria.EngagementLetterFindCriteria;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.services.CompanyProfileService;
import es.upm.api.domain.services.EngagementLetterService;
import es.upm.miw.device.DeviceInfoResolver;
import es.upm.miw.security.Security;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@PreAuthorize(Security.ADMIN_MANAGER_LAWYER_OPERATOR)
@RestController
@RequestMapping(EngagementLetterResource.ENGAGEMENT_LETTER)
@RequiredArgsConstructor
public class EngagementLetterResource {
    public static final String ENGAGEMENT_LETTER = "/engagement-letters";
    public static final String BATCH = "/batch";
    public static final String ID_ID = "/{id}";
    public static final String READ_ENGAGEMENT_LETTER = "/" + EngagementLetterService.READ_ENGAGEMENT_LETTER_SCOPE;
    public static final String ACCESS_LINKS = "/access-links";
    public static final String PENDING_SIGNERS = "/pending-signers";
    public static final String SIGN_ENGAGEMENT_LETTER = "/" + EngagementLetterService.SIGN_ENGAGEMENT_LETTER_SCOPE;
    public static final String URL_ID_TOKEN_ID = "/{urlId}/{token}";
    public static final String VIEW = "/view";
    public static final String CLOSE = "/close";
    public static final String READ_STATUS = "/read-status";

    private final EngagementLetterService engagementLetterService;
    private final CompanyProfileService companyProfileService;

    @PreAuthorize(Security.ADMIN_MANAGER)
    @PostMapping
    public EngagementLetter create(@Valid @RequestBody EngagementLetter engagementLetter) {
        return this.engagementLetterService.create(engagementLetter);
    }

    @PostMapping(BATCH)
    public List<EngagementLetterSummary> readByIds(@RequestBody List<UUID> ids) {
        return this.engagementLetterService.readByIds(ids);
    }

    @GetMapping(ID_ID)
    public EngagementLetter read(@PathVariable UUID id, Authentication authentication) {
        EngagementLetter engagementLetter = this.engagementLetterService.read(id);
        if (authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_lawyer".equals(authority.getAuthority()))
                && engagementLetter.getLegalProcedures() != null) {
            engagementLetter.getLegalProcedures().forEach(procedure -> procedure.setBudget(null));
        }
        return engagementLetter;
    }

    @PreAuthorize(Security.ADMIN_MANAGER_OPERATOR)
    @GetMapping(value = ID_ID + VIEW, produces = MediaType.APPLICATION_PDF_VALUE)
    public byte[] readPdf(@PathVariable UUID id) {
        return this.engagementLetterService.generatePdf(id);
    }

    @PreAuthorize(Security.ADMIN_MANAGER)
    @PutMapping(ID_ID)
    public void update(@PathVariable UUID id, @Valid @RequestBody EngagementLetter engagementLetter) {
        this.engagementLetterService.update(id, engagementLetter);
    }

    @PreAuthorize(Security.ADMIN_MANAGER_LAWYER_OPERATOR_URL_TOKEN)
    @PostMapping(ID_ID + CLOSE)
    public void closeEngagement(@PathVariable UUID id) {
        this.engagementLetterService.close(id);
    }

    @PreAuthorize(Security.ADMIN)
    @DeleteMapping(ID_ID)
    public void delete(@PathVariable UUID id) {
        this.engagementLetterService.delete(id);
    }

    @GetMapping
    public List<EngagementLetter> find(@ModelAttribute EngagementLetterFindCriteria criteria) {
        return this.engagementLetterService.find(criteria).toList();
    }

    @PostMapping(ID_ID + ACCESS_LINKS)
    public AccessLinkResponseDto createAccessLink(@PathVariable UUID id,
                                                           @RequestBody EngagementAccessLinkCreationDto creation) {
        return new AccessLinkResponseDto(this.engagementLetterService.createAccessLink(id, creation.signerId()));
    }

    @GetMapping(ID_ID + PENDING_SIGNERS)
    public List<UserSnapshot> findPendingSigners(@PathVariable UUID id) {
        return this.engagementLetterService.findPendingSigners(id).toList();
    }

    @PreAuthorize(Security.ALL)
    @GetMapping(value = READ_ENGAGEMENT_LETTER + URL_ID_TOKEN_ID, produces = MediaType.APPLICATION_PDF_VALUE)
    public byte[] readPdfWithToken(@PathVariable String urlId, @PathVariable String token) {
        return this.engagementLetterService.readPdfWithToken(READ_ENGAGEMENT_LETTER.substring(1), urlId, token);
    }

    @PreAuthorize(Security.ALL)
    @GetMapping(value = READ_ENGAGEMENT_LETTER + URL_ID_TOKEN_ID, produces = MediaType.APPLICATION_JSON_VALUE)
    public EngagementBudgetViewDto readBudgetWithToken(@PathVariable String urlId, @PathVariable String token) {
        return EngagementBudgetViewDto.from(
                this.engagementLetterService.readBudgetWithToken(READ_ENGAGEMENT_LETTER.substring(1), urlId, token),
                this.companyProfileService.read());
    }


    @PreAuthorize(Security.ALL)
    @GetMapping(value = SIGN_ENGAGEMENT_LETTER + URL_ID_TOKEN_ID, produces = MediaType.APPLICATION_PDF_VALUE)
    public byte[] readBeforeSigningWithToken(@PathVariable String urlId, @PathVariable String token) {
        return this.engagementLetterService.readPdfWithToken(SIGN_ENGAGEMENT_LETTER.substring(1), urlId, token);
    }

    @PreAuthorize(Security.ALL)
    @GetMapping(SIGN_ENGAGEMENT_LETTER + URL_ID_TOKEN_ID + READ_STATUS)
    public ReadStatusDto hasBeenReadBeforeSigningWithToken(@PathVariable String urlId, @PathVariable String token) {
        return ReadStatusDto.builder()
                .read(this.engagementLetterService.hasBeenReadWithToken(SIGN_ENGAGEMENT_LETTER.substring(1), urlId, token))
                .build();
    }

    @PreAuthorize(Security.ALL)
    @PatchMapping(value = SIGN_ENGAGEMENT_LETTER + URL_ID_TOKEN_ID)
    public void signWithToken(@PathVariable String urlId, @PathVariable String token,
                              @RequestBody AcceptanceEngagementCreationDto acceptanceCreation,
                              HttpServletRequest request) {
        AcceptanceEngagement acceptance = AcceptanceEngagement.builder()
                .signatureToken(token)
                .documentAccepted(acceptanceCreation.getDocumentAccepted())
                .deviceInfo(DeviceInfoResolver.resolve(request))
                .build();
        this.engagementLetterService.signWithToken(SIGN_ENGAGEMENT_LETTER.substring(1), urlId, acceptance);
    }
}
