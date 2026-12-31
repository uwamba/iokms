package rw.ulk.iokms.ingestion.adapter.out.parsing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import rw.ulk.iokms.ingestion.domain.AllowedFiles;
import rw.ulk.iokms.ingestion.domain.Section;
import rw.ulk.iokms.jobs.application.JobRefused;

/** The real Tika parser on small files made in the test, one of each accepted type. */
class TikaDocumentParserTest {

  private static final int LIMIT = 10_000;

  private final TikaDocumentParser parser = new TikaDocumentParser();

  private static byte[] pdf(String text) throws IOException {
    try (PDDocument document = new PDDocument();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      PDPage page = new PDPage();
      document.addPage(page);
      try (PDPageContentStream content = new PDPageContentStream(document, page)) {
        content.beginText();
        content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
        content.newLineAtOffset(50, 700);
        content.showText(text);
        content.endText();
      }
      document.save(out);
      return out.toByteArray();
    }
  }

  private static byte[] docx(String text) throws IOException {
    try (XWPFDocument document = new XWPFDocument();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      document.createParagraph().createRun().setText(text);
      document.write(out);
      return out.toByteArray();
    }
  }

  /** The smallest OpenDocument text: the mimetype entry first and uncompressed, then content. */
  private static byte[] odt(String heading, String text) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try (ZipOutputStream zip = new ZipOutputStream(out)) {
      byte[] type = "application/vnd.oasis.opendocument.text".getBytes(StandardCharsets.US_ASCII);
      ZipEntry mimetype = new ZipEntry("mimetype");
      mimetype.setMethod(ZipEntry.STORED);
      mimetype.setSize(type.length);
      CRC32 crc = new CRC32();
      crc.update(type);
      mimetype.setCrc(crc.getValue());
      zip.putNextEntry(mimetype);
      zip.write(type);
      zip.closeEntry();
      zip.putNextEntry(new ZipEntry("content.xml"));
      zip.write(
          ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                  + "<office:document-content"
                  + " xmlns:office=\"urn:oasis:names:tc:opendocument:xmlns:office:1.0\""
                  + " xmlns:text=\"urn:oasis:names:tc:opendocument:xmlns:text:1.0\""
                  + " office:version=\"1.2\"><office:body><office:text>"
                  + "<text:h text:outline-level=\"1\">"
                  + heading
                  + "</text:h><text:p>"
                  + text
                  + "</text:p></office:text></office:body></office:document-content>")
              .getBytes(StandardCharsets.UTF_8));
      zip.closeEntry();
    }
    return out.toByteArray();
  }

  private static byte[] utf8(String text) {
    return text.getBytes(StandardCharsets.UTF_8);
  }

  private String detect(byte[] content, String name) throws IOException {
    return parser.detect(new ByteArrayInputStream(content), name);
  }

  private List<Section> parse(byte[] content, String name, int limit) throws IOException {
    return parser.parse(new ByteArrayInputStream(content), name, limit);
  }

  private static String allText(List<Section> sections) {
    return String.join("\n", sections.stream().map(s -> s.heading() + "|" + s.text()).toList());
  }

  @Test
  void aPdfIsDetectedAndItsTextRead() throws IOException {
    byte[] file = pdf("Restore the nightly backup.");

    assertThat(detect(file, "runbook.pdf")).isEqualTo("application/pdf");
    assertThat(allText(parse(file, "runbook.pdf", LIMIT))).contains("Restore the nightly backup.");
  }

  @Test
  void aDocxIsDetectedFromItsContentAndRead() throws IOException {
    byte[] file = docx("Stop the app before the restore.");

    assertThat(AllowedFiles.allows(detect(file, "runbook.docx"))).isTrue();
    assertThat(detect(file, "runbook.docx")).contains("wordprocessingml");
    assertThat(allText(parse(file, "runbook.docx", LIMIT)))
        .contains("Stop the app before the restore.");
  }

  @Test
  void anOdtKeepsItsHeading() throws IOException {
    byte[] file = odt("Restore", "Copy the backup.");

    assertThat(detect(file, "runbook.odt")).isEqualTo("application/vnd.oasis.opendocument.text");
    assertThat(parse(file, "runbook.odt", LIMIT))
        .extracting(Section::heading, Section::text)
        .contains(org.assertj.core.groups.Tuple.tuple("Restore", "Copy the backup."));
  }

  @Test
  void htmlHeadingsStartSectionsAndParagraphsStaySeparate() throws IOException {
    byte[] file =
        utf8(
            "<html><body><p>Intro.</p><h2>Restore</h2><p>Stop the app.</p><p>Copy it.</p>"
                + "<table><tr><td>Host</td><td>db1</td></tr></table></body></html>");

    assertThat(detect(file, "runbook.html")).isEqualTo("text/html");
    assertThat(parse(file, "runbook.html", LIMIT))
        .containsExactly(
            new Section("", "Intro."),
            new Section("Restore", "Stop the app.\n\nCopy it.\n\nHost db1"));
  }

  @ParameterizedTest
  @CsvSource({
    "notes.txt, text/plain",
    "notes.md, text/markdown",
    "hosts.csv, text/csv",
  })
  void plainTextFilesAreDetectedByNameAndRead(String name, String type) throws IOException {
    byte[] file = utf8("host,role\ndb1,primary\n");

    assertThat(detect(file, name)).isEqualTo(type);
    assertThat(AllowedFiles.allows(type)).isTrue();
    assertThat(allText(parse(file, name, LIMIT))).contains("db1,primary");
  }

  @Test
  void aPdfNamedTxtIsStillAPdf() throws IOException {
    assertThat(detect(pdf("Hidden."), "notes.txt")).isEqualTo("application/pdf");
  }

  @Test
  void aProgramNamedPdfIsNotAcceptedAsAPdf() throws IOException {
    byte[] program = new byte[512];
    program[0] = 'M';
    program[1] = 'Z';

    String type = detect(program, "runbook.pdf");

    assertThat(type).isNotEqualTo("application/pdf");
    assertThat(AllowedFiles.allows(type)).isFalse();
  }

  @Test
  void moreTextThanTheLimitRefusesTheFile() {
    byte[] file = utf8("word ".repeat(100));

    assertThatThrownBy(() -> parse(file, "long.txt", 50))
        .isInstanceOf(JobRefused.class)
        .hasMessage("The file has more than 50 characters of text");
  }

  @Test
  void aDamagedFileIsRefusedInPlainWords() throws IOException {
    byte[] broken = java.util.Arrays.copyOf(docx("Text."), 200);

    assertThatThrownBy(() -> parse(broken, "runbook.docx", LIMIT))
        .isInstanceOf(JobRefused.class)
        .hasMessage(TikaDocumentParser.UNREADABLE);
  }
}
