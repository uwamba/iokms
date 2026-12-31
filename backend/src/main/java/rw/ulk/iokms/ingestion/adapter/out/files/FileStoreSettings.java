package rw.ulk.iokms.ingestion.adapter.out.files;

import java.nio.file.Path;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where the file server's shared folder is mounted (spec D1 §4), the same path on the API and the
 * worker.
 *
 * @param root the folder all files go under; set with {@code IOKMS_FILES_ROOT}
 */
@ConfigurationProperties("iokms.files")
public record FileStoreSettings(Path root) {

  public FileStoreSettings {
    Objects.requireNonNull(root, "iokms.files.root must be set");
  }
}
