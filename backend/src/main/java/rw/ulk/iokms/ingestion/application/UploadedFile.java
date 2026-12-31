package rw.ulk.iokms.ingestion.application;

import java.io.IOException;
import java.io.InputStream;

/** A file as it arrives from a user, before anything is stored. */
public interface UploadedFile {

  /** The name the user gave it, not yet made safe. */
  String name();

  long size();

  /** Opens it from the start; may be called more than once. */
  InputStream open() throws IOException;
}
