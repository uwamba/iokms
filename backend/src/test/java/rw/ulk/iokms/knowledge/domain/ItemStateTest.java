package rw.ulk.iokms.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static rw.ulk.iokms.knowledge.domain.ItemStatus.ARCHIVED;
import static rw.ulk.iokms.knowledge.domain.ItemStatus.DRAFT;
import static rw.ulk.iokms.knowledge.domain.ItemStatus.DUE_FOR_REVIEW;
import static rw.ulk.iokms.knowledge.domain.ItemStatus.IN_REVIEW;
import static rw.ulk.iokms.knowledge.domain.ItemStatus.PUBLISHED;
import static rw.ulk.iokms.knowledge.domain.LifecycleAction.APPROVE;
import static rw.ulk.iokms.knowledge.domain.LifecycleAction.CONFIRM_VALID;
import static rw.ulk.iokms.knowledge.domain.LifecycleAction.EDIT;
import static rw.ulk.iokms.knowledge.domain.LifecycleAction.MARK_DUE;
import static rw.ulk.iokms.knowledge.domain.LifecycleAction.RETIRE;
import static rw.ulk.iokms.knowledge.domain.LifecycleAction.SEND_BACK;
import static rw.ulk.iokms.knowledge.domain.LifecycleAction.SUBMIT;
import static rw.ulk.iokms.knowledge.domain.LifecycleAction.UPDATE_DRAFT;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

/** Checks every cell of the transition table in spec D3 §4: 5 states x 8 actions. */
class ItemStateTest {

  /** The allowed moves: the spec's table plus updating a draft. Every other pair is refused. */
  private static final Map<ItemStatus, Map<LifecycleAction, ItemStatus>> ALLOWED =
      Map.of(
          DRAFT, Map.of(UPDATE_DRAFT, DRAFT, SUBMIT, IN_REVIEW),
          IN_REVIEW, Map.of(APPROVE, PUBLISHED, SEND_BACK, DRAFT),
          PUBLISHED, Map.of(EDIT, DRAFT, MARK_DUE, DUE_FOR_REVIEW, RETIRE, ARCHIVED),
          DUE_FOR_REVIEW, Map.of(CONFIRM_VALID, PUBLISHED, RETIRE, ARCHIVED),
          ARCHIVED, Map.of());

  static Stream<Arguments> allowedMoves() {
    return allPairs().filter(pair -> isAllowed(pair.from, pair.action)).map(Pair::toArguments);
  }

  static Stream<Arguments> refusedMoves() {
    return allPairs().filter(pair -> !isAllowed(pair.from, pair.action)).map(Pair::toArguments);
  }

  @ParameterizedTest(name = "{0} --{1}--> allowed")
  @MethodSource("allowedMoves")
  void allowedMoveReturnsTheNextState(ItemStatus from, LifecycleAction action) {
    ItemState next = apply(ItemState.of(from), action);

    assertThat(next.status()).isEqualTo(ALLOWED.get(from).get(action));
  }

  @ParameterizedTest(name = "{0} --{1}--> refused")
  @MethodSource("refusedMoves")
  void refusedMoveThrowsIllegalTransition(ItemStatus from, LifecycleAction action) {
    ItemState state = ItemState.of(from);

    assertThatThrownBy(() -> apply(state, action))
        .isInstanceOf(IllegalTransition.class)
        .hasMessage("Action " + action + " is not allowed in state " + from)
        .satisfies(e -> {
          IllegalTransition refusal = (IllegalTransition) e;
          assertThat(refusal.from()).isEqualTo(from);
          assertThat(refusal.action()).isEqualTo(action);
        });
  }

  @ParameterizedTest
  @EnumSource(ItemStatus.class)
  void ofRebuildsTheStateWithTheSameStatus(ItemStatus status) {
    assertThat(ItemState.of(status).status()).isEqualTo(status);
  }

  private static boolean isAllowed(ItemStatus from, LifecycleAction action) {
    return ALLOWED.get(from).containsKey(action);
  }

  private static Stream<Pair> allPairs() {
    return Arrays.stream(ItemStatus.values())
        .flatMap(from -> Arrays.stream(LifecycleAction.values()).map(a -> new Pair(from, a)));
  }

  private static ItemState apply(ItemState state, LifecycleAction action) {
    return switch (action) {
      case UPDATE_DRAFT -> state.updateDraft();
      case SUBMIT -> state.submit();
      case APPROVE -> state.approve();
      case SEND_BACK -> state.sendBack();
      case EDIT -> state.edit();
      case MARK_DUE -> state.markDue();
      case CONFIRM_VALID -> state.confirmValid();
      case RETIRE -> state.retire();
    };
  }

  private record Pair(ItemStatus from, LifecycleAction action) {
    Arguments toArguments() {
      return Arguments.of(from, action);
    }
  }
}
