package rw.ulk.iokms.knowledge.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

/** The small value types of the knowledge application layer. */
class KnowledgeValuesTest {

  @ParameterizedTest(name = "page {0}, size {1} -> page {2}, size {3}, offset {4}")
  @CsvSource({
    "0,   20,  0, 20,  0",
    "3,   20,  3, 20,  60",
    "-1,  20,  0, 20,  0",
    "1,   0,   1, 1,   1",
    "1,   500, 1, 100, 100",
    "2,   100, 2, 100, 200"
  })
  void pagingIsBroughtIntoRange(
      int page, int size, int expectedPage, int expectedSize, long offset) {
    Paging paging = new Paging(page, size);

    assertThat(paging.page()).isEqualTo(expectedPage);
    assertThat(paging.size()).isEqualTo(expectedSize);
    assertThat(paging.offset()).isEqualTo(offset);
  }

  @Test
  void aLargePageDoesNotOverflowTheOffset() {
    assertThat(new Paging(Integer.MAX_VALUE, 100).offset()).isEqualTo(214_748_364_700L);
  }

  @Test
  void anInputWithoutContentOrFieldsIsEmptyNotNull() {
    ItemInput input = new ItemInput("T", null, null, null);

    assertThat(input.content()).isEmpty();
    assertThat(input.fieldValues()).isEmpty();
  }

  @Test
  void anInputCopiesItsFieldValues() {
    Map<String, String> values = new HashMap<>(Map.of("a", "1"));
    ItemInput input = new ItemInput("T", "", values, null);
    values.put("b", "2");

    assertThat(input.fieldValues()).containsOnlyKeys("a");
  }

  @Test
  void aPolicyInputBecomesAPolicyOfTheGivenDepartment() {
    DepartmentId it = DepartmentId.newId();

    assertThat(
            new ItemInput.PolicyInput(Visibility.DEPARTMENT, Classification.RESTRICTED, null)
                .toPolicy(it))
        .isEqualTo(AccessPolicy.of(Visibility.DEPARTMENT, Classification.RESTRICTED, it));
  }

  @Test
  void aPageCopiesItsItems() {
    List<ItemSummary> rows = new ArrayList<>();
    ItemPage page = new ItemPage(rows, 5);
    rows.add(new ItemSummary("1", "t", "2", "n", ItemStatus.DRAFT, "o", "O", null));

    assertThat(page.items()).isEmpty();
    assertThat(page.total()).isEqualTo(5);
  }

  @Test
  void aDetailNeedsItsParts() {
    ItemSummary summary = new ItemSummary("1", "t", "2", "n", ItemStatus.DRAFT, "o", "O", null);
    AccessPolicy policy =
        AccessPolicy.of(Visibility.ORGANIZATION, Classification.INTERNAL, DepartmentId.newId());

    assertThatThrownBy(() -> new ItemDetail(null, 1, policy, Optional.empty(), Optional.empty()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new ItemDetail(summary, 1, null, Optional.empty(), Optional.empty()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new ItemDetail(summary, 1, policy, null, Optional.empty()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new ItemDetail(summary, 1, policy, Optional.empty(), null))
        .isInstanceOf(NullPointerException.class);
  }
}
