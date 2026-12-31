package rw.ulk.iokms.assistant.domain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The answer check of spec D7 §1: a citation must point to a passage the model was given. Markers
 * like {@code [2]} or {@code [1, 3]} are read; a number with no passage is counted as removed, so
 * invented sources never reach the user.
 */
public final class CitationCheck {

  private static final Pattern MARKER = Pattern.compile("\\[(\\d{1,4}(?:\\s*,\\s*\\d{1,4})*)]");
  private static final Pattern NUMBER = Pattern.compile("\\d+");

  private CitationCheck() {}

  /**
   * @param passages how many passages the prompt had, numbered from 1
   */
  public static Result check(String answer, int passages) {
    Set<Integer> cited = new LinkedHashSet<>();
    int removed = 0;
    Matcher marker = MARKER.matcher(answer);
    while (marker.find()) {
      Matcher number = NUMBER.matcher(marker.group(1));
      while (number.find()) {
        int n = Integer.parseInt(number.group());
        if (n >= 1 && n <= passages) {
          cited.add(n);
        } else {
          removed++;
        }
      }
    }
    return new Result(new ArrayList<>(cited), removed);
  }

  /**
   * @param cited the passage numbers really cited, each once, in the order first cited
   * @param removed how many markers pointed to no passage
   */
  public record Result(List<Integer> cited, int removed) {

    public Result {
      cited = List.copyOf(cited);
    }
  }
}
