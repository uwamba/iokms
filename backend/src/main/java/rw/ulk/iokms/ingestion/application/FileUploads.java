package rw.ulk.iokms.ingestion.application;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.ingestion.domain.AllowedFiles;
import rw.ulk.iokms.ingestion.domain.FileNames;
import rw.ulk.iokms.knowledge.application.DraftFiles;
import rw.ulk.iokms.knowledge.application.DraftVersion;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;

/**
 * Adds a file to a draft (spec D4 §3). The API only checks and stores it, then answers at once;
 * parsing happens in the worker. Only the owner may add files, only while the item is a draft, and
 * only files of the accepted types and size (spec D8 §1: harmful upload).
 */
@Service
public class FileUploads {

  static final String FIELD = "file";

  private final DraftFiles drafts;
  private final DocumentParser parser;
  private final FileStore store;
  private final UploadRecords records;

  public FileUploads(
      DraftFiles drafts, DocumentParser parser, FileStore store, UploadRecords records) {
    this.drafts = drafts;
    this.parser = parser;
    this.store = store;
    this.records = records;
  }

  /**
   * @throws InvalidFieldValues on the field {@code file} if it is empty, too large or of a type
   *     that is not accepted
   */
  @Transactional
  public UploadReceipt upload(SignedInUser user, ItemId item, UploadedFile file) {
    DraftVersion draft = drafts.draftFor(user, item);
    checkSize(file.size());
    String fileName = FileNames.safe(file.name());
    try {
      String type = detect(file, fileName);
      UUID fileId = UUID.randomUUID();
      String key = "items/" + item.value() + "/" + fileId + "/" + fileName;
      MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
      long size;
      try (InputStream content = new DigestInputStream(file.open(), sha256)) {
        size = store.put(key, content);
      }
      StoredFile stored =
          new StoredFile(
              fileId,
              item,
              draft.versionId(),
              draft.number(),
              key,
              fileName,
              type,
              size,
              HexFormat.of().formatHex(sha256.digest()),
              user.id());
      return new UploadReceipt(records.record(stored), fileId, fileName);
    } catch (IOException e) {
      throw new UncheckedIOException("could not store the file", e);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is part of every Java runtime", e);
    }
  }

  private static void checkSize(long size) {
    if (size <= 0) {
      throw refused("is empty");
    }
    if (size > AllowedFiles.MAX_BYTES) {
      throw refused("is larger than 50 MB");
    }
  }

  private String detect(UploadedFile file, String fileName) throws IOException {
    String type;
    try (InputStream content = file.open()) {
      type = parser.detect(content, fileName);
    }
    if (!AllowedFiles.allows(type)) {
      throw refused("must be a " + AllowedFiles.ACCEPTED + " file");
    }
    return type;
  }

  private static InvalidFieldValues refused(String reason) {
    return new InvalidFieldValues(List.of(new FieldError(FIELD, reason)));
  }
}
