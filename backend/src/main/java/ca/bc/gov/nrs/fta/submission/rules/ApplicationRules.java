package ca.bc.gov.nrs.fta.submission.rules;

import ca.bc.gov.nrs.fta.submission.model.Submission;
import ca.bc.gov.nrs.fta.submission.model.Submission.Application;
import ca.bc.gov.nrs.fta.submission.model.Submission.CutBlock;
import ca.bc.gov.nrs.fta.submission.model.Submission.HarvestNoCp;
import ca.bc.gov.nrs.fta.submission.model.Submission.HarvestWithCp;
import ca.bc.gov.nrs.fta.submission.model.Submission.MapBlock;
import ca.bc.gov.nrs.fta.submission.model.Submission.RangeApplication;
import ca.bc.gov.nrs.fta.submission.model.Submission.SpatialMetadata;
import ca.bc.gov.nrs.fta.submission.model.Submission.TimberLicence;
import ca.bc.gov.nrs.fta.submission.model.Submission.TimberLicenceElimination;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import org.locationtech.jts.geom.Geometry;

/**
 * FTASVC's application checks that need no database write, for schema 9 and 10
 * ({@code validation/mandatory/*} and {@code validation/conditional/*}, run per application by
 * ApplicationValidatorFactory: mandatory first, then conditional). Each finding is a legacy key
 * with its parameters ({@code key:p1,p2}), as the legacy validators returned them, so
 * {@link SubmissionMessages} can word it from FTA_ERROR_REFERENCE.
 *
 * <p>The schema already requires most of these fields; legacy checked them again and so does
 * this. Versions 7 and 8's extra requirements are left out, as those versions are not taken.
 */
public final class ApplicationRules {

  /** Services.xml grossNetAreaTolerance: net may exceed gross by this many hectares. */
  static final double GROSS_NET_AREA_TOLERANCE = 0.1;
  static final double ONE_HECTARE = 1.0;

  /** A finding: the key (with parameters) and the feature it is about, if any. */
  public record Finding(String key, String feature) {}

  /** FTA_SUBMISSION.SQUARED_OFF_CP_GET: whether a file/CP is "squared off". */
  private final BiPredicate<String, String> squaredOff;

  public ApplicationRules(BiPredicate<String, String> squaredOff) {
    this.squaredOff = squaredOff;
  }

  public List<Finding> check(Application app) {
    List<Finding> out = new ArrayList<>();
    switch (app) {
      case HarvestWithCp cp -> {
        mandatory(cp, out);
        spatialMetadata(app, out);
        conditional(cp, out);
        cpGeometry(cp, out);
        cbGeometry(cp, out);
        netVersusGross(cp.cutBlocks(), cp.cpLabel() + " ", out);
      }
      case HarvestNoCp file -> {
        mandatory(file, out);
        spatialMetadata(app, out);
        conditional(file, out);
        netVersusGross(file.cutBlocks(), "Block: ", out);
      }
      case RangeApplication range -> {
        mandatory(range, out);
        spatialMetadata(app, out);
        conditional(range, out);
      }
      case TimberLicence tl -> {
        mandatory(tl, out);
        spatialMetadata(app, out);
      }
      case TimberLicenceElimination tle -> {
        mandatory(tle, out);
        spatialMetadata(app, out);
      }
    }
    return out;
  }

  // ── Mandatory ─────────────────────────────────────────────────────────────

  private static void mandatory(HarvestWithCp a, List<Finding> out) {
    require(a.forestFileId(), "fta.submission.cp.ffid.required", out);
    require(a.description(), "fta.submission.cp.desc.required", out);
    require(a.districtCode(), "fta.submission.cp.geodist.required", out);
    require(a.purpose(), "fta.submission.cp.purp.required", out);
    require(a.cuttingPermitId(), "fta.submission.cp.cpid.required", out);
    a.cutBlocks().forEach(cb -> mandatory(cb, out));
  }

  private static void mandatory(HarvestNoCp a, List<Finding> out) {
    require(a.description(), "fta.submission.file.desc.required", out);
    require(a.districtCode(), "fta.submission.file.geodist.required", out);
    require(a.managementUnitType(), "fta.submission.file.mut.required", out);
    require(a.purpose(), "fta.submission.file.purp.required", out);
    a.cutBlocks().forEach(cb -> mandatory(cb, out));
  }

  private static void mandatory(CutBlock cb, List<Finding> out) {
    String label = cb.label();
    if (blank(cb.cutBlockId())) {
      out.add(new Finding("fta.submission.cb.cbid.required:" + label, label));
    }
    if (blank(cb.purpose())) {
      out.add(new Finding("fta.submission.cb.purp.required:" + label, label));
    }
    if (cb.plannedNetArea() == null) {
      out.add(new Finding("fta.submission.cb.pna.required:" + label, label));
    }
    if (cb.plannedHarvestDate() == null) {
      out.add(new Finding("fta.submission.cb.phd.required:" + label, label));
    }
  }

