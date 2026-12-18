package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAComposer.NotDrawableException;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitADao.AppRow;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitADao.FeatureRow;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitADao.Info;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Application;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Comment;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Feature;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Header;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Kind;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.locationtech.jts.geom.Geometry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Builds the application to draw from the database, as legacy FTA's TenureApplicationFactory,
 * TenureApplicationMapFeatureFactory and ExhibitAHeaderGenerator did when FTA306 queued the
 * request.
 *
 * <p>The header's TSA is the application's pulpwood agreement: ExhibitAHeaderGenerator set
 * {@code tsa} from {@code getPulpwoodAgreement()}, and printed Exhibit As have always shown it so.
 */
@Component
public class ExhibitALoader {

  /** NoTenureException (fta.web.error.noTenure). */
  public static final String NO_TENURE = "There is no tenure associated with this record.";

  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US);
  private static final ZoneId PACIFIC = ZoneId.of("America/Vancouver");

  private final ExhibitADao dao;
  private final Clock clock;

  @Autowired
  public ExhibitALoader(ExhibitADao dao) {
    this(dao, Clock.system(PACIFIC));
  }

  ExhibitALoader(ExhibitADao dao, Clock clock) {
    this.dao = dao;
    this.clock = clock;
  }

  /**
   * The application with its header and features, grouped and checked.
   *
   * @throws NotDrawableException with the message for the user
   */
  public Application load(long tenureAppId) {
    AppRow ta = dao.app(tenureAppId).orElseThrow(() -> new NotDrawableException(NO_TENURE));
    Info info = dao.info(tenureAppId).orElseThrow(() -> new NotDrawableException(NO_TENURE));
    Kind kind = ExhibitAComposer.kind(ta.typeCode(), info.fileTypeCode());
    String date = LocalDate.now(clock).format(DATE);

    Header header = new Header(
        ExhibitALabels.applicationMapOf(ta.typeCode(), ta.forestFileId(), ta.cuttingPermitId(),
            info.fileTypeCode(), info.amendmentId()),
        info.forestRegion(),
        info.forestDistrict(),
        ta.pulpwoodAgreement(),
        ta.landDistrict(),
        ta.pulpwoodAgreement(),
        info.mgmtUnitTypeDescr(),
        info.mgmtUnitId(),
        ta.bcgsMapsheetNo(),
        utm(ta.utmZone()),
        "NAD83",
        "FTA",
        date,
        info.areaOrLength());

    List<Feature> features = new ArrayList<>();
    for (FeatureRow r : dao.features(tenureAppId)) {
      Geometry g = dao.geometry(r.mapFeatureId());
      String name = switch (r.featureTypeCode() == null ? "" : r.featureTypeCode()) {
        case "CS" -> dao.communicationSiteName(r.forestFileId(), r.amendmentId());
        case "RPP" -> dao.realPropertyProject(r.forestFileId(), r.amendmentId());
        default -> null;
      };
      Header fh = new Header(
          ExhibitALabels.featureMapOf(r.featureTypeCode(), r.forestFileId(), r.cuttingPermitId(),
              r.cutBlockId(), r.amendmentId()),
          info.forestRegion(),
          info.forestDistrict(),
          r.pulpwoodAgreement(),
          r.landDistrict(),
          r.pulpwoodAgreement(),
          info.mgmtUnitTypeDescr(),
          info.mgmtUnitId(),
          r.bcgsMapsheetNo(),
          utm(r.utmZone()),
          "NAD83",
          "FTA",
          date,
          ExhibitAComposer.linear(g) ? r.objectLength() : r.objectArea());
      features.add(new Feature(r.mapFeatureId(), r.featureTypeCode(), r.forestFileId(),
          r.cuttingPermitId(), r.cutBlockId(), r.permitBlockId(), r.mapBlockId(),
          r.amendmentId(),
          ExhibitALabels.featureLabel(r.featureTypeCode(), r.cutBlockId(), r.mapBlockId(), name),
          g, fh));
    }
    Application app = new Application(tenureAppId, ta.typeCode(), ta.forestFileId(),
        info.fileTypeCode(), ta.submissionId(), kind, header, List.copyOf(features));
    ExhibitAComposer.check(app);
    return app;
  }

  /**
   * The adjudication comments for the Exhibit A's second page, each with its feature's business
   * identifier (legacy RenderAgent).
   */
  public List<Comment> comments(Application app) {
    Map<Long, Feature> byId = app.features().stream()
        .collect(Collectors.toMap(Feature::mapFeatureId, Function.identity(), (a, b) -> a));
    return dao.comments(app.tenureAppId(), app.submissionId()).stream()
        .map(c -> {
          Feature f = byId.get(c.mapFeatureId());
          return new Comment(
              c.overlapDescription(),
              f == null ? null
                  : ExhibitALabels.businessIdentifier(app.typeCode(), app.forestFileId(), f),
              c.featureCommentTypeCode(),
              c.additionalActionShortCmt());
        })
        .toList();
  }

  /** Legacy's {@code String.valueOf(int)}: a missing zone read as 0. */
  private static String utm(Integer zone) {
    return String.valueOf(zone == null ? 0 : zone);
  }
}
