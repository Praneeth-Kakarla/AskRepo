package AskRepo.backend.services.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;

import AskRepo.backend.entity.ChatMessage;
import AskRepo.backend.entity.MessageRole;

class ChatPromptBuilderTests {
    private final ChatPromptBuilder builder = new ChatPromptBuilder();

    private final List<ChatMessage> saved = List.of(
            message(MessageRole.USER, "How does login work?"),
            message(MessageRole.ASSISTANT, "It uses OAuth."));

    @Test
    void historyKeepsOrderAndRoles() {
        List<Message> history = builder.history(saved);

        assertThat(history).extracting(Message::getMessageType)
                .containsExactly(MessageType.USER, MessageType.ASSISTANT);
        assertThat(history).extracting(Message::getText)
                .containsExactly("How does login work?", "It uses OAuth.");
    }

    @Test
    void retrievalQueryIncludesPreviousQuestion() {
        assertThat(builder.retrievalQuery(saved, "Explain that further"))
                .isEqualTo("How does login work?\nExplain that further");
        assertThat(builder.retrievalQuery(List.of(), "First question")).isEqualTo("First question");
    }

    private static ChatMessage message(MessageRole role, String content) {
        return ChatMessage.builder().role(role).content(content).build();
    }
}
