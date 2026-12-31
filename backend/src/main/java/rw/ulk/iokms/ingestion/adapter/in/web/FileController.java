package rw.ulk.iokms.ingestion.adapter.in.web;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.ingestion.application.FileUploads;
import rw.ulk.iokms.ingestion.application.IngestionJobView;
import rw.ulk.iokms.ingestion.application.IngestionQueries;
import rw.ulk.iokms.ingestion.application.UploadReceipt;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** File upload and job status (spec D6 "Ingestion jobs"; docs/api-contract.md). */
@RestController
@RequestMapping("/api")
class FileController {

  private final FileUploads uploads;
  private final IngestionQueries queries;

  FileController(FileUploads uploads, IngestionQueries queries) {
    this.uploads = uploads;
    this.queries = queries;
  }

  /** Answers 202 as soon as the file is stored and its job queued (spec D4 §3). */
  @PostMapping(path = "/items/{id}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  ResponseEntity<UploadReceipt> upload(
      SignedInUser user, @PathVariable UUID id, @RequestParam("file") MultipartFile file) {
    UploadReceipt receipt = uploads.upload(user, new ItemId(id), new MultipartUpload(file));
    return ResponseEntity.accepted()
        .location(URI.create("/api/ingestions/" + receipt.jobId()))
        .body(receipt);
  }

  @GetMapping("/ingestions/{jobId}")
  IngestionJobView job(SignedInUser user, @PathVariable UUID jobId) {
    return queries.job(user, jobId);
  }

  @GetMapping("/items/{id}/ingestions")
  List<IngestionJobView> forItem(SignedInUser user, @PathVariable UUID id) {
    return queries.forItem(user, new ItemId(id));
  }
}
