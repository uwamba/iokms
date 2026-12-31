package rw.ulk.iokms.ingestion.application;

import java.util.Optional;
import java.util.UUID;

/** The records of files added to items. */
public interface ItemFiles {

  void save(StoredFile file);

  Optional<StoredFile> find(UUID id);
}
