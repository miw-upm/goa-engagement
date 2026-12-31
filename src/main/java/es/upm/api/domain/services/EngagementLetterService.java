package es.upm.api.domain.services;

import es.upm.api.domain.model.*;
import es.upm.api.domain.model.criteria.EngagementLetterFindCriteria;
import es.upm.api.domain.model.external.AccessLinkSnapshot;
import es.upm.api.domain.model.external.CompanyProfileFullSnapshot;
import es.upm.api.domain.model.external.CompanyProfileSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.legal.EngagementLetterGateway;
import es.upm.api.domain.ports.out.support.EmailWriter;
import es.upm.api.domain.ports.out.user.AccessLinkGateway;
import es.upm.api.domain.ports.out.user.UserFinder;
import es.upm.miw.exception.BadGatewayException;
import es.upm.miw.exception.ClientBusinessException;
import es.upm.miw.exception.InfrastructureException;
import es.upm.miw.pdf.PdfBuilder;
import es.upm.miw.pdf.TextDictionary;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.openpdf.text.Element;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Log4j2
public class EngagementLetterService {
    public static final String READ_ENGAGEMENT_LETTER_SCOPE = "read-engagement-letter";
    public static final String SIGN_ENGAGEMENT_LETTER_SCOPE = "sign-engagement-letter";
    private static final int BUDGET_LINK_DURATION_DAYS = 100;

    private final EngagementLetterGateway engagementLetterGateway;
    private final EngagementLetterDocumentService documents;
    private final AccessLinkGateway accessLinkGateway;
    private final UserFinder userFinder;
    private final CustomerFileDownloadService customerFileDownloadService;
    private final EmailWriter emailWriter;
    private final SignedEngagementLetterEmailTemplateService signedEngagementLetterEmailTemplateService;
    private final PasswordEncoder passwordEncoder;
    private final CompanyProfileService companyProfileService;
    private final CompanyPdfBuilderFactory companyPdfBuilderFactory;

    public EngagementLetter create(EngagementLetter engagementLetter) {
        engagementLetter.setFileReference(null);
        engagementLetter.setId(UUID.randomUUID());
        engagementLetter.setOwner(this.userFinder.readByMobile(engagementLetter.getOwner().getMobile()));
        engagementLetter.setLastUpdatedDate(LocalDate.now());
        if (engagementLetter.getAttachments() != null) {
            engagementLetter.getAttachments().forEach(
                    attachment -> attachment.setId(this.userFinder.readByMobile(attachment.getMobile()).getId())
            );
        }
        return this.engagementLetterGateway.create(engagementLetter);
    }

    public List<EngagementLetterSummary> readByIds(List<UUID> ids) {
        var letters = this.engagementLetterGateway.readByIds(ids);
        var ownerIds = letters.stream().map(letter -> letter.owner().getId()).filter(Objects::nonNull).distinct().toList();
        var owners = this.userFinder.readByIds(ownerIds).stream()
                .collect(Collectors.toMap(UserSnapshot::getId, user -> user));
        return letters.stream().map(letter -> new EngagementLetterSummary(letter.id(),
                owners.getOrDefault(letter.owner().getId(), letter.owner()), letter.procedureTitles())).toList();
    }

    public EngagementLetter read(UUID id) {
        EngagementLetter engagementLetter = this.engagementLetterGateway.read(id);
        engagementLetter.setOwner(this.userFinder.readById(engagementLetter.getOwner().getId()));
        Optional.ofNullable(engagementLetter.getAttachments())
                .ifPresent(attachments -> engagementLetter.setAttachments(
                        attachments.stream()
                                .map(userDto -> this.userFinder.readById(userDto.getId()))
                                .toList()
                ));
        return engagementLetter;
    }

    public void update(UUID id, EngagementLetter engagementLetter) {
        var current = this.engagementLetterGateway.read(id);
        current.requireEditable();
        engagementLetter.setAcceptanceEngagements(current.getAcceptanceEngagements());
        engagementLetter.setFileReference(current.getFileReference());
        engagementLetter.setLastUpdatedDate(LocalDate.now());
        engagementLetter.setId(id);
        this.engagementLetterGateway.updateIfUnsigned(engagementLetter);
    }

    public void delete(UUID id) {
        this.engagementLetterGateway.delete(id);
    }

