package rw.ulk.iokms.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DomainExceptionTest {

  private static final class RuleBroken extends DomainException {
    private static final long serialVersionUID = 1L;

    RuleBroken(ErrorKind kind, String code, String message) {
      super(kind, code, message);
    }
  }

  @Test
  void keepsTheKindCodeAndMessage() {
    DomainException exception =
        new RuleBroken(ErrorKind.CONFLICT, "ILLEGAL_TRANSITION", "Draft cannot be approved");

    assertThat(exception).hasMessage("Draft cannot be approved");
    assertThat(exception.kind()).isEqualTo(ErrorKind.CONFLICT);
    assertThat(exception.code()).isEqualTo("ILLEGAL_TRANSITION");
  }

  @Test
  void hasNoFieldDetailsUnlessASubclassAddsThem() {
    assertThat(new RuleBroken(ErrorKind.INVALID, "X", "x").details()).isEmpty();
  }

  @Test
  void isUncheckedSoDomainMethodsNeedNoThrowsClause() {
    assertThat(new RuleBroken(ErrorKind.INVALID, "X", "x")).isInstanceOf(RuntimeException.class);
  }

  @Test
  void notFoundNamesWhatWasLookedFor() {
    NotFound notFound = new NotFound("Item 42");

    assertThat(notFound).hasMessage("Item 42 was not found");
    assertThat(notFound.kind()).isEqualTo(ErrorKind.NOT_FOUND);
    assertThat(notFound.code()).isEqualTo("NOT_FOUND");
  }

  @Test
  void forbiddenKeepsItsReason() {
    Forbidden forbidden = new Forbidden("Only reviewers may approve");

    assertThat(forbidden).hasMessage("Only reviewers may approve");
    assertThat(forbidden.kind()).isEqualTo(ErrorKind.FORBIDDEN);
    assertThat(forbidden.code()).isEqualTo("FORBIDDEN");
  }
}
