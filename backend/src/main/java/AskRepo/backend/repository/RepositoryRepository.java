package AskRepo.backend.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import AskRepo.backend.entity.IndexStatus;
import AskRepo.backend.entity.Repository;

public interface RepositoryRepository extends JpaRepository<Repository, UUID> {
    List<Repository> findByUserIdOrderByFullNameAsc(UUID userId);

    Optional<Repository> findByIdAndUserId(UUID id, UUID userId);

    Optional<Repository> findByUserIdAndGithubRepoId(UUID userId, Long githubRepoId);

    @Transactional
    @Modifying
    @Query("""
            update Repository r
            set r.indexStatus = :to, r.errorMessage = :message, r.updatedAt = :now
            where r.indexStatus = :from
            """)
    int replaceStatus(
            @Param("from") IndexStatus from,
            @Param("to") IndexStatus to,
            @Param("message") String message,
            @Param("now") Instant now);
}
