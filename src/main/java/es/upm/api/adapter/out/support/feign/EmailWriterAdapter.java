package es.upm.api.adapter.out.support.feign;

import es.upm.api.domain.ports.out.support.EmailWriter;
import es.upm.miw.mail.Email;
import feign.form.FormData;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class EmailWriterAdapter implements EmailWriter {
    private final GoaSupportClient goaSupportClient;

    @Override
    public void sendHtml(Email email) {
        this.goaSupportClient.sendHtml(email);
    }

    @Override
    public void sendHtml(Email email, byte[] attachment, String fileName) {
        FormData formData = new FormData("application/pdf", fileName, attachment);
        goaSupportClient.sendHtml(email, formData);
    }
}
