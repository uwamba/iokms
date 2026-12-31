package rw.ulk.iokms.ingestion.adapter.in.web;

import java.io.IOException;
import java.io.InputStream;
import org.springframework.web.multipart.MultipartFile;
import rw.ulk.iokms.ingestion.application.UploadedFile;

/** A file from a multipart form, as the upload use case sees it. */
record MultipartUpload(MultipartFile part) implements UploadedFile {

  @Override
  public String name() {
    String name = part.getOriginalFilename();
    return name == null ? "" : name;
  }

  @Override
  public long size() {
    return part.getSize();
  }

  @Override
  public InputStream open() throws IOException {
    return part.getInputStream();
  }
}