    public Stream<EngagementLetter> find(EngagementLetterFindCriteria criteria) {
        Stream<EngagementLetter> letters = this.engagementLetterGateway.find(criteria);
        if (StringUtils.hasText(criteria.getClient())) {
            List<UUID> clientIds = this.userFinder.find(criteria.getClient()).stream()
                    .map(UserSnapshot::getId)
                    .toList();
            letters = letters.filter(letter -> letter.isClientInLetter(clientIds));
        }
        return letters
                .map(letter -> {
                    letter.setOwner(this.userFinder.readById(letter.getOwner().getId()));
                    Optional.ofNullable(letter.getAttachments())
                            .ifPresent(attachments -> letter.setAttachments(
                                            letter.getAttachments().stream()
                                                    .map(user -> this.userFinder.readById(user.getId()))
                                                    .toList()
                                    )
                            );
                    return letter;
                });
    }

    public AccessLinkSnapshot createAccessLink(UUID id, UUID signerId) {
        EngagementLetter letter = this.read(id);
        if (Boolean.TRUE.equals(letter.getBudgetOnly())) {
            return this.accessLinkGateway.create(READ_ENGAGEMENT_LETTER_SCOPE, letter.getOwner().getMobile(), id,
                    LocalDateTime.now().plusDays(BUDGET_LINK_DURATION_DAYS));
        }

        if (signerId == null) {
            throw new ClientBusinessException("Seleccione un firmante");
        }
        UserSnapshot signer = this.findPendingSigners(letter)
                .filter(user -> signerId.equals(user.getId()))
                .findFirst()
                .orElseThrow(() -> new ClientBusinessException("El firmante seleccionado no está pendiente de firma"));
        return this.accessLinkGateway.create(SIGN_ENGAGEMENT_LETTER_SCOPE, signer.getMobile(), id, null);
    }

    public Stream<UserSnapshot> findPendingSigners(UUID id) {
        return this.findPendingSigners(this.read(id));
    }

    private Stream<UserSnapshot> findPendingSigners(EngagementLetter letter) {
        if (Boolean.TRUE.equals(letter.getBudgetOnly())) {
            throw new ClientBusinessException("Un presupuesto no puede ser firmado");
        }
        if (!letter.areAllUsersComplete()) {
            throw new ClientBusinessException("Para poder firmar, tanto el propietario como los adjuntos deben estar totalmente completados");
        }
        if (letter.isSigned()) {
            throw new ClientBusinessException("Todos los intervinientes ya han firmado");
        }
        return letter.findPendingSigners().stream();
    }

    public byte[] generatePdf(UUID engagementLetterId) {
        return generatePdf(this.read(engagementLetterId));
    }

    private byte[] generatePdf(EngagementLetter letter) {
        TextDictionary dict = new TextDictionary("templates/engagement-letter-texts.yml");
        boolean isBudgetOnly = Boolean.TRUE.equals(letter.getBudgetOnly());
        CompanyProfileSnapshot company = this.companyProfileService.read();
        if (company == null || !StringUtils.hasText(company.legalName())) {
            throw new InfrastructureException("El perfil de empresa no está disponible");
        }
        String signature = dict.getText("firma", Map.of("nombreLegal", company.legalName()));
        PdfBuilder pdf = this.companyPdfBuilderFactory.create(company)
                .header()
                .space(2)
                .title(dict.getTitle(isBudgetOnly ? "presupuesto" : "hoja"))
                .space()
                .paragraphBold(letter.buildCreationDate(), Element.ALIGN_RIGHT)
                .space();
        if (isBudgetOnly) {
            pdf.paragraphBold(dict.getText("responsable", Map.of("solicitante", letter.getOwner().getFirstName())));
        } else {
            pdf.paragraph(dict.getText("intervinientes", Map.of(
                    "clientes", letter.buildClientsFullNameIdentity(),
                    "nombreLegal", company.legalName(),
                    "nif", company.taxId(),
                    "colegiacion", company.barRegistration(),
                    "direccion", company.streetAddress() + ", " + company.city()
            )));
        }
        this.buildServicesSection(pdf, dict, letter);
        if (letter.getLegalClause() != null) {
            pdf.space().paragraph(letter.getLegalClause()).space();
        }
        if (isBudgetOnly) {
            this.buildBudgetFooter(pdf, dict, signature);
        } else {
            this.buildEngagementLetterFooter(pdf, dict, letter, company, signature);
        }
        return pdf.footer().build();
    }

    private void buildServicesSection(PdfBuilder pdf, TextDictionary dict, EngagementLetter letter) {
        pdf.section(dict.getText("servicios"));
        for (LegalProcedure procedure : letter.getLegalProcedures()) {
            pdf
                    .paragraphBold(procedure.getTitle())
                    .paragraphBold(procedure.buildFormatBudget())
                    .list(procedure.getLegalTasks())
                    .space();
        }
    }

