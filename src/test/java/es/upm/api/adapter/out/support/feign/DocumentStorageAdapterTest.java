package es.upm.api.adapter.out.support.feign;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DocumentStorageAdapterTest {
    private final GoaSupportClient support = mock(GoaSupportClient.class);
    private final DocumentStorageAdapter storage = new DocumentStorageAdapter(support);

    @Test
    void readPreservesFilenameTypeAndBytes() {
        String reference = "clients/cliente/engagement-letters/hoja.png";
        byte[] bytes = {1, 2, 3};
        when(support.read(reference)).thenReturn(ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(bytes));

        var content = storage.read(reference);
        assertThat(content.filename()).isEqualTo("hoja.png");
        assertThat(content.contentType()).isEqualTo("image/png");
        assertThat(content.bytes()).isEqualTo(bytes);
    }

    @Test
    void readUsesBinaryTypeWhenMissing() {
        when(support.read("hoja.bin")).thenReturn(ResponseEntity.ok(new byte[]{1}));
        assertThat(storage.read("hoja.bin").contentType()).isEqualTo("application/octet-stream");
    }
}
