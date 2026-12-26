package AskRepo.backend.services.indexing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import AskRepo.backend.services.ai.RagSettings;

/**
 * Splits a file into chunks of whole lines, recording the 1-based line range of each chunk
 * so that answers can cite exact locations.
 */
@Component
public class CodeChunker {
    private static final int MIN_CHUNK_CHARS = 200;

    private final int maxChunkChars;
    private final CodeFileFilter fileFilter;

    /** @param chunkSize maximum characters of code per chunk (roughly 4 characters per token) */
    public CodeChunker(
            @Value("${app.indexing.chunk-size:800}") int chunkSize,
            CodeFileFilter fileFilter) {
        this.maxChunkChars = Math.max(MIN_CHUNK_CHARS, chunkSize);
        this.fileFilter = fileFilter;
    }

    public List<Document> chunkFile(String repoId, String filePath, String content) {
        if (content == null || content.isBlank()) {
            return List.of();
        }

        String language = fileFilter.detectLanguage(filePath);
        String[] lines = content.split("\r?\n", -1);
        List<Document> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int startLine = 1;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int lineNumber = i + 1;

            if (!current.isEmpty() && current.length() + line.length() + 1 > maxChunkChars) {
                addChunk(chunks, repoId, filePath, language, current.toString(), startLine, lineNumber - 1);
                current.setLength(0);
            }
            if (current.isEmpty()) {
                startLine = lineNumber;
            }

            // A single line longer than a chunk (e.g. minified code) is split within the line.
            int offset = 0;
            while (line.length() - offset > maxChunkChars) {
                int end = offset + maxChunkChars;
                if (Character.isHighSurrogate(line.charAt(end - 1))) {
                    end--;
                }
                addChunk(chunks, repoId, filePath, language, line.substring(offset, end), lineNumber, lineNumber);
                offset = end;
            }
            current.append(line, offset, line.length()).append('\n');
        }
        addChunk(chunks, repoId, filePath, language, current.toString(), startLine, lines.length);

        return chunks;
    }

    private static void addChunk(
            List<Document> chunks,
            String repoId,
            String filePath,
            String language,
            String code,
            int startLine,
            int endLine) {
        if (code.isBlank()) {
            return;
        }

        // Exclude blank lines at either end from the cited range.
        String[] lines = code.split("\n", -1);
        int first = 0;
        while (lines[first].isBlank()) {
            first++;
        }
        int last = Math.min(lines.length - 1, endLine - startLine);
        while (lines[last].isBlank()) {
            last--;
        }
        int from = startLine + first;
        int to = startLine + last;
        String body = String.join("\n", List.of(lines).subList(first, last + 1));

        Map<String, Object> metadata = new HashMap<>();
        metadata.put(RagSettings.METADATA_REPO_ID, repoId);
        metadata.put("filePath", filePath);
        metadata.put("language", language);
        metadata.put("chunkIndex", chunks.size());
        metadata.put("startLine", from);
        metadata.put("endLine", to);

        String header = "// File: " + filePath + " (lines " + from + "-" + to + ")\n";
        chunks.add(new Document(header + body, metadata));
    }
}
