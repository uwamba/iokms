package rw.ulk.iokms.ingestion.domain;

import java.util.Locale;
import java.util.Set;

/**
 * Which files may become knowledge (spec D8 §1: type and size limits at upload). The type is the
 * one detected from the file's content, not the one its name claims.
 */
public final class AllowedFiles {

  /** 50 MB. */
  public static final long MAX_BYTES = 50L * 1024 * 1024;

  /** Words for the user, naming what is accepted. */
  public static final String ACCEPTED = "PDF, DOCX, ODT, TXT, MD, HTML or CSV";

  private static final Set<String> MEDIA_TYPES =
      Set.of(
          "application/pdf",
          "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
          "application/vnd.oasis.opendocument.text",
          "text/plain",
          "text/markdown",
          "text/x-web-markdown",
          "text/html",
          "application/xhtml+xml",
          "text/csv");

  private AllowedFiles() {}

  /** Whether a detected media type, with or without parameters such as charset, is accepted. */
  public static boolean allows(String mediaType) {
    if (mediaType == null) {
      return false;
    }
    int parameters = mediaType.indexOf(';');
    String base = parameters < 0 ? mediaType : mediaType.substring(0, parameters);
    return MEDIA_TYPES.contains(base.strip().toLowerCase(Locale.ROOT));
  }
}
