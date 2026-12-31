package es.upm.api.adapter.in.legal.resources;

import es.upm.api.adapter.in.resources.EngagementLetterResource;
import es.upm.api.adapter.out.user.feign.GoaUserClient;
import es.upm.api.domain.model.external.AccessLinkSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.support.DocumentStorage;
import org.springframework.mock.web.MockMultipartFile;
import org.junit.jupiter.api.Test;
import org.mockito.BDDMockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static es.upm.api.configurations.DatabaseSeederDev.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class EngagementLetterResourceIT {
    private static final String ORIGINAL = "/engagement-letters/{id}/content";
    private static final byte[] PDF = {1, 2, 3};

    @MockitoBean
    private DocumentStorage storage;

    @Autowired
    EngagementLetterResource providerResource;

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private GoaUserClient userFinderClient;

    @Test
    @WithMockUser(username = "admin", authorities = {"ROLE_admin"})
    void testRead() throws Exception {
        BDDMockito.given(this.userFinderClient.readUserById(any(UUID.class)))
                .willAnswer(invocation -> mockedUser(invocation.getArgument(0)));
        mockMvc.perform(get(EngagementLetterResource.ENGAGEMENT_LETTER + EngagementLetterResource.ID_ID, ID_0))
                .andExpect(status().isOk());

    }

    @Test
    @WithMockUser(authorities = "ROLE_operator")
    void testReadByIds() throws Exception {
        BDDMockito.given(this.userFinderClient.readByIds(List.of(C_0))).willReturn(List.of(mockedUser(C_0)));
        mockMvc.perform(post(EngagementLetterResource.ENGAGEMENT_LETTER + EngagementLetterResource.BATCH)
                        .contentType("application/json").content("[\"%s\",\"%s\"]".formatted(ID_0, ID_1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].procedureTitles[0]").isNotEmpty())
                .andExpect(jsonPath("$[0].owner.id").value(C_0.toString()))
                .andExpect(jsonPath("$[0].owner.firstName").value("c1"))
                .andExpect(jsonPath("$[0].owner.familyName").value("family-c1"))
                .andExpect(jsonPath("$[0].owner.length()").value(3))
                .andExpect(jsonPath("$[1].owner.id").value(C_0.toString()));
        BDDMockito.then(this.userFinderClient).should().readByIds(List.of(C_0));
    }

    @Test
    void testHasBeenReadBeforeSigningWithToken() throws Exception {
        BDDMockito.given(this.userFinderClient.readUserByUrlIdWithToken(any(String.class), any(String.class), any(String.class)))
                .willReturn(mockedUser(C_0));
        BDDMockito.given(this.userFinderClient.consumeAccessLinkToken(any(String.class), any(String.class), any(String.class)))
                .willReturn(AccessLinkSnapshot.builder().documentId(UUID.randomUUID()).build());
        BDDMockito.given(this.userFinderClient.readUserById(any(UUID.class)))
                .willAnswer(invocation -> mockedUser(invocation.getArgument(0)));

        mockMvc.perform(get(EngagementLetterResource.ENGAGEMENT_LETTER
                        + EngagementLetterResource.SIGN_ENGAGEMENT_LETTER
                        + "/url-id/token"
                        + EngagementLetterResource.READ_STATUS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(false));
    }

    @Test
    @WithMockUser(authorities = "ROLE_operator")
    void operatorArchivesAndReadsOnce() throws Exception {
        BDDMockito.given(userFinderClient.readUserById(C_0)).willReturn(mockedUser(C_0));
        String reference = "clients/cliente/engagement-letters/hoja.pdf";
        BDDMockito.given(storage.upload(any(), any())).willReturn(reference);
        BDDMockito.given(storage.read(reference)).willReturn(new DocumentStorage.Content("hoja.pdf", "application/pdf", PDF));
        var file = new MockMultipartFile("file", "original.PDF", "application/octet-stream", PDF);
        mockMvc.perform(multipart(ORIGINAL, ID_4).file(file)).andExpect(status().isOk());
        mockMvc.perform(get(ORIGINAL, ID_4)).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("inline")))
                .andExpect(header().string("Content-Disposition", containsString("hoja.pdf")))
                .andExpect(content().contentType("application/pdf")).andExpect(content().bytes(PDF));
        mockMvc.perform(multipart(ORIGINAL, ID_4).file(file)).andExpect(status().isConflict());
        BDDMockito.then(storage).should().upload(any(), any());
    }

    @Test
    @WithMockUser(authorities = "ROLE_lawyer")
    void lawyerKeepsListBudgetsButNotDetailBudgets() throws Exception {
        BDDMockito.given(userFinderClient.readUserById(C_0)).willReturn(mockedUser(C_0));
        mockMvc.perform(get(EngagementLetterResource.ENGAGEMENT_LETTER).param("id", ID_4.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].legalProcedures[0].budget").value(3000))
                .andExpect(jsonPath("$[0].fileReference").doesNotExist());
        mockMvc.perform(get(EngagementLetterResource.ENGAGEMENT_LETTER + "/{id}", ID_4))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.legalProcedures[0].budget").doesNotExist())
                .andExpect(jsonPath("$.fileReference").doesNotExist());
    }

    @Test
    @WithMockUser(authorities = "ROLE_lawyer")
    void lawyerCannotAccessOriginals() throws Exception {
        mockMvc.perform(get(ORIGINAL, ID_4)).andExpect(status().isUnauthorized());
        mockMvc.perform(multipart(ORIGINAL, ID_4).file("file", PDF)).andExpect(status().isUnauthorized());
        verifyNoInteractions(storage);
    }

    @Test
    @WithMockUser(authorities = "ROLE_manager")
    void rejectUnsignedLetterAndNonPdfExtension() throws Exception {
        BDDMockito.given(userFinderClient.readUserById(C_0)).willReturn(mockedUser(C_0));
        mockMvc.perform(multipart(ORIGINAL, ID_3).file(new MockMultipartFile("file", "original.pdf",
                "application/pdf", PDF))).andExpect(status().isBadRequest());
        mockMvc.perform(multipart(ORIGINAL, ID_4).file(new MockMultipartFile("file", "otro.pdf.txt",
                "application/pdf", PDF))).andExpect(status().isBadRequest());
        verifyNoInteractions(storage);
    }

    private UserSnapshot mockedUser(UUID id) {
        if (C_0.equals(id)) {
            return UserSnapshot.builder().id(C_0).mobile("666666000").firstName("c1").familyName("family-c1")
                    .identity("66666603E").email("c1@gmail.com").build();
        }
        if (C_1.equals(id)) {
            return UserSnapshot.builder().id(C_1).mobile("666666001").firstName("c2").familyName("family-c2")
                    .identity("66666604T").email("c2@gmail.com").build();
        }
        if (C_2.equals(id)) {
            return UserSnapshot.builder().id(C_2).mobile("666666002").firstName("c3").familyName("family-c3")
                    .identity("66666605R").email("c3@gmail.com").build();
        }
        return UserSnapshot.builder().id(C_0).mobile("666666000").firstName("c1").familyName("family-c1")
                .identity("66666603E").email("c1@gmail.com").build();
    }
}
