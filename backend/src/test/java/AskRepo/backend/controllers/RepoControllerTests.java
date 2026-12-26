package AskRepo.backend.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import AskRepo.backend.entity.User;
import AskRepo.backend.exceptions.GlobalExceptionHandler;
import AskRepo.backend.security.AppUserPrincipal;
import AskRepo.backend.security.CurrentUser;
import AskRepo.backend.services.RepoService;
import AskRepo.backend.services.indexing.IndexingService;

class RepoControllerTests {

    @Test
    void marksRepositoryFailedWhenIndexingQueueIsFull() throws Exception {
        CurrentUser currentUser = mock(CurrentUser.class);
        IndexingService indexingService = mock(IndexingService.class);
        User user = User.builder().id(UUID.randomUUID()).build();
        when(currentUser.require()).thenReturn(new AppUserPrincipal(user, Map.of()));
        doThrow(new TaskRejectedException("full")).when(indexingService).indexAsync(any(), any());
        var mvc = MockMvcBuilders
                .standaloneSetup(new RepoController(currentUser, mock(RepoService.class), indexingService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        UUID repoId = UUID.randomUUID();

        mvc.perform(post("/api/repos/{id}/index", repoId)).andExpect(status().isBadRequest());

        verify(indexingService).markFailed(eq(repoId), anyString());
    }
}
