package rw.ulk.iokms.ingestion.adapter.out.files;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.ingestion.application.FileStore;

/**
 * Keeps files in a folder on the independent file server, mounted over NFS or SMB (spec D1 §4). A
 * file is written next to its final place and then moved there in one step, so a reader never sees
 * half a file. Keys cannot leave the folder.
 */
@Component
class FileSystemFileStore implements FileStore {

  private final Path root;

  FileSystemFileStore(FileStoreSettings settings) {
    this.root = settings.root().toAbsolutePath().normalize();
  }

  @Override
  public long put(String key, InputStream content) throws IOException {
    Path target = resolve(key);
    Path folder = target.getParent();
    if (folder == null) {
      throw new IllegalArgumentException("key without a folder: " + key);
    }
    Files.createDirectories(folder);
    Path partial = Files.createTempFile(folder, ".upload-", ".part");
    try {
      long size = Files.copy(content, partial, StandardCopyOption.REPLACE_EXISTING);
      Files.move(partial, target, StandardCopyOption.ATOMIC_MOVE);
      return size;
    } finally {
      Files.deleteIfExists(partial);
    }
  }

  @Override
  public InputStream open(String key) throws IOException {
    return Files.newInputStream(resolve(key));
  }

  private Path resolve(String key) {
    Path path = root.resolve(key).normalize();
    if (!path.startsWith(root) || path.equals(root)) {
      throw new IllegalArgumentException("key outside the file folder: " + key);
    }
    return path;
  }
}
