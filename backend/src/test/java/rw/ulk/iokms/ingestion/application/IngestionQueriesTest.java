package rw.ulk.iokms.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.knowledge.application.ItemReader;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.shared.domain.NotFound;
import rw.ulk.iokms.shared.domain.UserId;

class IngestionQueriesTest {

  private static final SignedInUser BOB =
      new SignedInUser(new UserId("kc-bob"), "bob", "Bob", Set.of("reader"), Set.of());

  private final IngestionWorld world = new IngestionWorld();
  private final ItemReader reader = mock(ItemReader.class);
  private final IngestionQueries queries = new IngestionQueries(world.jobs, reader);
  private final ItemId item = new ItemId(UUID.randomUUID());
  private final UUID jobId = UUID.randomUUID();

  @Test
  void aJobIsShownToWhoeverMayReadItsItem() {
    world.jobs.create(jobId, item, UUID.randomUUID());

    assertThat(queries.job(BOB, jobId).id()).isEqualTo(jobId);
    assertThat(queries.forItem(BOB, item)).extracting(IngestionJobView::id).containsExactly(jobId);
  }

  @Test
  void aJobOfAHiddenItemDoesNotExistForTheUser() {
    world.jobs.create(jobId, item, UUID.randomUUID());
    when(reader.get(BOB, item)).thenThrow(new NotFound("Item " + item.value()));

    assertThatThrownBy(() -> queries.job(BOB, jobId))
        .isInstanceOf(NotFound.class)
        .hasMessage("Ingestion job " + jobId + " was not found");
    assertThatThrownBy(() -> queries.forItem(BOB, item)).isInstanceOf(NotFound.class);
  }

  @Test
  void anUnknownJobIsNotFound() {
    assertThatThrownBy(() -> queries.job(BOB, jobId))
        .isInstanceOf(NotFound.class)
        .hasMessage("Ingestion job " + jobId + " was not found");
  }
}
