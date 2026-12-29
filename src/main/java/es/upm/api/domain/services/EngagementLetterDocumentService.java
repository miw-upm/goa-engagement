package es.upm.api.domain.services;

import es.upm.api.domain.model.AcceptanceEngagement;
import es.upm.api.domain.model.EngagementLetter;
import es.upm.api.domain.ports.out.legal.EngagementLetterGateway;
import es.upm.api.domain.ports.out.support.DocumentStorage;
import es.upm.api.domain.ports.out.user.UserFinder;
import es.upm.miw.exception.BadRequestException;
import es.upm.miw.exception.ConflictException;
import es.upm.miw.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class EngagementLetterDocumentService {
    private final EngagementLetterGateway letters;
    private final DocumentStorage storage;
    private final UserFinder users;

    public DocumentStorage.Content readFile(UUID id) {
        String reference = letters.read(id).getFileReference();
        if (reference == null) {
            throw new NotFoundException("La hoja de encargo no tiene un original archivado.");
        }
        return storage.read(reference);
    }

    public void upload(UUID id, String filename, byte[] pdf) {
        if (filename == null || !filename.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw new BadRequestException("Seleccione un documento PDF.");
        }
        EngagementLetter letter = letters.read(id);
        letter.setOwner(users.readById(letter.getOwner().getId()));
        archive(letter, pdf);
    }

    void archive(EngagementLetter letter, byte[] pdf) {
        if (letter.getFileReference() != null) {
            throw new ConflictException("La hoja de encargo ya tiene un original archivado.");
        }
        if (Boolean.TRUE.equals(letter.getBudgetOnly()) || !letter.isSigned()) {
            throw new BadRequestException("Solo se pueden archivar hojas de encargo firmadas.");
        }
        letter.setFileReference(storage.upload(fileReference(letter), pdf));
        letters.update(letter.getId(), letter);
    }

    private String fileReference(EngagementLetter letter) {
        var owner = letter.getOwner();
        String folder = slug(Objects.toString(owner.getFamilyName(), "") + " " + owner.getFirstName());
        LocalDate date = Boolean.TRUE.equals(letter.getWetSignature()) ? letter.getLastUpdatedDate()
                : Optional.ofNullable(letter.getAcceptanceEngagements()).orElse(List.of()).stream()
                .map(AcceptanceEngagement::getSignatureAt)
                .filter(Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .map(LocalDateTime::toLocalDate)
                .orElse(letter.getLastUpdatedDate());
        String title = slug(letter.getLegalProcedures().getFirst().getTitle());
        return "clients/" + folder + "_" + owner.getId() + "/engagement-letters/" + date + "-" + title + ".pdf";
    }

    private static String slug(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "-").replaceAll("^-|-$", "");
    }
}
