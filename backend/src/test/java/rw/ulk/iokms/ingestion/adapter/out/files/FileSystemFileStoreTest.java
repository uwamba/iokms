package rw.ulk.iokms.ingestion.adapter.out.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileSystemFileStoreTest {

  @TempDir Path root;

  private FileSystemFileStore store() {
    return new FileSystemFileStore(new FileStoreSettings(root));
  }

  private static InputStream text(String content) {
    return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
  }

  @Test
  void aStoredFileReadsBackWithItsSizeAndNoLeftovers() throws IOException {
    FileSystemFileStore store = store();

    long size = store.put("items/1/2/runbook.txt", text("Restore it."));

    assertThat(size).isEqualTo(11);
    try (InputStream back = store.open("items/1/2/runbook.txt")) {
      assertThat(new String(back.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("Restore it.");
    }
    try (Stream<Path> files = Files.walk(root)) {
      assertThat(files.filter(Files::isRegularFile))
          .containsExactly(root.resolve("items/1/2/runbook.txt"));
    }
  }

  @Test
  void storingAgainReplacesTheFile() throws IOException {
    FileSystemFileStore store = store();
    store.put("a/file.txt", text("old"));

    store.put("a/file.txt", text("new"));

    assertThat(Files.readString(root.resolve("a/file.txt"))).isEqualTo("new");
  }

  @Test
  void aStreamThatBreaksLeavesNoFile() {
    FileSystemFileStore store = store();
    InputStream broken =
        new InputStream() {
          @Override
          public int read() throws IOException {
            throw new IOException("connection reset");
          }
        };

    assertThatThrownBy(() -> store.put("a/file.txt", broken)).isInstanceOf(IOException.class);
    assertThat(root.resolve("a/file.txt")).doesNotExist();
    assertThat(root.resolve("a")).isEmptyDirectory();
  }

  @Test
  void keysCannotLeaveTheFolder() {
    FileSystemFileStore store = store();

    assertThatThrownBy(() -> store.put("../outside.txt", text("x")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> store.open("a/../../outside.txt"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> store.open(".")).isInstanceOf(IllegalArgumentException.class);
    assertThat(root.getParent().resolve("outside.txt")).doesNotExist();
  }

  @Test
  void theFolderMustBeSet() {
    assertThatThrownBy(() -> new FileStoreSettings(null)).isInstanceOf(NullPointerException.class);
  }
}
