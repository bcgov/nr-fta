package ca.bc.gov.nrs.fta.submission;

import static org.assertj.core.api.Assertions.assertThat;

import ca.bc.gov.nrs.fta.submission.SubmissionIssue.Severity;
import ca.bc.gov.nrs.fta.submission.SubmissionIssue.Stage;
import ca.bc.gov.nrs.fta.submission.model.Submission;
import ca.bc.gov.nrs.fta.submission.model.Submission.HarvestWithCp;
import ca.bc.gov.nrs.fta.submission.read.SchemaVersionResolver;
import ca.bc.gov.nrs.fta.submission.read.SchemaVersionResolver.SchemaVersion;
import ca.bc.gov.nrs.fta.submission.read.SubmissionReader;
import ca.bc.gov.nrs.fta.submission.read.SubmissionReader.ReadResult;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

@DisplayName("Unit Test | SubmissionReader")
class SubmissionReaderTest {

  private static final String V10_URL = "https://example.test/fta/10/mof-fta.xsd";

  private final SchemaVersionResolver versions = Mockito.mock(SchemaVersionResolver.class);
  private final SubmissionReader reader = new SubmissionReader(versions);

  SubmissionReaderTest() {
    Mockito.when(versions.resolve(V10_URL))
        .thenReturn(Optional.of(new SchemaVersion(7L, 10, true, true, "EPSG:3005")));
  }

