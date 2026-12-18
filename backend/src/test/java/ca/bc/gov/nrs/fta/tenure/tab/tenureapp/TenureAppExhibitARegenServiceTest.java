package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ca.bc.gov.nrs.fta.integration.IntegrationException;
import ca.bc.gov.nrs.fta.integration.IntegrationNotConfiguredException;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.TenureAppExhibitAUploadResult;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentsDao.Target;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppExhibitARegenDtos.TenureAppExhibitARegenRequest;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAComposer.NotDrawableException;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitADao;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitADao.ImageInfo;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitALoader;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAMapClient;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Application;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Feature;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Header;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Kind;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitARenderer;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitARenderer.RenderedPage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.io.WKTReader;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;

/** Legacy FTA306's request and the render agent's work, with the database and map mocked. */
class TenureAppExhibitARegenServiceTest {

  private static final String FILE = "RAN1";
  private static final long APP = 7L;
  private static final String USER = "IDIR\\JSMITH";
  private static final TenureAppExhibitARegenRequest DEFAULTS =
      new TenureAppExhibitARegenRequest("A", "P", "20000");

  private TenureAppDocumentsDao documents;
  private ExhibitADao dao;
  private ExhibitALoader loader;
  private ExhibitARenderer renderer;
  private ExhibitAMapClient map;
  private final List<Runnable> queued = new ArrayList<>();
  private Executor executor = queued::add;
  private TenureAppExhibitARegenService service;
  private Application app;

  @BeforeEach
  void setUp() throws Exception {
    documents = mock(TenureAppDocumentsDao.class);
    dao = mock(ExhibitADao.class);
    loader = mock(ExhibitALoader.class);
    renderer = mock(ExhibitARenderer.class);
    map = mock(ExhibitAMapClient.class);
    PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
    when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    service = new TenureAppExhibitARegenService(
        documents, dao, loader, renderer, map, tm, r -> executor.execute(r));
    when(documents.target(FILE, APP))
        .thenReturn(Optional.of(new Target("INB", false, "DIS", "1", "1")));
    when(documents.findConflict(APP)).thenReturn("N");

    Header h = new Header("TEST", "TEST", "TEST", "TEST", "TEST", "TEST", "TEST", "TEST",
        "TEST", "10", "NAD83", "FTA", "Dec 16, 2026", 10);
    Feature f = new Feature(11, "RT", FILE, null, null, null, "1", "0", "1",
        new WKTReader().read("POLYGON((1399200 643600, 1399300 644700, 1400200 645000,"
            + " 1399200 643600))"), h);
    app = new Application(APP, "RNG", FILE, "E01", 999, Kind.RANGE, h, List.of(f));
    when(loader.load(APP)).thenReturn(app);
    when(loader.comments(app)).thenReturn(List.of());
  }

  private static RenderedPage page(Long mapFeatureId) {
    return new RenderedPage(mapFeatureId, new byte[] {'%'},
        new ImageInfo("A", "P", 3.403, 10000, 1590, 1172));
  }

  private int status(Runnable call) {
    try {
      call.run();
    } catch (ResponseStatusException e) {
      return e.getStatusCode().value();
    }
    return 200;
  }

  @Test
  void theRequestSetsTheFlagAndAnswersLegacysMessage() {
    TenureAppExhibitAUploadResult r = service.regenerate(FILE, APP, DEFAULTS, USER);

    assertThat(r.message()).isEqualTo(
        "Exhibit A for tenure application id 7 will be regenerated. This may take several"
            + " minutes.");
    verify(dao).setRegenInProgress(APP, USER);
    assertThat(queued).hasSize(1);
  }

  @Test
  void theRenderStoresTheExhibitAThenTheFeaturesThenFinishes() {
    when(renderer.render(any(), eq(999L), any())).thenReturn(List.of(page(null), page(11L)));
    service.regenerate(FILE, APP, DEFAULTS, USER);
    queued.get(0).run();

    InOrder order = inOrder(dao);
    order.verify(dao).setRegenInProgress(APP, USER);
    order.verify(dao).storeExhibitA(eq(APP), any(), any(), eq(USER));
    order.verify(dao).storeFeature(eq(11L), any(), any(), eq(USER));
    order.verify(dao).finish(APP, USER);
    verify(dao, never()).setGenerationComplete(anyLong());
  }

