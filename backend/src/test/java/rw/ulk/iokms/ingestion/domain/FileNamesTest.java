package rw.ulk.iokms.ingestion.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FileNamesTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "runbook.pdf                 | runbook.pdf",
        "Run   book.pdf              | Run book.pdf",
        "C:\\docs\\runbook.pdf       | runbook.pdf",
        "/etc/../../passwd           | passwd",
        "../../etc/cron.d/job.txt    | job.txt",
        "..hidden.txt                | hidden.txt",
        "rapport été;rm -rf.pdf      | rapport _t__rm -rf.pdf",
        "<script>.html               | _script_.html",
        "...                         | file",
        "folder/                     | file",
      })
  void aNameKeepsOnlyItsLastPartInSafeCharacters(String given, String safe) {
    assertThat(FileNames.safe(given)).isEqualTo(safe);
  }

  @Test
  void noNameBecomesFile() {
    assertThat(FileNames.safe(null)).isEqualTo("file");
    assertThat(FileNames.safe("")).isEqualTo("file");
  }

  @Test
  void aLongNameKeepsItsEndSoTheExtensionStays() {
    String name = "a".repeat(200) + ".pdf";

    String safe = FileNames.safe(name);

    assertThat(safe).hasSize(FileNames.MAX_LENGTH).endsWith("aaa.pdf");
  }

  @Test
  void aNameOfExactlyTheLimitIsKept() {
    String name = "b".repeat(FileNames.MAX_LENGTH - 4) + ".pdf";

    assertThat(FileNames.safe(name)).isEqualTo(name);
  }
}
