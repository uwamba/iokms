package rw.ulk.iokms.ingestion.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** The small value types of the ingestion domain. */
class ValuesTest {

  @Test
  void aSectionIsTrimmed() {
    assertThat(new Section("  H ", " t \n")).isEqualTo(new Section("H", "t"));
    assertThatThrownBy(() -> new Section(null, "t")).hasMessage("heading");
    assertThatThrownBy(() -> new Section("h", null)).hasMessage("text");
  }

  @Test
  void aChunkHasAPlaceAndText() {
    assertThat(new Chunk(0, "t").position()).isZero();
    assertThatThrownBy(() -> new Chunk(-1, "t"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("position must not be negative: -1");
    assertThatThrownBy(() -> new Chunk(0, " "))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("a chunk needs text");
    assertThatThrownBy(() -> new Chunk(0, null)).hasMessage("text");
  }

  @Test
  void aVectorIsCopiedInAndOut() {
    float[] values = {0.5f, -1.25f};
    Vector vector = new Vector(values);

    values[0] = 9f;
    vector.values()[1] = 9f;

    assertThat(vector.values()).containsExactly(0.5f, -1.25f);
    assertThat(vector.dimensions()).isEqualTo(2);
    assertThat(vector.literal()).isEqualTo("[0.5,-1.25]");
    assertThat(new Vector(new float[] {3f}).literal()).isEqualTo("[3.0]");
    assertThat(vector).hasToString("Vector[2 dimensions]");
  }

  @Test
  void vectorsWithTheSameNumbersAreEqual() {
    Vector vector = new Vector(new float[] {1f, 2f});

    assertThat(vector)
        .isEqualTo(new Vector(new float[] {1f, 2f}))
        .hasSameHashCodeAs(new Vector(new float[] {1f, 2f}))
        .isNotEqualTo(new Vector(new float[] {1f, 3f}))
        .isNotEqualTo("[1.0,2.0]");
  }

  @Test
  void aVectorHasNumbers() {
    assertThatThrownBy(() -> new Vector(new float[0]))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("a vector needs at least one value");
    assertThatThrownBy(() -> new Vector(null)).hasMessage("values");
  }

  @Test
  void theStepsRunInTheSpecsOrder() {
    assertThat(StepName.values())
        .containsExactly(
            StepName.FETCH,
            StepName.PARSE,
            StepName.SCREEN,
            StepName.CHUNK,
            StepName.EMBED,
            StepName.INDEX);
  }
}
