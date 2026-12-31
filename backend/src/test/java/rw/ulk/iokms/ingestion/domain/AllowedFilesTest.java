package rw.ulk.iokms.ingestion.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AllowedFilesTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.oasis.opendocument.text",
        "text/plain",
        "text/markdown",
        "text/x-web-markdown",
        "text/html",
        "application/xhtml+xml",
        "text/csv",
        "text/plain; charset=UTF-8",
        " Application/PDF ",
      })
  void theAcceptedTypesPassWithOrWithoutParameters(String type) {
    assertThat(AllowedFiles.allows(type)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "application/x-msdownload",
        "application/zip",
        "application/x-sh",
        "application/vnd.ms-excel.sheet.macroEnabled.12",
        "image/png",
        "application/octet-stream",
        "",
        "pdf",
      })
  void everythingElseIsRefused(String type) {
    assertThat(AllowedFiles.allows(type)).isFalse();
  }

  @Test
  void noTypeIsRefusedAndTheLimitIs50Megabytes() {
    assertThat(AllowedFiles.allows(null)).isFalse();
    assertThat(AllowedFiles.MAX_BYTES).isEqualTo(52_428_800L);
  }
}