    private void buildBudgetFooter(PdfBuilder pdf, TextDictionary dict, String signature) {
        pdf.space()
                .paragraphBold(dict.getTitle("aviso_presupuesto"))
                .paragraph(dict.getText("aviso_presupuesto"))
                .signatureLine(signature);
    }

    private void buildEngagementLetterFooter(PdfBuilder pdf, TextDictionary dict, EngagementLetter letter,
                                             CompanyProfileSnapshot company, String signature) {
        CompanyProfileFullSnapshot fullProfile = this.companyProfileService.readFull();
        CompanyProfileFullSnapshot.BankAccount bank = fullProfile == null ? null : fullProfile.bankAccount();
        if (bank == null || !StringUtils.hasText(bank.iban()) || !StringUtils.hasText(bank.bankName())
                || !StringUtils.hasText(bank.accountHolder())) {
            throw new InfrastructureException("Los datos bancarios del despacho no están disponibles");
        }

        pdf.space()
                .paragraphBold(dict.getText("ejecucion_trabajos")).space()
                .section(dict.getTitle("pagos"))
                .list(letter.getPaymentMethods().stream().map(PaymentMethod::toString).toList())
                .section(dict.getTitle("bancos"))
                .list(List.of("Cuenta: " + bank.iban(), "Entidad: " + bank.bankName(),
                        "Titular: " + bank.accountHolder()))
                .section(dict.getTitle("combinacion_vias"))
                .paragraph(dict.getText("combinacion_vias"))
                .section(dict.getTitle("condiciones_generales"))
                .paragraphs(dict.getText("condiciones_generales"))
                .paragraphBold(dict.getText("nota_solidaridad")).space()
                .paragraph(dict.getText("desavenencias")).space()
                .paragraphBold(dict.getTitle("advertencias"))
                .numberedList(dict.getList("advertencia"))
                .section(dict.getTitle("seguro_rc"))
                .paragraph(dict.getText("seguro_rc"))
                .section(dict.getTitle("comunicaciones"))
                .paragraph(dict.getText("comunicaciones"))
                .section(dict.getTitle("proteccion_datos"))
                .paragraph(dict.getText("proteccion_datos", Map.of(
                        "nombreLegal", company.legalName(), "nif", company.taxId(),
                        "correoPrivacidad", company.privacyEmail(), "urlPrivacidad", company.privacyPolicyUrl()
                )))
                .section(dict.getTitle("jurisdiccion"))
                .paragraph(dict.getText("jurisdiccion")).space(3)
                .paragraphBold(dict.getTitle("aviso_importante"))
                .paragraph(dict.getText("aviso_hoja"));
        if (letter.isSigned()) {
            List<PdfBuilder.LeftSignature> leftSignatures = letter.getAcceptanceEngagements().stream()
                    .map(acceptance -> new PdfBuilder.LeftSignature(acceptance.toDonFullName(),
                            String.format("Firmado electrónicamente %s (CET)%nRef.: %s",
                                    acceptance.getSignatureAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")),
                                    acceptance.suffix()
                            )
                    )).toList();
            pdf.multiSignatureWithSignatures(leftSignatures, signature);
        } else {
            pdf.multiSignature(letter.buildClientsName(), signature);
        }
    }

    public EngagementLetter readBudgetWithToken(String scope, String urlId, String token) {
        AccessLinkSnapshot accessLink = this.accessLinkGateway.consume(scope, urlId, token);
        EngagementLetter letter = this.read(accessLink.getDocumentId());
        if (!Boolean.TRUE.equals(letter.getBudgetOnly())) {
            throw new ClientBusinessException("El enlace no corresponde a un presupuesto");
        }
        return letter;
    }


    public byte[] readPdfWithToken(String scope, String urlId, String token) {
        AccessLinkSnapshot accessLink = this.accessLinkGateway.consume(scope, urlId, token);
        UserSnapshot user = this.userFinder.readByUrlIdWithToken(scope, urlId, token);
        CustomerFileDownload customerFileDownload = CustomerFileDownload.builder()
                .customer(user)
                .documentType(scope)
                .documentId(accessLink.getDocumentId())
                .downloadToken(token).build();
        this.customerFileDownloadService.create(customerFileDownload);
        return this.generatePdf(accessLink.getDocumentId());
    }

    public boolean hasBeenReadWithToken(String scope, String urlId, String token) {
        AccessLinkSnapshot accessLink = this.accessLinkGateway.consume(scope, urlId, token);
        return this.customerFileDownloadService.existsByDocumentId(accessLink.getDocumentId());
    }

