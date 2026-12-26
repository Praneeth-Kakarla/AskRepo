package AskRepo.backend.controllers;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import AskRepo.backend.exceptions.GlobalExceptionHandler;
import AskRepo.backend.security.CurrentUser;
import AskRepo.backend.services.ChatService;

class ChatControllerValidationTests {
    private final ChatService chatService = mock(ChatService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new ChatController(mock(CurrentUser.class), chatService))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void rejectsBlankMessage() throws Exception {
        mvc.perform(post("/api/chat/sessions/{id}/messages", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"  \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(chatService);
    }

    @Test
    void rejectsSessionWithoutRepository() throws Exception {
        mvc.perform(post("/api/chat/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(chatService);
    }
}
