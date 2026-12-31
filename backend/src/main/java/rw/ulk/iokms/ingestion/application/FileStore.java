package rw.ulk.iokms.ingestion.application;

import java.io.IOException;
import java.io.InputStream;

/**
 * Where original files are kept (spec D1 §4: the independent file server). Only the worker reads
 * them back.
 */
public interface FileStore {

  /**
   * Stores the stream under this key, all or nothing.
   *
   * @return the number of bytes stored
   */
  long put(String key, InputStream content) throws IOException;

  InputStream open(String key) throws IOException;
}
