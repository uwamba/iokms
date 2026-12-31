package rw.ulk.iokms.ingestion.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TextSectionsTest {

  @Test
  void theTitleHeadsTheFieldsAndTheTextBeforeTheFirstHeading() {
    assertThat(
            TextSections.parse(
                "Core database recovery",
                Map.of("system", "Core DB", "recovery_time_hours", "4"),
                "Read this first.\n\n## Steps\nStop the app.\n\n# Checks ##\nPing it."))
        .containsExactly(
            new Section(
                "Core database recovery",
                "Recovery time hours: 4\nSystem: Core DB\n\nRead this first."),
            new Section("Core database recovery › Steps", "Stop the app."),
            new Section("Core database recovery › Checks", "Ping it."));
  }

  @Test
  void emptyFieldValuesAreLeftOut() {
    Map<String, String> fields = new HashMap<>();
    fields.put("tier", "");
    fields.put("owner", null);
    fields.put("system", "Mail");

    assertThat(TextSections.parse("T", fields, "").get(0).text()).isEqualTo("System: Mail");
  }

  @Test
  void anItemWithOnlyATitleIsStillFoundByIt() {
    assertThat(TextSections.parse("Only a title", Map.of(), "  "))
        .containsExactly(new Section("", "Only a title"));
  }

  @Test
  void sectionsWithoutTextAreLeftOut() {
    assertThat(TextSections.parse("T", Map.of(), "# Empty\n# Full\nText"))
        .containsExactly(new Section("T › Full", "Text"));
  }

  @Test
  void lineEndingsAreNormalizedAndControlCharactersRemoved() {
    assertThat(TextSections.parse("Ti\u0000tle", Map.of(), "a\r\nb\rc\u0007\td"))
        .containsExactly(new Section("Title", "a\nb\nc\td"));
  }

  @Test
  void anItemWhoseTextStartsWithAHeadingKeepsItsTitleInEveryChunk() {
    assertThat(TextSections.parse("Runbook", Map.of(), "## Steps\nStop."))
        .containsExactly(new Section("Runbook › Steps", "Stop."));
  }

  @Test
  void aHashWithoutASpaceIsNotAHeading() {
    assertThat(TextSections.parse("T", Map.of(), "#hashtag\n####### seven"))
        .containsExactly(new Section("T", "#hashtag\n####### seven"));
  }

  @Test
  void aFieldKeyOfOnlyUnderscoresKeepsItsKey() {
    assertThat(TextSections.parse("T", Map.of("_", "v"), "").get(0).text()).isEqualTo("_: v");
  }

  @Test
  void fileSectionsAreHeadedByTheItemTheFileAndTheirOwnHeading() {
    List<Section> sections =
        TextSections.fromFile(
            "Core DB",
            "runbook.pdf",
            List.of(
                new Section("", "Intro."),
                new Section("Restore\u0007", "Copy it."),
                new Section("Empty", "  ")));

    assertThat(sections)
        .containsExactly(
            new Section("Core DB › runbook.pdf", "Intro."),
            new Section("Core DB › runbook.pdf › Restore", "Copy it."));
  }
}
