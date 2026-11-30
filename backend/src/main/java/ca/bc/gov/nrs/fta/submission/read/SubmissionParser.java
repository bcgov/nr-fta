package ca.bc.gov.nrs.fta.submission.read;

import ca.bc.gov.nrs.fta.submission.SubmissionIssue;
import ca.bc.gov.nrs.fta.submission.SubmissionIssue.Severity;
import ca.bc.gov.nrs.fta.submission.SubmissionIssue.Stage;
import ca.bc.gov.nrs.fta.submission.model.Submission;
import ca.bc.gov.nrs.fta.submission.model.Submission.Application;
import ca.bc.gov.nrs.fta.submission.model.Submission.CutBlock;
import ca.bc.gov.nrs.fta.submission.model.Submission.MapBlock;
import ca.bc.gov.nrs.fta.submission.model.Submission.SpatialMetadata;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.locationtech.jts.geom.Geometry;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Turns a schema-valid submission DOM into the {@link Submission} model: legacy FTASVC's
 * extractors ({@code extractors/*Extractor}). The schema has already guaranteed structure and
 * types, so values are read without re-checking them; geometry goes through {@link GmlReader}.
 */
final class SubmissionParser {

  private static final String MOF_NS = "http://www.for.gov.bc.ca/schema/base";

  private final int version;
  private final List<SubmissionIssue> issues;

  SubmissionParser(int version, List<SubmissionIssue> issues) {
    this.version = version;
    this.issues = issues;
  }

  Submission parse(Document doc) {
    Element root = doc.getDocumentElement();
    Element meta = child(root, SubmissionReader.ESF_NS, "submissionMetadata");
    Element content = child(root, SubmissionReader.ESF_NS, "submissionContent");
    Element fta = content == null ? null : child(content, SubmissionReader.FTA_NS, "FTASubmission");
    Element sm = fta == null ? null
        : child(child(fta, SubmissionReader.FTA_NS, "submissionMetadataProperty"),
            SubmissionReader.FTA_NS, "SubmissionMetadata");

    List<Application> apps = new ArrayList<>();
    if (fta != null) {
      int index = 0;
      for (Element item : children(fta, SubmissionReader.FTA_NS, "submissionItem")) {
        Element feature = firstElement(item);
        if (feature == null) {
          continue;
        }
        index++;
        Application app = application(index, feature);
        if (app != null) {
          apps.add(app);
        }
      }
    }
    return new Submission(
        version,
        text(meta, SubmissionReader.ESF_NS, "emailAddress"),
        text(meta, SubmissionReader.ESF_NS, "telephoneNumber"),
        ftaText(sm, "districtCode"),
        ftaText(sm, "clientCode"),
        ftaText(sm, "clientLocationCode"),
        List.copyOf(apps));
  }

  private Application application(int index, Element e) {
    Integer line = LocatedDom.line(e);
    GmlReader gml = new GmlReader(issues, index);
    return switch (e.getLocalName()) {
      case "HarvestApplicationWithCP" -> {
        String cpId = ftaText(e, "cuttingPermitID");
        yield new Submission.HarvestWithCp(
            index, ftaText(e, "forestFileID"), ftaText(e, "fileType"),
            ftaText(e, "applicationDescription"), ftaText(e, "district"),
            ftaText(e, "applicationPurpose"), ftaText(e, "associatedSubmission"),
            integer(ftaText(e, "tenureTerm")), cpId, ftaText(e, "location"),
            ftaText(e, "markingInstrumentCode"), ftaText(e, "markingMethodCode"),
            bool(ftaText(e, "deciduousIndicator")), bool(ftaText(e, "catastrophicIndicator")),
            bool(ftaText(e, "cruiseBasedIndicator")), bool(ftaText(e, "crownGrantedIndicator")),
            ftaText(e, "higherLevelPlanReference"), ftaText(e, "bCTSOffice"),
            spatialMetadata(e), ftaText(e, "salvageTypeCode"),
            gml.read(child(e, SubmissionReader.FTA_NS, "extentOf"), "CP: " + nz(cpId)),
            cutBlocks(e, "CutBlockWithCP", gml), line);
      }
      case "HarvestApplicationNoCP" -> new Submission.HarvestNoCp(
          index, ftaText(e, "forestFileID"), ftaText(e, "fileType"),
          ftaText(e, "applicationDescription"), ftaText(e, "district"),
          ftaText(e, "managementUnitType"), ftaText(e, "managementUnitID"),
          ftaText(e, "applicationPurpose"), ftaText(e, "associatedSubmission"),
          ftaText(e, "location"), integer(ftaText(e, "tenureTerm")),
          ftaText(e, "referToFileNumber"), ftaText(e, "blockID"),
          ftaText(e, "adjudicationComment"), ftaText(e, "purposeCode"),
          ftaText(e, "higherLevelPlanReference"), ftaText(e, "licenseeHarvestAuthorityID"),
          ftaText(e, "licenceRegulationCode"), ftaText(e, "bCTSOffice"), spatialMetadata(e),
          gml.read(child(e, SubmissionReader.FTA_NS, "extentOf"), "File"),
          cutBlocks(e, "CutBlockNoCP", gml), line);
      case "RangeTenureApplication" -> new Submission.RangeApplication(
          index, ftaText(e, "forestFileID"), ftaText(e, "fileType"),
          ftaText(e, "applicationDescription"), ftaText(e, "district"),
          ftaText(e, "applicationPurpose"), ftaText(e, "associatedSubmission"),
          integer(ftaText(e, "authorizedHarvestableForage")), ftaText(e, "hayCuttingAreaNumber"),
          integer(ftaText(e, "tenureTerm")),
          mapBlocks(e, "rangeMapBlockMember", "RangeMapBlock", "tenureBlock", gml), line);
      case "TimberLicence" -> new Submission.TimberLicence(
          index, ftaText(e, "forestFileID"), ftaText(e, "applicationDescription"),
          ftaText(e, "district"), ftaText(e, "applicationPurpose"),
          ftaText(e, "associatedSubmission"),
          mapBlocks(e, "TimberLicenceMapBlockMember", "TimberLicenceMapBlock", "mapBlockID", gml),
          line);
      case "TimberLicenceElimination" -> new Submission.TimberLicenceElimination(
          index, ftaText(e, "forestFileID"), ftaText(e, "applicationDescription"),
          ftaText(e, "district"),
          mapBlocks(e, "TimberLicenceEliminationMapBlockMember",
              "TimberLicenceEliminationMapBlock", "mapBlockID", gml),
          line);
      default -> {
        // Roads (v9) were switched off in legacy (FTA5-36) and Chart has no element.
        issues.add(new SubmissionIssue(Stage.RULE, Severity.ERROR, "fta.submission.app.invalid",
            e.getLocalName() + " applications are not accepted.", line, null, index, null));
        yield null;
      }
    };
  }

  private List<CutBlock> cutBlocks(Element app, String blockName, GmlReader gml) {
    List<CutBlock> out = new ArrayList<>();
    for (Element member : children(app, SubmissionReader.FTA_NS, "cutblockMember")) {
      Element b = child(member, SubmissionReader.FTA_NS, blockName);
      if (b == null) {
        continue;
      }
      String id = ftaText(b, "cutBlockID");
      out.add(new CutBlock(
          id, ftaText(b, "applicationPurpose"), ftaText(b, "blockDescription"),
          ftaText(b, "regulationCode"), ftaText(b, "amendmentReason"),
          decimal(ftaText(b, "plannedGrossArea")), decimal(ftaText(b, "plannedNetArea")),
          decimal(ftaText(b, "cruiseVolume")), date(ftaText(b, "plannedHarvestDate")),
          ftaText(b, "adjudicationComment"), ftaText(b, "ownedByFile"),
          ftaText(b, "ownedByCuttingPermit"), ftaText(b, "reforestationDeclarationCode"),
          spatialMetadata(b),
          gml.read(child(b, SubmissionReader.FTA_NS, "extentOf"),
              id == null || id.isBlank() ? "Cut Block ID Not Supplied" : "Cut Block ID " + id),
          LocatedDom.line(b)));
    }
    return List.copyOf(out);
  }

  private List<MapBlock> mapBlocks(Element app, String memberName, String blockName,
      String idName, GmlReader gml) {
    List<MapBlock> out = new ArrayList<>();
    for (Element member : children(app, SubmissionReader.FTA_NS, memberName)) {
      Element b = child(member, SubmissionReader.FTA_NS, blockName);
      if (b == null) {
        continue;
      }
      String id = ftaText(b, idName);
      Geometry geometry = gml.read(child(b, SubmissionReader.FTA_NS, "extentOf"),
          id == null || id.isBlank() ? "Map Block ID Not Supplied" : "Map Block ID " + id);
      out.add(new MapBlock(id, ftaText(b, "applicationPurpose"),
          ftaText(b, "adjudicationComment"), spatialMetadata(b), geometry, LocatedDom.line(b)));
    }
    return List.copyOf(out);
  }

  private static SpatialMetadata spatialMetadata(Element parent) {
    Element sm = child(parent, MOF_NS, "spatialMetaData");
    if (sm == null) {
      return null;
    }
    return new SpatialMetadata(text(sm, MOF_NS, "dataSourceCode"),
        text(sm, MOF_NS, "captureMethodCode"), date(text(sm, MOF_NS, "observationDate")),
        text(sm, MOF_NS, "dataQualityComment"));
  }

  private static String ftaText(Element parent, String local) {
    return text(parent, SubmissionReader.FTA_NS, local);
  }

  private static String text(Element parent, String ns, String local) {
    Element e = child(parent, ns, local);
    if (e == null) {
      return null;
    }
    String t = e.getTextContent().trim();
    return t.isEmpty() ? null : t;
  }

  private static Element child(Element parent, String ns, String local) {
    if (parent == null) {
      return null;
    }
    for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof Element e && ns.equals(e.getNamespaceURI())
          && local.equals(e.getLocalName())) {
        return e;
      }
    }
    return null;
  }

  private static List<Element> children(Element parent, String ns, String local) {
    List<Element> out = new ArrayList<>();
    if (parent == null) {
      return out;
    }
    for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof Element e && ns.equals(e.getNamespaceURI())
          && local.equals(e.getLocalName())) {
        out.add(e);
      }
    }
    return out;
  }

  private static Element firstElement(Element parent) {
    for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof Element e) {
        return e;
      }
    }
    return null;
  }

  private static String nz(String s) {
    return s == null ? "" : s;
  }

  private static Integer integer(String s) {
    return s == null ? null : Integer.valueOf(s);
  }

  private static BigDecimal decimal(String s) {
    return s == null ? null : new BigDecimal(s);
  }

  private static LocalDate date(String s) {
    return s == null ? null : LocalDate.parse(s.length() > 10 ? s.substring(0, 10) : s);
  }

  private static Boolean bool(String s) {
    return s == null ? null : ("true".equals(s) || "1".equals(s));
  }
}