    public void signWithToken(String scope, String urlId, AcceptanceEngagement acceptance) {
        AccessLinkSnapshot accessLink = this.accessLinkGateway
                .consume(scope, urlId, acceptance.getSignatureToken());
        UserSnapshot user = this.userFinder.readByUrlIdWithToken(scope, urlId, acceptance.getSignatureToken());
        acceptance.setSignatureAt(LocalDateTime.now());
        acceptance.setSignerId(user.getId());
        acceptance.setSignerFullName(user.toFullName());
        acceptance.setSignerIdentity(user.getIdentity());
        acceptance.setMobile(user.getMobile());
        acceptance.setSignerEmail(user.getEmail());
        EngagementLetter letter = this.engagementLetterGateway.read(accessLink.getDocumentId());
        letter.add(acceptance);
        this.encode(acceptance);
        this.engagementLetterGateway.update(letter.getId(), letter);

        if (!Boolean.TRUE.equals(letter.getBudgetOnly()) && !Boolean.TRUE.equals(letter.getWetSignature())
                && letter.isSigned()) {
            this.archiveAndSend(this.read(letter.getId()));
        }
    }

    private void encode(AcceptanceEngagement acceptance) {
        acceptance.setSignerIdentity(this.passwordEncoder.encode(acceptance.getSignerIdentity()));
        acceptance.setSignerEmail(this.passwordEncoder.encode(acceptance.getSignerEmail()));
        acceptance.setSignatureToken(this.passwordEncoder.encode(acceptance.getSignatureToken()));
        acceptance.getDeviceInfo().setIpAddress(this.passwordEncoder.encode(acceptance.getDeviceInfo().getIpAddress()));
    }

    private void archiveAndSend(EngagementLetter letter) {
        byte[] pdf = this.generatePdf(letter);
        String fileName = "Hoja de Encargo.pdf";
        try {
            documents.archive(letter, pdf);
        } catch (RuntimeException exception) {
            log.error("No se pudo archivar la hoja de encargo {}", letter.getId(), exception);
            notifyAdministration(letter.getId(), pdf, fileName);
        }
        List<String> failedEmails = Stream.concat(Stream.of(letter.getOwner()),
                        Optional.ofNullable(letter.getAttachments()).orElse(List.of()).stream())
                .map(user -> this.trySendEmail(user, pdf, fileName))
                .flatMap(Optional::stream)
                .toList();

        if (!failedEmails.isEmpty()) {
            String message = "Error enviando emails a: " + String.join(", ", failedEmails) + "."
                    + " Si no recibe una copia firmada por email, contacte con el despacho. Disculpe las molestias.";
            throw new BadGatewayException(message);
        }
    }

    private void notifyAdministration(UUID id, byte[] pdf, String fileName) {
        try {
            CompanyProfileFullSnapshot profile = companyProfileService.readFull();
            if (profile == null || !StringUtils.hasText(profile.administrationEmail())) {
                throw new InfrastructureException("El destinatario de Administración no está disponible");
            }
            this.emailWriter.sendHtml(
                    this.signedEngagementLetterEmailTemplateService.buildStorageErrorEmail(profile.administrationEmail(), id),
                    pdf,
                    fileName
            );
        } catch (RuntimeException exception) {
            log.error("No se pudo avisar a Administración del fallo de archivo de la hoja {}", id, exception);
        }
    }

    private Optional<String> trySendEmail(UserSnapshot user, byte[] pdf, String fileName) {
        try {
            this.sendEmail(user, pdf, fileName);
            return Optional.empty();
        } catch (Exception e) {
            return Optional.of(user.getEmail());
        }
    }

    private void sendEmail(UserSnapshot user, byte[] pdf, String fileName) {
        this.emailWriter.sendHtml(
                this.signedEngagementLetterEmailTemplateService.buildHtmlEmail(user.getEmail(), user.getFirstName()),
                pdf,
                fileName
        );
    }

    public void close(UUID id) {
        EngagementLetter engagementLetter = this.engagementLetterGateway.read(id);
        if (engagementLetter.getLegalProcedures().stream()
                .anyMatch(procedure -> procedure.getBudget() == null)) {
            throw new ClientBusinessException("No se puede cerrar una hoja de encargo con procedimientos sin presupuesto concreto, el % debe resolverse primero");
        }
        engagementLetter.setClosingDate(LocalDate.now());
        this.engagementLetterGateway.update(id, engagementLetter);
    }
}
