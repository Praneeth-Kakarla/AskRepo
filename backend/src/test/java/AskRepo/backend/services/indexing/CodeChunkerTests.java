package AskRepo.backend.services.indexing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

class CodeChunkerTests {
    private final CodeChunker chunker = new CodeChunker(200, new CodeFileFilter());

    @Test
    void everyChunkMatchesItsCitedLines() {
        List<String> lines = IntStream.rangeClosed(1, 100)
                .mapToObj(i -> i % 7 == 0 ? "" : "int value" + i + " = " + i + ";")
                .toList();

        List<Document> chunks = chunker.chunkFile("repo", "src/A.java", String.join("\r\n", lines));

        assertThat(chunks).hasSizeGreaterThan(1);
        for (Document chunk : chunks) {
            String expected = String.join("\n", lines.subList(line(chunk, "startLine") - 1, line(chunk, "endLine")));
            assertThat(body(chunk)).isEqualTo(expected);
        }
        String all = chunks.stream().map(CodeChunkerTests::body).collect(Collectors.joining("\n"));
        assertThat(all.lines().filter(l -> !l.isBlank()).toList())
                .isEqualTo(lines.stream().filter(l -> !l.isBlank()).toList());
    }

    @Test
    void excludesSurroundingBlankLines() {
        List<Document> chunks = chunker.chunkFile("repo", "a.py", "\n\nx = 1\n\n");

        assertThat(chunks).hasSize(1);
        assertThat(line(chunks.getFirst(), "startLine")).isEqualTo(3);
        assertThat(line(chunks.getFirst(), "endLine")).isEqualTo(3);
    }

    @Test
    void splitsVeryLongLineWithoutLosingText() {
        String longLine = "x".repeat(450);
        List<Document> chunks = chunker.chunkFile("repo", "a.js", "a\n" + longLine + "\nb");

        assertThat(chunks.stream().map(CodeChunkerTests::body).collect(Collectors.joining("\n")).replace("\n", ""))
                .isEqualTo("a" + longLine + "b");
        assertThat(line(chunks.get(1), "startLine")).isEqualTo(2);
        assertThat(line(chunks.get(1), "endLine")).isEqualTo(2);
        assertThat(line(chunks.getLast(), "endLine")).isEqualTo(3);
    }

    @Test
    void ignoresBlankFiles() {
        assertThat(chunker.chunkFile("repo", "a.py", " \n\n")).isEmpty();
    }

    private static int line(Document chunk, String key) {
        return (int) chunk.getMetadata().get(key);
    }

    private static String body(Document chunk) {
        return chunk.getText().substring(chunk.getText().indexOf('\n') + 1);
    }
}
