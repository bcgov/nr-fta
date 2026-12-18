package ca.bc.gov.nrs.fta.submission.read;

import ca.bc.gov.nrs.fta.submission.SubmissionIssue;
import ca.bc.gov.nrs.fta.submission.SubmissionIssue.Severity;
import ca.bc.gov.nrs.fta.submission.SubmissionIssue.Stage;
import ca.bc.gov.nrs.fta.submission.model.Submission;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.XMLConstants;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.transform.Source;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * Reads an uploaded FTA submission: what legacy ESF did on upload (file type, the one-file zip,
 * the schema version from {@code xsi:schemaLocation}, XML schema validation) followed by FTASVC's
 * parse into its XML model, GML geometry included.
 *
 * <p>Every problem is collected rather than thrown, so the screen can list them all; the
 * submission comes back only when there are no {@link Severity#ERROR}s in the file, schema or
 * geometry.
 */
@Component
public class SubmissionReader {

  static final String ESF_NS = "http://www.for.gov.bc.ca/schema/esf";
  static final String FTA_NS = "http://www.for.gov.bc.ca/schema/fta";
  private static final String XSI_NS = XMLConstants.W3C_XML_SCHEMA_INSTANCE_NS_URI;

  /** The schema versions bundled under resources/submission/schema (legacy also took 7 and 8). */
  static final List<Integer> SUPPORTED_VERSIONS = List.of(9, 10);

  private static final int MAX_ISSUES = 500;

  private final SchemaVersionResolver versions;
  private final Map<Integer, Schema> schemas = new ConcurrentHashMap<>();

  public SubmissionReader(SchemaVersionResolver versions) {
    this.versions = versions;
  }

  /** The submission read, or none, with every issue found on the way. */
  public record ReadResult(Optional<Submission> submission, List<SubmissionIssue> issues,
      Integer schemaVersion) {}

  public ReadResult read(String fileName, byte[] content) {
    List<SubmissionIssue> issues = new ArrayList<>();
    byte[] xml = unwrap(fileName, content, issues);
    if (xml == null) {
      return new ReadResult(Optional.empty(), issues, null);
    }
    Integer version = schemaVersion(xml, issues);
    if (version == null) {
      return new ReadResult(Optional.empty(), issues, null);
    }
    if (!validateSchema(xml, version, issues)) {
      return new ReadResult(Optional.empty(), issues, version);
    }
    try {
      Document doc = LocatedDom.parse(xml);
      Submission submission = new SubmissionParser(version, issues).parse(doc);
      boolean blocked = issues.stream().anyMatch(i -> i.severity() == Severity.ERROR);
      return new ReadResult(blocked ? Optional.empty() : Optional.of(submission), issues, version);
    } catch (IOException | SAXException e) {
      issues.add(new SubmissionIssue(Stage.SCHEMA, Severity.ERROR, null,
          "The file is not a well-formed XML document: " + e.getMessage(), null, null, null, null));
      return new ReadResult(Optional.empty(), issues, version);
    }
  }

  /** The XML itself: the file, or the single file inside a zip (ESF UploadUtils). */
  private static byte[] unwrap(String fileName, byte[] content, List<SubmissionIssue> issues) {
    String name = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
    if (content == null || content.length == 0) {
      issues.add(SubmissionIssue.fileError(null, "The file is empty."));
      return null;
    }
    if (name.endsWith(".xml")) {
      return content;
    }
    if (!name.endsWith(".zip")) {
      issues.add(SubmissionIssue.fileError(null,
          "The file must be an XML file (.xml) or a zip file (.zip) holding one XML file."));
      return null;
    }
    try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
      byte[] found = null;
      int files = 0;
      for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
        if (e.isDirectory()) {
          continue;
        }
        files++;
        if (files == 1) {
          found = readLimited(zip, 64L * 1024 * 1024);
        }
      }
      if (files == 0) {
        issues.add(SubmissionIssue.fileError(null, "The zip file contains no files."));
        return null;
      }
      if (files > 1) {
        issues.add(SubmissionIssue.fileError(null,
            "The zip file contains more than one file. It must hold only the submission XML."));
        return null;
      }
      return found;
    } catch (IOException e) {
      issues.add(SubmissionIssue.fileError(null, "The zip file could not be read."));
      return null;
    }
  }

  private static byte[] readLimited(InputStream in, long max) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[8192];
    long total = 0;
    for (int n; (n = in.read(buf)) > 0; ) {
      total += n;
      if (total > max) {
        throw new IOException("The file inside the zip is too large.");
      }
      out.write(buf, 0, n);
    }
    return out.toByteArray();
  }

  /**
   * The {@code fta} schema version named in the root's {@code xsi:schemaLocation}, as ESF's
   * SchemaUtils.getSchemaVersion found it: the location after the FTA namespace, looked up in
   * XML_SCHEMA_VERSION.
   */
  private Integer schemaVersion(byte[] xml, List<SubmissionIssue> issues) {
    String root;
    String location;
    try {
      XMLInputFactory xif = XMLInputFactory.newFactory();
      xif.setProperty(XMLInputFactory.SUPPORT_DTD, false);
      xif.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
      XMLStreamReader r = xif.createXMLStreamReader(new ByteArrayInputStream(xml));
      while (r.hasNext() && r.next() != XMLStreamConstants.START_ELEMENT) {
        // skip to the root
      }
      if (!r.isStartElement()) {
        issues.add(schemaError("The file has no XML content.", null, null));
        return null;
      }
      root = "{" + r.getNamespaceURI() + "}" + r.getLocalName();
      location = r.getAttributeValue(XSI_NS, "schemaLocation");
      r.close();
    } catch (XMLStreamException e) {
      Integer line = e.getLocation() == null ? null : e.getLocation().getLineNumber();
      issues.add(schemaError("The file is not a well-formed XML document: " + e.getMessage(),
          line, null));
      return null;
    }
    if (!("{" + ESF_NS + "}ESFSubmission").equals(root)) {
      issues.add(schemaError("The file is not an FTA submission: its root tag must be"
          + " esf:ESFSubmission.", 1, null));
      return null;
    }
    if (location == null || location.isBlank()) {
      issues.add(schemaError("The submission header has no xsi:schemaLocation, so its schema"
          + " version cannot be found.", 1, null));
      return null;
    }
    String url = locationAfter(location, FTA_NS);
    if (url == null) {
      issues.add(schemaError("The FTA namespace cannot be located in the submission header"
          + " (xsi:schemaLocation).", 1, null));
      return null;
    }
    Optional<SchemaVersionResolver.SchemaVersion> found = versions.resolve(url);
    if (found.isEmpty()) {
      issues.add(schemaError("Cannot find the FTA schema version for location " + url + ".", 1,
          null));
      return null;
    }
    SchemaVersionResolver.SchemaVersion v = found.get();
    if (!v.supported() || !SUPPORTED_VERSIONS.contains(v.version())) {
      issues.add(schemaError("Submission schema fta version " + v.version()
          + " is no longer supported. Please contact the Ministry of Forests for help resolving"
          + " this issue.", 1, null));
      return null;
    }
    return v.version();
  }

  /** The token after {@code namespace} in a schemaLocation list. */
  static String locationAfter(String schemaLocation, String namespace) {
    String[] tokens = schemaLocation.trim().split("\\s+");
    for (int i = 0; i + 1 < tokens.length; i++) {
      if (tokens[i].equals(namespace)) {
        return tokens[i + 1];
      }
    }
    return null;
  }

  private boolean validateSchema(byte[] xml, int version, List<SubmissionIssue> issues) {
    int before = issues.size();
    try {
      Validator validator = schema(version).newValidator();
      // The file is untrusted: no DOCTYPE, no external DTD or schema fetched while validating.
      // The schema is the bundled one already set on the validator.
      validator.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      validator.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      validator.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
      validator.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
      validator.setErrorHandler(new ErrorHandler() {
        @Override
        public void warning(SAXParseException e) {
          add(e, Severity.WARNING);
        }

        @Override
        public void error(SAXParseException e) {
          add(e, Severity.ERROR);
        }

        @Override
        public void fatalError(SAXParseException e) throws SAXException {
          add(e, Severity.ERROR);
          throw e;
        }

        private void add(SAXParseException e, Severity severity) {
          if (issues.size() - before < MAX_ISSUES) {
            issues.add(new SubmissionIssue(Stage.SCHEMA, severity,
                SchemaMessages.code(e.getMessage()), SchemaMessages.friendly(e.getMessage()),
                e.getLineNumber() > 0 ? e.getLineNumber() : null,
                e.getColumnNumber() > 0 ? e.getColumnNumber() : null, null, null));
          }
        }
      });
      validator.validate(new StreamSource(new ByteArrayInputStream(xml)));
    } catch (SAXException e) {
      // fatal: already recorded
    } catch (IOException e) {
      issues.add(schemaError("The file could not be read: " + e.getMessage(), null, null));
    }
    return issues.subList(before, issues.size()).stream()
        .noneMatch(i -> i.severity() == Severity.ERROR);
  }

  /**
   * The schema for a version: the ESF envelope and the FTA base schema together, as ESF handed
   * both to its parser (their namespace-only imports resolve against each other).
   */
  Schema schema(int version) {
    return schemas.computeIfAbsent(version, v -> {
      try {
        SchemaFactory sf = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
        sf.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        sf.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "file,jar,jar:file");
        // GML 2.1.2 (2002) restricts particles in ways today's Xerces calls incomplete
        // (rcase-RecurseLax.2); ESF's older Xerces accepted it. Skip only that schema-construction
        // check — submissions are still validated in full against the schema.
        sf.setFeature("http://apache.org/xml/features/validation/schema-full-checking", false);
        String base = "submission/schema/v" + v + "/";
        Source[] sources = {
            source(base + "GML-2.12/feature.xsd"),
            source(base + "MOF/mof-base.xsd"),
            source(base + "MOF/esf-submission.xsd"),
            source(base + "MOF/mof-fta.xsd"),
        };
        return sf.newSchema(sources);
      } catch (SAXException e) {
        throw new IllegalStateException("FTA submission schema v" + v + " failed to load", e);
      }
    });
  }

  private static Source source(String resource) {
    URL url = SubmissionReader.class.getClassLoader().getResource(resource);
    if (url == null) {
      throw new IllegalStateException("Missing schema resource " + resource);
    }
    return new StreamSource(url.toExternalForm());
  }

  private static SubmissionIssue schemaError(String message, Integer line, Integer column) {
    return new SubmissionIssue(Stage.SCHEMA, Severity.ERROR, null, message, line, column, null,
        null);
  }
}
