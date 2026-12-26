package AskRepo.backend.services.ai;

import java.util.List;

import AskRepo.backend.dto.CitationDto;

public record RetrievedContext(
        List<CitationDto> citations,
        String contextText) {
}