  @Test
  void aFailedRenderClearsTheFlag() {
    when(renderer.render(any(), anyLong(), any()))
        .thenThrow(new IntegrationException("The Exhibit A map service returned no image."));
    service.regenerate(FILE, APP, DEFAULTS, USER);
    queued.get(0).run();

    verify(dao).setGenerationComplete(APP);
    verify(dao, never()).storeExhibitA(anyLong(), any(), any(), anyString());
    verify(dao, never()).finish(anyLong(), anyString());
  }

  @Test
  void aFailedStoreClearsTheFlag() {
    when(renderer.render(any(), anyLong(), any())).thenReturn(List.of(page(null)));
    doThrow(new IllegalStateException("TENURE_APPLICATION_IMG_UPD failed"))
        .when(dao).storeExhibitA(anyLong(), any(), any(), anyString());
    service.regenerate(FILE, APP, DEFAULTS, USER);
    queued.get(0).run();

    verify(dao).setGenerationComplete(APP);
  }

  @Test
  void aFullQueueClearsTheFlagAndSaysSo() {
    executor = r -> {
      throw new RejectedExecutionException("full");
    };
    assertThat(status(() -> service.regenerate(FILE, APP, DEFAULTS, USER))).isEqualTo(503);
    verify(dao).setGenerationComplete(APP);
  }

  @Test
  void notConfiguredIs503BeforeAnythingIsSet() {
    doThrow(new IntegrationNotConfiguredException("Exhibit A map rendering is not configured"))
        .when(map).requireConfigured();

    assertThatThrownBy(() -> service.regenerate(FILE, APP, DEFAULTS, USER))
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
          assertThat(e.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
          assertThat(e.getReason()).contains("not configured");
        });
    verify(dao, never()).setRegenInProgress(anyLong(), anyString());
    assertThat(queued).isEmpty();
  }

  @Test
  void legacysChecksRefuseBeforeTheFlagIsSet() {
    when(documents.target(FILE, 8L)).thenReturn(Optional.empty());
    assertThat(status(() -> service.regenerate(FILE, 8L, DEFAULTS, USER))).isEqualTo(404);

    when(documents.target(FILE, APP))
        .thenReturn(Optional.of(new Target("REJ", false, "DIS", "1", "1")));
    assertThat(status(() -> service.regenerate(FILE, APP, DEFAULTS, USER))).isEqualTo(409);

    when(documents.target(FILE, APP))
        .thenReturn(Optional.of(new Target("INB", true, "DIS", "1", "1")));
    assertThat(status(() -> service.regenerate(FILE, APP, DEFAULTS, USER))).isEqualTo(409);

    when(documents.target(FILE, APP))
        .thenReturn(Optional.of(new Target("INB", false, "SRM", "1", "1")));
    assertThatThrownBy(() -> service.regenerate(FILE, APP, DEFAULTS, USER))
        .hasMessageContaining(TenureAppRules.UPLOAD_NOT_ALLOWED);

    when(documents.target(FILE, APP))
        .thenReturn(Optional.of(new Target("INB", false, "DIS", "1", "1")));
    when(documents.findConflict(APP)).thenReturn("Y");
    assertThatThrownBy(() -> service.regenerate(FILE, APP, DEFAULTS, USER))
        .hasMessageContaining(TenureAppRules.UPLOAD_NOT_ALLOWED_CONFLICTS);

    when(documents.findConflict(APP)).thenReturn("W");
    assertThat(status(() -> service.regenerate(FILE, APP,
        new TenureAppExhibitARegenRequest("A", "P", null), USER))).isEqualTo(400);

    verify(dao, never()).setRegenInProgress(anyLong(), anyString());
  }

  @Test
  void anUndrawableApplicationIsRefusedAtOnce() {
    when(loader.load(APP)).thenThrow(new NotDrawableException(
        "Record is missing required spatial information."));

    assertThatThrownBy(() -> service.regenerate(FILE, APP, DEFAULTS, USER))
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
          assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
          assertThat(e.getReason()).isEqualTo("Record is missing required spatial information.");
        });
    verify(dao, never()).setRegenInProgress(anyLong(), anyString());
  }

  @Test
  void theOptionsAreTheCodeListsAndLegacysDefaults() {
    when(dao.codes(anyString())).thenReturn(List.of());
    var o = service.options(FILE, APP);
    assertThat(o.defaultMapSize()).isEqualTo("A");
    assertThat(o.defaultOrientation()).isEqualTo("P");
    assertThat(o.defaultScale()).isEqualTo("20000");
    verify(dao).codes("image_map_size_code");
    verify(dao).codes("image_orientation_code");
    verify(dao).codes("image_scale_size_code");
    verifyNoInteractions(map);
  }
}
