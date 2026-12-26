package AskRepo.backend.services.indexing;

import java.time.Instant;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

import AskRepo.backend.entity.IndexStatus;
import AskRepo.backend.repository.RepositoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Indexing runs in memory, so a job left INDEXING by a previous process can never finish.
 * Marks such jobs FAILED so they can be retried. Runs before the web server accepts requests,
 * so it cannot touch newly started jobs. Assumes a single backend instance.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class InterruptedIndexingRecovery implements SmartInitializingSingleton {
    static final String MESSAGE = "Indexing was interrupted by a server restart. Please try again.";

    private final RepositoryRepository repositoryRepository;

    @Override
    public void afterSingletonsInstantiated() {
        int recovered = repositoryRepository.replaceStatus(
                IndexStatus.INDEXING, IndexStatus.FAILED, MESSAGE, Instant.now());
        if (recovered > 0) {
            log.warn("Marked {} interrupted indexing job(s) as failed", recovered);
        }
    }
}
