package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import ca.bc.gov.nrs.fta.integration.IntegrationNotConfiguredException;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.TenureAppExhibitAUploadResult;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentsDao.Target;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppExhibitARegenDtos.TenureAppExhibitARegenOptions;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppExhibitARegenDtos.TenureAppExhibitARegenRequest;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAComposer;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAComposer.NotDrawableException;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitADao;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitALoader;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAMapClient;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Application;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Comment;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAPage;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitARenderer;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitARenderer.RenderedPage;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/**
 * Regenerate Exhibit A — legacy FTA306 (Fta306RegenExhibitAAction → Fta950xTenAppAction
 * .handleRegenerate → RenderAgentMessageSender) and the FTASVC render agent it queued for.
 *
 * <p>The request is checked as FTA306 checked it (state, the three choices,
 * ExAClearanceAllowedValidator, FindConflictsValidator, then the application read and its
 * geometry checked — "Record is missing required spatial information."), the in-progress flag is
 * set ({@code SET_IMAGE_REGEN_IN_PROGRESS}, which disables Upload and Regenerate), and the answer
 * is legacy's "will be regenerated. This may take several minutes."
 *
 * <p>The rendering then runs in the background, as the render agent did off its JMS queue: each
 * page's map from the ArcGIS print service, the PDFs built, then — in one transaction — the
 * Exhibit A and the feature PDFs stored and the render agent's closing calls made. Any failure
 * clears the flag ({@code SET_IMAGE_GENERATION_COMPLETE}) and is logged; legacy left it set.
 */
@Service
public class TenureAppExhibitARegenService {

  private static final Logger LOG = LoggerFactory.getLogger(TenureAppExhibitARegenService.class);

  private final TenureAppDocumentsDao documents;
  private final ExhibitADao dao;
  private final ExhibitALoader loader;
  private final ExhibitARenderer renderer;
  private final ExhibitAMapClient map;
  private final TransactionTemplate tx;
  private final Executor executor;

  @Autowired
  public TenureAppExhibitARegenService(
      TenureAppDocumentsDao documents,
      ExhibitADao dao,
      ExhibitALoader loader,
      ExhibitARenderer renderer,
      ExhibitAMapClient map,
      PlatformTransactionManager transactionManager) {
    this(documents, dao, loader, renderer, map, transactionManager, defaultExecutor());
  }

  TenureAppExhibitARegenService(
      TenureAppDocumentsDao documents,
      ExhibitADao dao,
      ExhibitALoader loader,
      ExhibitARenderer renderer,
      ExhibitAMapClient map,
      PlatformTransactionManager transactionManager,
      Executor executor) {
    this.documents = documents;
    this.dao = dao;
    this.loader = loader;
    this.renderer = renderer;
    this.map = map;
    this.tx = new TransactionTemplate(transactionManager);
    this.executor = executor;
  }

