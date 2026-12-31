package rw.ulk.iokms.ingestion.application;

import java.util.List;
import java.util.Set;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** The searchable chunks (spec D5 §1: the chunk table with pgvector). */
public interface ChunkIndex {

  /**
   * Makes these the item's only text chunks, in one transaction: the old ones, of any version, are
   * removed. The chunks of files added up to this version become searchable too. Running it twice
   * leaves the same chunks, never twice as many.
   */
  void replace(IndexedVersion version, List<IndexEntry> entries);

  /**
   * Makes these the file's only chunks, in one transaction. They are searchable at once if the
   * file's version is already published, otherwise from its approval on.
   */
  void replaceFile(IndexedFile file, List<IndexEntry> entries);

  /** Removes all the item's chunks, so nothing of it can be found. */
  void remove(ItemId item);

  /** Copies new access rules onto all the item's chunks. */
  void updateAccess(ItemId item, AccessPolicy policy);

  /** The items that have chunks of their own text (file chunks are not counted). */
  Set<ItemId> indexedItems();
}
