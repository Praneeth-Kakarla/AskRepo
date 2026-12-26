package AskRepo.backend.services.ai;

import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

import AskRepo.backend.entity.ChatMessage;
import AskRepo.backend.entity.MessageRole;

/**
 * Builds the prompts sent to OpenAI.
 *
 * <p>We send three parts:
 * <ul>
 *   <li><b>System</b> — rules for how the assistant should behave</li>
 *   <li><b>History</b> — earlier messages, so follow-up questions make sense</li>
 *   <li><b>User</b> — retrieved code context + the actual question</li>
 * </ul>
 */
@Component
public class ChatPromptBuilder {

    public String systemPrompt(String repositoryFullName) {
        return """
                You are AskRepo, an expert assistant for the %s codebase.
                Answer using ONLY the provided code context and this conversation.
                Use earlier messages to understand what follow-up questions refer to.
                If the context is insufficient, say you are unsure.
                Cite file paths and line ranges when relevant.
                Be concise and technical.
                """.formatted(repositoryFullName);
    }

    /** Converts saved messages, oldest first, to model messages. */
    public List<Message> history(List<ChatMessage> messages) {
        return messages.stream()
                .filter(message -> !message.getContent().isBlank())
                .<Message>map(message -> message.getRole() == MessageRole.USER
                        ? new UserMessage(message.getContent())
                        : new AssistantMessage(message.getContent()))
                .toList();
    }

    /**
     * Text used to search for code. Includes the previous question because a follow-up such as
     * "explain that further" matches nothing useful on its own.
     */
    public String retrievalQuery(List<ChatMessage> messages, String question) {
        return messages.reversed().stream()
                .filter(message -> message.getRole() == MessageRole.USER)
                .findFirst()
                .map(previous -> previous.getContent() + "\n" + question)
                .orElse(question);
    }

    public String userPrompt(String codeContext, String question) {
        return """
                Code context:
                %s

                User question:
                %s
                """.formatted(codeContext, question);
    }
}