  /** Two renders at a time per pod, the rest queued. */
  private static Executor defaultExecutor() {
    ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 2, 60, TimeUnit.SECONDS,
        new LinkedBlockingQueue<>(50), r -> {
          Thread t = new Thread(r, "fta-exhibit-a-regen");
          t.setDaemon(true);
          return t;
        });
    pool.allowCoreThreadTimeOut(true);
    return pool;
  }

  /** The popup's lists and defaults. */
  public TenureAppExhibitARegenOptions options(String forestFileId, long tenureAppId) {
    target(forestFileId, tenureAppId);
    return new TenureAppExhibitARegenOptions(
        dao.codes("image_map_size_code"),
        dao.codes("image_orientation_code"),
        dao.codes("image_scale_size_code"),
        TenureAppExhibitARegenDtos.DEFAULT_MAP_SIZE,
        TenureAppExhibitARegenDtos.DEFAULT_ORIENTATION,
        TenureAppExhibitARegenDtos.DEFAULT_SCALE);
  }

  /**
   * Requests the regeneration.
   *
   * @throws ResponseStatusException 404 if the application is not on the file; 409 if it is
   *     rejected or already being regenerated; 400 on a failed check; 503 when map rendering is
   *     not configured or the queue is full
   */
  public TenureAppExhibitAUploadResult regenerate(
      String forestFileId, long tenureAppId, TenureAppExhibitARegenRequest request,
      String userId) {
    Target t = target(forestFileId, tenureAppId);
    if (!TenureAppRules.canRegenerateExhibitA(t.stateCode(), t.regenInProgress())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT,
          TenureAppRules.regenerateBlockedReason(t.stateCode(), t.regenInProgress()));
    }
    String size = request == null ? null : request.mapSize();
    String orientation = request == null ? null : request.orientation();
    String scale = request == null ? null : request.scale();
    String error = TenureAppRules.validateExhibitARegen(size, orientation, scale);
    if (error != null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, error);
    }
    if (!TenureAppRules.clearanceAllowsUpload(t.assignedTo())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, TenureAppRules.UPLOAD_NOT_ALLOWED);
    }
    if (!TenureAppRules.conflictsAllowUpload(documents.findConflict(tenureAppId))) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, TenureAppRules.UPLOAD_NOT_ALLOWED_CONFLICTS);
    }
    try {
      map.requireConfigured();
    } catch (IntegrationNotConfiguredException e) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage(), e);
    }
    ExhibitAPage.Fit fit = new ExhibitAPage.Fit(
        ExhibitAPage.of(size, orientation), Integer.parseInt(scale.trim()));
    Application app;
    try {
      app = loader.load(tenureAppId);
    } catch (NotDrawableException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
    }

    tx.executeWithoutResult(status -> dao.setRegenInProgress(tenureAppId, userId));
    try {
      executor.execute(() -> render(app, fit, userId));
    } catch (RejectedExecutionException e) {
      clearFlag(tenureAppId);
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
          "Too many Exhibit As are being regenerated. Please try again in a few minutes.", e);
    }
    return new TenureAppExhibitAUploadResult(
        tenureAppId, TenureAppRules.exhibitARegenRequested(tenureAppId));
  }

  /** The render agent's work; on any failure the flag is cleared. */
  void render(Application app, ExhibitAPage.Fit fit, String userId) {
    long id = app.tenureAppId();
    try {
      LOG.info("Exhibit A regeneration of application {} started ({} {} 1:{}), for {}", id,
          fit.page().sizeCode(), fit.page().orientationCode(), fit.scale(), userId);
      List<Comment> comments = loader.comments(app);
      List<RenderedPage> pages = renderer.render(
          ExhibitAComposer.compose(app, fit), app.submissionId(), comments);
      tx.executeWithoutResult(status -> {
        for (RenderedPage p : pages) {
          if (p.mapFeatureId() == null) {
            dao.storeExhibitA(id, p.pdf(), p.info(), userId);
          } else {
            dao.storeFeature(p.mapFeatureId(), p.pdf(), p.info(), userId);
          }
        }
        dao.finish(id, userId);
      });
      LOG.info("Exhibit A regeneration of application {} done: {} page(s) stored", id,
          pages.size());
    } catch (RuntimeException | Error e) {
      LOG.error("Exhibit A regeneration of application {} failed: {}", id, e.getMessage(), e);
      clearFlag(id);
    }
  }

  private void clearFlag(long tenureAppId) {
    try {
      tx.executeWithoutResult(status -> dao.setGenerationComplete(tenureAppId));
    } catch (RuntimeException e) {
      LOG.error("The regeneration flag of application {} could not be cleared: {}", tenureAppId,
          e.getMessage(), e);
    }
  }

  private Target target(String forestFileId, long tenureAppId) {
    return documents.target(forestFileId, tenureAppId)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Tenure application " + tenureAppId + " is not on this file."));
  }
}
