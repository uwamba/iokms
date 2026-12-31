package rw.ulk.iokms.knowledge.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.knowledge.application.PublishedContent;
import rw.ulk.iokms.knowledge.application.PublishedSource;
import rw.ulk.iokms.knowledge.domain.ItemId;

@IntegrationTest
@Transactional
@Import(PublishedItems.class)
class JdbcPublishedSourceIT {

  @Autowired private PublishedSource source;
  @Autowired private PublishedItems items;

  @BeforeEach
  void department() {
    items.freshDepartment();
  }

  @Test
  void aDraftHasNoPublishedContent() {
    ItemId draft = items.draft("Text");

    assertThat(source.published(draft)).isEmpty();
    assertThat(source.publishedItems()).doesNotContain(draft);
  }

  @Test
  void aPublishedItemGivesItsLiveVersionWithItsPolicy() {
    ItemId id = items.published("Restore from backup");

    PublishedContent content = source.published(id).orElseThrow();

    assertThat(content.item()).isEqualTo(id);
    assertThat(content.versionNumber()).isEqualTo(1);
    assertThat(content.title()).isEqualTo("Core database recovery");
    assertThat(content.content()).isEqualTo("Restore from backup");
    assertThat(content.fieldValues()).isEqualTo(Map.of());
    assertThat(content.policy().visibility()).isEqualTo(Visibility.DEPARTMENT);
    assertThat(content.policy().classification()).isEqualTo(Classification.INTERNAL);
    assertThat(source.publishedItems()).contains(id);
  }

  @Test
  void whileANewVersionIsADraftThePublishedOneStaysLive() {
    ItemId id = items.published("First text");

    items.changeClassification(id, Classification.CONFIDENTIAL);

    PublishedContent content = source.published(id).orElseThrow();
    assertThat(content.versionNumber()).isEqualTo(1);
    assertThat(content.content()).isEqualTo("First text");
  }

  @Test
  void aNewlyPublishedVersionReplacesTheOldOne() {
    ItemId id = items.published("First text");
    PublishedContent first = source.published(id).orElseThrow();

    items.republish(id, "Second text");

    PublishedContent second = source.published(id).orElseThrow();
    assertThat(second.versionNumber()).isEqualTo(2);
    assertThat(second.content()).isEqualTo("Second text");
    assertThat(second.versionId()).isNotEqualTo(first.versionId());
  }
}