  static String fixture(String name) throws IOException {
    try (InputStream in = SubmissionReaderTest.class.getResourceAsStream("/submission/" + name)) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private ReadResult read(String xml) {
    return reader.read("sub.xml", xml.getBytes(StandardCharsets.UTF_8));
  }

  @Test
  void aValidV10SubmissionIsReadIntoTheModel() throws IOException {
    ReadResult r = read(fixture("v10-valid.xml"));

    assertThat(r.issues()).isEmpty();
    assertThat(r.schemaVersion()).isEqualTo(10);
    Submission s = r.submission().orElseThrow();
    assertThat(s.clientNumber()).isEqualTo("00001234");
    assertThat(s.districtCode()).isEqualTo("DCK");
    assertThat(s.applications()).singleElement().isInstanceOfSatisfying(HarvestWithCp.class, cp -> {
      assertThat(cp.forestFileId()).isEqualTo("A12345");
      assertThat(cp.cuttingPermitId()).isEqualTo("12");
      assertThat(cp.cutBlocks()).singleElement().satisfies(cb -> {
        assertThat(cb.cutBlockId()).isEqualTo("1");
        assertThat(cb.geometry().getArea()).isEqualTo(90_000.0);
        assertThat(cb.geometry().getSRID()).isEqualTo(3005);
        assertThat(cb.line()).isNotNull();
      });
    });
  }

  @Test
  void aZipWithTheOneXmlIsRead() throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
      zip.putNextEntry(new ZipEntry("sub.xml"));
      zip.write(fixture("v10-valid.xml").getBytes(StandardCharsets.UTF_8));
      zip.closeEntry();
    }
    assertThat(reader.read("sub.zip", bytes.toByteArray()).submission()).isPresent();
  }

  @Test
  void aZipWithTwoFilesIsRefused() throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
      for (String n : new String[] {"a.xml", "b.xml"}) {
        zip.putNextEntry(new ZipEntry(n));
        zip.write("<x/>".getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
      }
    }
    assertThat(reader.read("sub.zip", bytes.toByteArray()).issues()).singleElement()
        .satisfies(i -> {
          assertThat(i.stage()).isEqualTo(Stage.FILE);
          assertThat(i.message()).contains("more than one file");
        });
  }

  @Test
  void otherFileTypesAreRefused() {
    assertThat(reader.read("sub.pdf", new byte[] {1}).issues()).singleElement()
        .satisfies(i -> assertThat(i.stage()).isEqualTo(Stage.FILE));
  }

  @Test
  void anUnknownSchemaLocationIsRefused() throws IOException {
    ReadResult r = read(fixture("v10-valid.xml").replace(V10_URL, "https://example.test/x.xsd"));
    assertThat(r.issues()).singleElement()
        .satisfies(i -> assertThat(i.message()).contains("Cannot find the FTA schema version"));
  }

  @Test
  void anUnsupportedVersionIsRefused() throws IOException {
    Mockito.when(versions.resolve(V10_URL))
        .thenReturn(Optional.of(new SchemaVersion(7L, 10, false, true, null)));
    assertThat(read(fixture("v10-valid.xml")).issues()).singleElement()
        .satisfies(i -> assertThat(i.message()).contains("no longer supported"));
  }

  @Test
  void schemaErrorsCarryTheirLineAndAPlainMessage() throws IOException {
    ReadResult r = read(fixture("v10-valid.xml")
        .replace("<fta:applicationPurpose>A</fta:applicationPurpose>\n          <fta:cuttingPermitID>",
            "<fta:applicationPurpose>Z</fta:applicationPurpose>\n          <fta:cuttingPermitID>"));

    assertThat(r.submission()).isEmpty();
    assertThat(r.issues()).isNotEmpty().allSatisfy(i -> {
      assertThat(i.stage()).isEqualTo(Stage.SCHEMA);
      assertThat(i.line()).isNotNull();
    });
    assertThat(r.issues()).anySatisfy(i -> {
      assertThat(i.code()).isEqualTo("cvc-enumeration-valid");
      assertThat(i.message()).isEqualTo("Value 'Z' is not one of the valid values: A, N, R.");
    });
  }

  @Test
  void aMissingTagIsNamed() throws IOException {
    ReadResult r = read(fixture("v10-valid.xml")
        .replace("<fta:cuttingPermitID>12</fta:cuttingPermitID>", ""));
    assertThat(r.issues()).anySatisfy(i -> {
      assertThat(i.code()).startsWith("cvc-complex-type.2.4");
      assertThat(i.message()).contains("cuttingPermitID").doesNotContain("http://");
    });
  }

  @Test
  void anUnclosedRingIsAGeometryErrorOnItsLine() throws IOException {
    ReadResult r = read(fixture("v10-valid.xml").replace(
        "1200000,500300 1200000,500000</gml:coordinates>",
        "1200000,500300 1200001,500001</gml:coordinates>"));

    assertThat(r.submission()).isEmpty();
    assertThat(r.issues()).singleElement().satisfies(i -> {
      assertThat(i.stage()).isEqualTo(Stage.GEOMETRY);
      assertThat(i.severity()).isEqualTo(Severity.ERROR);
      assertThat(i.application()).isEqualTo(1);
      assertThat(i.feature()).isEqualTo("Cut Block ID 1");
      assertThat(i.message()).contains("does not close");
    });
  }

  @Test
  void aSelfIntersectingPolygonIsRefused() throws IOException {
    ReadResult r = read(fixture("v10-valid.xml").replace(
        "1200000,500000 1200300,500000 1200300,500300 1200000,500300 1200000,500000",
        "1200000,500000 1200300,500300 1200300,500000 1200000,500300 1200000,500000"));
    assertThat(r.issues()).singleElement()
        .satisfies(i -> assertThat(i.message()).contains("Self intersecting"));
  }

  @Test
  void geometryOutsideBritishColumbiaIsRefused() throws IOException {
    ReadResult r = read(fixture("v10-valid.xml").replace(
        "1200000,500000 1200300,500000 1200300,500300 1200000,500300 1200000,500000",
        "10,10 300,10 300,300 10,300 10,10"));
    assertThat(r.issues()).singleElement()
        .satisfies(i -> assertThat(i.message()).contains("not within British Columbia"));
  }

  @Test
  void geographicCoordinatesAreReprojectedToBcAlbers() throws IOException {
    ReadResult r = read(fixture("v10-valid.xml")
        .replace("<gml:Polygon srsName=\"EPSG:3005\">", "<gml:Polygon srsName=\"EPSG:4326\">")
        .replace("1200000,500000 1200300,500000 1200300,500300 1200000,500300 1200000,500000",
            "-123.40,48.50 -123.39,48.50 -123.39,48.51 -123.40,48.51 -123.40,48.50"));

    assertThat(r.issues()).isEmpty();
    HarvestWithCp cp = (HarvestWithCp) r.submission().orElseThrow().applications().get(0);
    assertThat(cp.cutBlocks().get(0).geometry().getEnvelopeInternal().getMinX())
        .isBetween(1_150_000.0, 1_250_000.0);
  }

  @Test
  void aGeometryWithoutACoordinateSystemIsRefused() throws IOException {
    ReadResult r = read(fixture("v10-valid.xml")
        .replace("<gml:Polygon srsName=\"EPSG:3005\">", "<gml:Polygon>"));
    assertThat(r.issues()).singleElement().satisfies(i -> {
      assertThat(i.code()).isEqualTo("fta.submission.gml.no.coord.system");
      assertThat(i.stage()).isEqualTo(Stage.GEOMETRY);
    });
  }

  @Test
  void aDoctypeIsRefused() throws IOException {
    String xml = fixture("v10-valid.xml").replace("<?xml version=\"1.0\" encoding=\"UTF-8\"?>",
        "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>");
    ReadResult r = read(xml);
    assertThat(r.submission()).isEmpty();
    assertThat(r.issues()).isNotEmpty();
  }
}