  private static void mandatory(RangeApplication a, List<Finding> out) {
    require(a.description(), "fta.submission.range.desc.required", out);
    require(a.districtCode(), "fta.submission.range.geodist.required", out);
    require(a.purpose(), "fta.submission.range.purp.required", out);
    for (MapBlock b : a.mapBlocks()) {
      String label = b.label();
      if (blank(b.mapBlockId())) {
        out.add(new Finding("fta.submission.rmb.tb.required:" + label, label));
      }
      if (blank(b.purpose())) {
        out.add(new Finding("fta.submission.rmb.purp.required:" + label, label));
      }
      if (empty(b.geometry())) {
        out.add(new Finding("fta.submission.rmb.geom.required:" + label, label));
      }
    }
  }

  private static void mandatory(TimberLicence a, List<Finding> out) {
    require(a.forestFileId(), "fta.submission.tl.ffid.required", out);
    require(a.description(), "fta.submission.tl.desc.required", out);
    require(a.districtCode(), "fta.submission.tl.geodist.required", out);
    require(a.purpose(), "fta.submission.tl.purp.required", out);
    for (MapBlock b : a.mapBlocks()) {
      String label = b.label();
      if (blank(b.mapBlockId())) {
        out.add(new Finding("fta.submission.tlblock.mbid.required:" + label, label));
      }
      if (blank(b.purpose())) {
        out.add(new Finding("fta.submission.tlblock.purp.required:" + label, label));
      }
      if (empty(b.geometry())) {
        out.add(new Finding("fta.submission.tlblock.geom.required:" + label, label));
      }
    }
  }

  private static void mandatory(TimberLicenceElimination a, List<Finding> out) {
    require(a.forestFileId(), "fta.submission.tle.ffid.required", out);
    require(a.description(), "fta.submission.tle.desc.required", out);
    require(a.districtCode(), "fta.submission.tle.geodist.required", out);
    for (MapBlock b : a.mapBlocks()) {
      String label = b.label();
      if (blank(b.mapBlockId())) {
        out.add(new Finding("fta.submission.tle.tlblockid.required:" + label, label));
      }
      if (empty(b.geometry())) {
        out.add(new Finding("fta.submission.tle.geom.required:" + label, label));
      }
    }
  }

  /** DBCodeValidator: spatial metadata, where given, needs both codes. */
  private static void spatialMetadata(Application app, List<Finding> out) {
    switch (app) {
      case HarvestWithCp cp -> {
        sm(cp.spatialMetadata(), blank(cp.cuttingPermitId()) ? "Cutting Permit ID Not Supplied "
            : "Cutting Permit " + cp.cuttingPermitId() + " ", out);
        cp.cutBlocks().forEach(cb -> sm(cb.spatialMetadata(), cb.label(), out));
      }
      case HarvestNoCp file -> {
        sm(file.spatialMetadata(), file.isTimberSale() ? "Timber Sale " : "Timber Use ", out);
        file.cutBlocks().forEach(cb -> sm(cb.spatialMetadata(), cb.label(), out));
      }
      case RangeApplication r -> r.mapBlocks().forEach(b -> sm(b.spatialMetadata(), b.label(), out));
      case TimberLicence tl -> tl.mapBlocks().forEach(b -> sm(b.spatialMetadata(), b.label(), out));
      case TimberLicenceElimination tle ->
          tle.mapBlocks().forEach(b -> sm(b.spatialMetadata(), b.label(), out));
    }
  }

  private static void sm(SpatialMetadata sm, String label, List<Finding> out) {
    if (sm == null) {
      return;
    }
    String feature = label.trim();
    if (sm.dataSourceCode() == null) {
      out.add(new Finding("fta.submission.dsc.invalid:" + label, feature));
    }
    if (sm.captureMethodCode() == null) {
      out.add(new Finding("fta.submission.cmc.invalid:" + label, feature));
    }
  }

  // ── Conditional ───────────────────────────────────────────────────────────

