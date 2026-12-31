package rw.ulk.iokms.ingestion.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChunkerTest {

  private static final ChunkSettings SMALL = new ChunkSettings(120, 30);
  private final Chunker chunker = new Chunker(SMALL);

  /** Sentences "w1 w2 ... wN." of words with a number, so every word is different. */
  private static String words(int from, int count) {
    return IntStream.range(from, from + count)
        .mapToObj(i -> "w" + i)
        .collect(Collectors.joining(" "));
  }

  @Test
  void aShortSectionIsOneChunkThatStartsWithItsHeading() {
    List<Chunk> chunks = chunker.split(List.of(new Section("Restore", "Use the nightly backup.")));

    assertThat(chunks).containsExactly(new Chunk(0, "Restore\n\nUse the nightly backup."));
  }

  @Test
  void textWithoutAHeadingHasNoPrefix() {
    assertThat(chunker.split(List.of(new Section("", "Plain text."))))
        .containsExactly(new Chunk(0, "Plain text."));
  }

  @Test
  void paragraphsArePackedTogetherWhileTheyFit() {
    List<Chunk> chunks =
        chunker.split(List.of(new Section("H", "First paragraph.\n\nSecond paragraph.")));

    assertThat(chunks).containsExactly(new Chunk(0, "H\n\nFirst paragraph.\n\nSecond paragraph."));
  }

  @Test
  void theNextChunkRepeatsTheEndOfThePreviousOneFromAWordStart() {
    String first = words(0, 15);
    String second = words(100, 15);

    List<Chunk> chunks = chunker.split(List.of(new Section("H", first + "\n\n" + second)));

    assertThat(chunks).hasSize(2);
    assertThat(chunks.get(0).text()).isEqualTo("H\n\n" + first);
    String repeated = chunks.get(1).text().substring(3, chunks.get(1).text().indexOf("\n\nw100"));
    assertThat(first).endsWith(repeated);
    assertThat(repeated.length()).isLessThanOrEqualTo(30).isGreaterThan(20);
    assertThat(repeated).startsWith("w");
    assertThat(chunks.get(1).text()).endsWith(second);
  }

  @Test
  void aParagraphLongerThanAChunkIsCutAtWordsWithOverlap() {
    String paragraph = words(0, 80);

    List<Chunk> chunks = chunker.split(List.of(new Section("", paragraph)));

    assertThat(chunks).hasSizeGreaterThan(3);
    for (int i = 1; i < chunks.size(); i++) {
      String previous = chunks.get(i - 1).text();
      String current = chunks.get(i).text();
      String firstWord = current.substring(0, current.indexOf(' '));
      assertThat(previous).contains(" " + firstWord + " ");
    }
    String joined = chunks.stream().map(Chunk::text).collect(Collectors.joining(" "));
    IntStream.range(0, 80).forEach(i -> assertThat(joined).contains("w" + i));
  }

  @Test
  void aWordLongerThanAChunkIsCutWhereItMust() {
    String unbroken = "x".repeat(300);

    List<Chunk> chunks = chunker.split(List.of(new Section("", unbroken)));

    assertThat(chunks).allSatisfy(chunk -> assertThat(chunk.text()).matches("x+"));
    assertThat(chunks.get(0).text()).hasSize(120);
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 1, 7, 40, 200})
  void noChunkIsLongerThanTheMaximum(int words) {
    String text = words(0, words) + "\n\n" + words(500, words / 2 + 1) + "\n\nshort";
    List<Section> sections =
        List.of(new Section("A heading", text), new Section("Another", words(900, words)));

    assertThat(chunker.split(sections))
        .allSatisfy(chunk -> assertThat(chunk.text().length()).isLessThanOrEqualTo(120));
  }

  @Test
  void positionsCountUpAcrossSections() {
    List<Chunk> chunks =
        chunker.split(List.of(new Section("One", words(0, 40)), new Section("Two", "Last words.")));

    assertThat(chunks)
        .extracting(Chunk::position)
        .containsExactly(IntStream.range(0, chunks.size()).boxed().toArray(Integer[]::new));
    assertThat(chunks.get(chunks.size() - 1).text()).isEqualTo("Two\n\nLast words.");
  }

  @Test
  void aVeryLongHeadingIsShortenedSoTheTextKeepsMostOfTheRoom() {
    String heading = words(0, 40);

    Chunk chunk = chunker.split(List.of(new Section(heading, "Body."))).get(0);

    assertThat(chunk.text()).endsWith("\n\nBody.");
    assertThat(chunk.text().indexOf("\n\n")).isLessThanOrEqualTo(30);
  }

  @Test
  void blankSectionsGiveNoChunks() {
    assertThat(chunker.split(List.of(new Section("Empty", "  \n\n  ")))).isEmpty();
    assertThat(chunker.split(List.of())).isEmpty();
  }

  @Test
  void withoutOverlapChunksDoNotRepeatText() {
    Chunker noOverlap = new Chunker(new ChunkSettings(120, 0));
    String first = words(0, 15);
    String second = words(100, 15);

    List<Chunk> chunks = noOverlap.split(List.of(new Section("", first + "\n\n" + second)));

    assertThat(chunks).extracting(Chunk::text).containsExactly(first, second);
  }

  @Test
  void settingsAreRequired() {
    assertThatThrownBy(() -> new Chunker(null)).isInstanceOf(NullPointerException.class);
  }
}
