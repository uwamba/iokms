package rw.ulk.iokms.knowledge.application;

/**
 * Which page of a list to return. Out-of-range values are brought into range instead of refused: a
 * negative page is the first page, and a size is kept between 1 and {@value #MAX_SIZE}.
 */
public record Paging(int page, int size) {

  public static final int MAX_SIZE = 100;

  public Paging {
    page = Math.max(0, page);
    size = Math.clamp(size, 1, MAX_SIZE);
  }

  /** How many items come before this page. */
  public long offset() {
    return (long) page * size;
  }
}