  /** CPConditionalValidator. */
  private static void conditional(HarvestWithCp a, List<Finding> out) {
    if (Submission.PURPOSE_NEW.equalsIgnoreCase(a.purpose())) {
      require(a.markingInstrumentCode(), "fta.submission.cp.mic.required", out);
      require(a.markingMethodCode(), "fta.submission.cp.mmc.required", out);
      if (a.deciduousIndicator() == null) {
        out.add(new Finding("fta.submission.cp.di.required", null));
      }
      if (a.catastrophicIndicator() == null) {
        out.add(new Finding("fta.submission.cp.ci.required", null));
      }
      if (a.cruiseBasedIndicator() == null) {
        out.add(new Finding("fta.submission.cp.cbi.required", null));
      }
      if (a.crownGrantedIndicator() == null) {
        out.add(new Finding("fta.submission.cp.cgi.required", null));
      }
    }
    for (CutBlock cb : a.cutBlocks()) {
      String label = a.cpLabel() + " CutBlock ID: " + (cb.cutBlockId() == null ? "" : cb.cutBlockId());
      if (cb.ownedByCuttingPermit() != null && cb.ownedByFile() == null) {
        out.add(new Finding("fta.submission.owned.by.block.check:" + label, cb.label()));
      }
      if (a.isSalvage() && cb.regulationCode() != null) {
        out.add(new Finding("fta.submission.cb.bbr.check:" + label, cb.label()));
      }
    }
  }

  /** NOCPConditionalValidator. */
  private static void conditional(HarvestNoCp a, List<Finding> out) {
    if (Submission.PURPOSE_AMEND.equalsIgnoreCase(a.purpose())) {
      require(a.forestFileId(), "fta.submission.ffid.required.amend", out);
    } else if (Submission.PURPOSE_NEW.equalsIgnoreCase(a.purpose())) {
      require(a.fileType(), "fta.submission.file.filetype.required", out);
      require(a.managementUnitType(), "fta.submission.file.mut.required", out);
    }
    if (!a.isTimberSale() && !blank(a.bctsOffice())
        && List.of("S01", "S02", "B04", "B07").contains(a.fileType())
        && !"RW".equals(a.purposeCode())) {
      out.add(new Finding("fta.submission.file.pc.invalid", null));
    }
  }

  /** RangeConditionalValidator. */
  private static void conditional(RangeApplication a, List<Finding> out) {
    if (Submission.PURPOSE_AMEND.equalsIgnoreCase(a.purpose())) {
      require(a.forestFileId(), "fta.submission.ffid.required.amend", out);
    } else if (Submission.PURPOSE_NEW.equalsIgnoreCase(a.purpose())) {
      require(a.fileType(), "fta.submission.file.filetype.required", out);
    }
    if (List.of("H01", "H02", "H03").contains(a.fileType())
        && a.authorizedHarvestableForage() == null) {
      out.add(new Finding("fta.submission.range.ahf.required", null));
    }
  }

  /**
   * CPGeometryValidator (v9+): a salvage or squared-off CP must carry its geometry. Any other
   * CP's geometry is dropped, as legacy did — FTA builds it from the blocks.
   */
  private void cpGeometry(HarvestWithCp a, List<Finding> out) {
    boolean needs = a.isSalvage() || squaredOff.test(a.forestFileId(), a.cuttingPermitId());
    if (needs && empty(a.geometry())) {
      out.add(new Finding("fta.submission.cp.geom.required", a.cpLabel()));
    }
  }

  /** CBGeometryValidator: a block without geometry needs its gross area, and only small BBR/salvage blocks may omit it. */
  private static void cbGeometry(HarvestWithCp a, List<Finding> out) {
    for (CutBlock cb : a.cutBlocks()) {
      if (!empty(cb.geometry())) {
        continue;
      }
      String label = cb.label();
      if (cb.plannedGrossArea() == null) {
        out.add(new Finding("fta.submission.cb.pga.required:" + label, label));
      } else {
        boolean barkBeetle = "BBR".equals(cb.regulationCode());
        boolean small = cb.plannedGrossArea().doubleValue() <= ONE_HECTARE;
        if (!((barkBeetle || a.isSalvage()) && small)) {
          out.add(new Finding("fta.submission.cb.geom.required:" + label, label));
        }
      }
    }
  }

  /** CutBlockValidator: net area may not exceed gross area plus the tolerance. */
  private static void netVersusGross(List<CutBlock> blocks, String prefix, List<Finding> out) {
    for (CutBlock cb : blocks) {
      if (cb.plannedGrossArea() == null || cb.plannedNetArea() == null) {
        continue;
      }
      if (cb.plannedNetArea().doubleValue()
          > cb.plannedGrossArea().doubleValue() + GROSS_NET_AREA_TOLERANCE) {
        String key = empty(cb.geometry()) ? "fta.submission.cb.pna.less.pga"
            : "fta.submission.cb.pna.less.geom";
        out.add(new Finding(key + ":" + prefix + cb.label() + "," + cb.plannedNetArea().toPlainString()
            + "," + cb.plannedGrossArea().toPlainString(), cb.label()));
      }
    }
  }

  // ── Helpers ───────────────────────────────────────────────────────────────

  private static void require(String value, String key, List<Finding> out) {
    if (blank(value)) {
      out.add(new Finding(key, null));
    }
  }

  private static boolean blank(String s) {
    return s == null || s.isBlank();
  }

  private static boolean empty(Geometry g) {
    return g == null || g.isEmpty();
  }
}
