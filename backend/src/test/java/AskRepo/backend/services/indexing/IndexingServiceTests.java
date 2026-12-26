package AskRepo.backend.services.indexing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.test.util.ReflectionTestUtils;

import AskRepo.backend.entity.IndexStatus;
import AskRepo.backend.entity.Repository;
import AskRepo.backend.repository.RepositoryRepository;
import AskRepo.backend.services.UserService;
import AskRepo.backend.services.github.GitHubRateLimiter;
import AskRepo.backend.services.github.GithubApiClient;

class IndexingServiceTests {
    private final UUID repoId = UUID.randomUUID();
    private final Repository repo = Repository.builder()
            .id(repoId).owner("o").name("r").fullName("o/r").defaultBranch("main").build();
    private final RepositoryRepository repositories = mock(RepositoryRepository.class);
    private final GithubApiClient github = mock(GithubApiClient.class);
    private final VectorStore vectorStore = mock(VectorStore.class);
    private final CodeFileFilter filter = new CodeFileFilter();
    private final IndexingService service = new IndexingService(
            repositories, mock(UserService.class), github, filter,
            new CodeChunker(800, filter), new GitHubRateLimiter(0), vectorStore);

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "maxFileBytes", 102_400L);
        when(repositories.findById(repoId)).thenReturn(Optional.of(repo));
        when(github.getRepoTree(any(), any(), any(), any())).thenReturn(Map.of("tree",
                Stream.of("a.txt", "bad.txt", "c.txt")
                        .map(path -> Map.<String, Object>of("type", "blob", "path", path, "size", 10))
                        .toList()));
        when(github.getFileContent(any(), any(), any(), any())).thenReturn("hello");
    }

    private void index() {
        service.indexAsync(repoId, UUID.randomUUID());
    }

    @Test
    void skipsOnlyTheChunkThatCannotBeStored() {
        doAnswer(invocation -> {
            List<Document> documents = invocation.getArgument(0);
            if (documents.stream().anyMatch(d -> "bad.txt".equals(d.getMetadata().get("filePath")))) {
                throw new IllegalArgumentException("bad chunk");
            }
            return null;
        }).when(vectorStore).add(anyList());

        index();

        assertThat(repo.getIndexStatus()).isEqualTo(IndexStatus.READY);
        assertThat(repo.getChunkCount()).isEqualTo(2);
    }

    @Test
    void skipsFilesContainingNulCharacters() {
        when(github.getFileContent(any(), any(), any(), eq("bad.txt"))).thenReturn("h\0i");

        index();

        assertThat(repo.getIndexStatus()).isEqualTo(IndexStatus.READY);
        assertThat(repo.getChunkCount()).isEqualTo(2);
    }

    @Test
    void failsWhenNothingCanBeStored() {
        doThrow(new IllegalStateException("store is down")).when(vectorStore).add(anyList());

        index();

        assertThat(repo.getIndexStatus()).isEqualTo(IndexStatus.FAILED);
        assertThat(repo.getErrorMessage()).isEqualTo("store is down");
    }

    @Test
    void failsWhenNoFileCanBeDownloaded() {
        when(github.getFileContent(any(), any(), any(), any()))
                .thenThrow(new IllegalStateException("rate limited"));

        index();

        assertThat(repo.getIndexStatus()).isEqualTo(IndexStatus.FAILED);
    }
}
