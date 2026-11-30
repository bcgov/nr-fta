package ca.bc.gov.nrs.fta.submission;

import static org.assertj.core.api.Assertions.assertThat;

import ca.bc.gov.nrs.fta.submission.model.Submission.CutBlock;
import ca.bc.gov.nrs.fta.submission.model.Submission.HarvestNoCp;
import ca.bc.gov.nrs.fta.submission.model.Submission.HarvestWithCp;
import ca.bc.gov.nrs.fta.submission.model.Submission.MapBlock;
import ca.bc.gov.nrs.fta.submission.model.Submission.RangeApplication;
import ca.bc.gov.nrs.fta.submission.model.Submission.SpatialMetadata;
import ca.bc.gov.nrs.fta.submission.rules.ApplicationRules;
import ca.bc.gov.nrs.fta.submission.rules.ApplicationRules.Finding;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;

@DisplayName("Unit Test | ApplicationRules")
class ApplicationRulesTest {

  private static final GeometryFactory GF = new GeometryFactory();
  private static final Geometry SQUARE = GF.createPolygon(new Coordinate[] {
      new Coordinate(0, 0), new Coordinate(1, 0), new Coordinate(1, 1), new Coordinate(0, 1),
      new Coordinate(0, 0)});

  private final ApplicationRules rules = new ApplicationRules((f, cp) -> false);

  private static CutBlock block(String id, String gross, String net, Geometry g, String reg) {
    return new CutBlock(id, "A", null, reg, null, gross == null ? null : new BigDecimal(gross),
        net == null ? null : new BigDecimal(net), null, LocalDate.of(2027, 6, 1), null, null, null,
        null, null, g, 10);
  }

  private static HarvestWithCp cp(String purpose, String salvage, List<CutBlock> blocks) {
    return new HarvestWithCp(1, "A12345", null, "desc", "DCK", purpose, null, null, "12", null,
        null, null, null, null, null, null, null, null, null, salvage, null, blocks, 5);
  }

  private static List<String> keys(List<Finding> findings) {
    return findings.stream().map(Finding::key).toList();
  }

  @Test
  void aCleanAmendmentPasses() {
    assertThat(rules.check(cp("A", null, List.of(block("1", "10", "10", SQUARE, null))))).isEmpty();
  }

  @Test
  void aNewCuttingPermitNeedsItsMarkingAndIndicators() {
    assertThat(keys(rules.check(cp("N", null, List.of(block("1", "10", "10", SQUARE, null))))))
        .containsExactly("fta.submission.cp.mic.required", "fta.submission.cp.mmc.required",
            "fta.submission.cp.di.required", "fta.submission.cp.ci.required",
            "fta.submission.cp.cbi.required", "fta.submission.cp.cgi.required");
  }

  @Test
  void netAreaMayExceedGrossOnlyByTheTolerance() {
    assertThat(rules.check(cp("A", null, List.of(block("1", "10", "10.1", SQUARE, null)))))
        .isEmpty();
    assertThat(keys(rules.check(cp("A", null, List.of(block("1", "10", "10.2", SQUARE, null))))))
        .containsExactly("fta.submission.cb.pna.less.geom:CP: 12 Cut Block ID 1,10.2,10");
  }

  @Test
  void aBlockWithoutGeometryNeedsGrossAreaAndMustBeSmallSalvageOrBarkBeetle() {
    assertThat(keys(rules.check(cp("A", null, List.of(block("1", null, "1", null, null))))))
        .containsExactly("fta.submission.cb.pga.required:Cut Block ID 1");
    assertThat(keys(rules.check(cp("A", null, List.of(block("1", "5", "1", null, null))))))
        .containsExactly("fta.submission.cb.geom.required:Cut Block ID 1");
    assertThat(rules.check(cp("A", null, List.of(block("1", "0.8", "0.5", null, "BBR")))))
        .isEmpty();
  }

  @Test
  void aSalvagePermitNeedsItsGeometryAndNoBlockRegulationCode() {
    assertThat(keys(rules.check(cp("A", "SSS", List.of(block("1", "0.5", "0.5", null, "BBR"))))))
        .containsExactly("fta.submission.cb.bbr.check:CP: 12 CutBlock ID: 1",
            "fta.submission.cp.geom.required");
  }

  @Test
  void aSquaredOffPermitNeedsItsGeometry() {
    ApplicationRules squared = new ApplicationRules((f, c) -> "A12345".equals(f) && "12".equals(c));
    assertThat(keys(squared.check(cp("A", null, List.of(block("1", "1", "1", SQUARE, null))))))
        .containsExactly("fta.submission.cp.geom.required");
  }

  @Test
  void spatialMetadataNeedsBothCodes() {
    CutBlock b = new CutBlock("1", "A", null, null, null, new BigDecimal("1"), new BigDecimal("1"),
        null, LocalDate.of(2027, 1, 1), null, null, null, null,
        new SpatialMetadata(null, "GPS", null, null), SQUARE, 1);
    assertThat(keys(rules.check(cp("A", null, List.of(b)))))
        .containsExactly("fta.submission.dsc.invalid:Cut Block ID 1");
  }

  @Test
  void aTimberUseAmendmentNeedsItsFileId() {
    HarvestNoCp file = new HarvestNoCp(1, null, "S01", "desc", "DCK", "T", null, "A", null, null,
        null, null, null, null, "EX", null, null, null, "TCC", null, null, List.of(), 3);
    assertThat(keys(rules.check(file)))
        .containsExactly("fta.submission.ffid.required.amend", "fta.submission.file.pc.invalid");
  }

  @Test
  void aHayCuttingRangeFileNeedsItsForage() {
    RangeApplication range = new RangeApplication(1, null, "H01", "desc", "DCK", "N", null, null,
        null, null, List.of(new MapBlock("1", "N", null, null, SQUARE, 4)), 2);
    assertThat(keys(rules.check(range))).containsExactly("fta.submission.range.ahf.required");
  }
}
