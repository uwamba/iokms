package rw.ulk.iokms.taxonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LinkRuleTest {

  private final LinkRule rule = new LinkRule();
  private final FieldDefinition field =
      FieldDefinition.of("runbook", "Runbook", FieldType.LINK, false);

  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://wiki.example.rw/runbooks/db",
        "http://intranet/page",
        "HTTPS://WIKI.EXAMPLE.RW",
        " https://wiki.example.rw "
      })
  void acceptsHttpAndHttpsLinks(String value) {
    assertThat(rule.violation(field, value)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "ftp://files.example.rw/a",
        "javascript:alert(1)",
        "wiki.example.rw/page",
        "https:///no-host",
        "file:///etc/passwd",
        "https://bad host"
      })
  void rejectsOtherLinks(String value) {
    assertThat(rule.violation(field, value)).contains("must be an http or https link");
  }
}
