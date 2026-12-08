package ca.bc.gov.nrs.fta.apt.service;

import ca.bc.gov.nrs.fta.apt.dto.AptReportParams;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * The nine APT PDF reports, rendered in the backend by {@link AptReportRenderer} from
 * {@code reports/apt/<template>.jrxml}. The template names and parameter names are APT2's
 * (from its {@code ReportService}) and match the templates' declared parameters, APT2's mix
 * of {@code in_rpt_date} and {@code in_report_date} included ({@code AptReportRendererTest}
 * checks this).
 *
 * <p>APT2 dropped APTR018 (merger impacts), APTR055 (licence AAC credits), APTR060 and
 * APTR065 (TSA exceptions); they are not offered here either.
 *
 * <p>Every report also gets {@code user}, added by {@link AptReportService}.
 */
public enum AptReportDefinition {
  APTR011("APTR011_TSA_AAC_Apt_Commits", "APTR011_TSAAAC",
      Param.date("in_rpt_date"), Param.managementUnit("IN_MGMT_UNIT_ID")),
  APTR012("APTR012_RegionAAC_Etc", "APTR012_RegionAACbyPartition",
      Param.date("in_report_date"), Param.orgUnit("IN_ORG_UNIT_NO")),
  APTR013("APTR013_reg_aac_apt_comm_by_tsa", "APTR013_RegionAACbyTSA",
      Param.date("in_report_date"), Param.orgUnit("IN_ORG_UNIT_NO")),
  APTR017("APTR017_AAC_summary_by_tsa", "APTR017_AACbyTSA"),
  APTR021("APTR021_TreeFarmLicenceSummary", "APTR021_TFLsummary", Param.date("in_report_date")),
  APTR032("APTR032_prov_summary", "APTR032_ProvSummary", Param.date("in_rpt_date")),
  APTR033("APTR033_prov_summary_by_reg", "APTR033_ProvSummaryRegion",
      Param.date("in_report_date")),
  APTR041("APTR041_master", "APTR041_LinkagesLicences"),
  APTR043("APTR043_provincial_linkage_aac", "APTR043_ProvLinkageAAC");

  private final String template;
  private final String fileName;
  private final List<Param> params;

  AptReportDefinition(String template, String fileName, Param... params) {
    this.template = template;
    this.fileName = fileName;
    this.params = List.of(params);
  }

  /** The report's template name: {@code reports/apt/<template>.jrxml} on the classpath. */
  public String template() {
    return template;
  }

  /**
   * The name a download of this report takes, without its extension, as legacy named it
   * ({@code APTR017_AACbyTSA}), never the day it was run.
   */
  public String fileName() {
    return fileName;
  }

  /** The names of this report's own parameters, in declaration order. */
  public List<String> paramNames() {
    return params.stream().map(Param::name).toList();
  }

  /** The report for a code such as {@code APTR011} or {@code aptr011}. */
  public static Optional<AptReportDefinition> of(String code) {
    if (code == null) {
      return Optional.empty();
    }
    try {
      return Optional.of(valueOf(code.trim().toUpperCase(Locale.ROOT)));
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }

  /**
   * This report's own parameters, in declaration order, from the request's inputs.
   *
   * @throws ResponseStatusException 400 naming the first input the report needs but lacks,
   *     or when a management unit or region id is not a positive integer (as APT2 checks)
   */
  public Map<String, String> reportParams(AptReportParams in) {
    AptReportParams args = in == null ? new AptReportParams(null, null, null) : in;
    Map<String, String> out = new LinkedHashMap<>();
    for (Param p : params) {
      String value = p.value().apply(args);
      if (value == null || value.isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
            name() + " needs " + p.label() + ".");
      }
      out.put(p.name(), value.trim());
    }
    return out;
  }

  /** One report input: its parameter name, what the user is told it is, and how it is read. */
  private record Param(String name, String label,
      Function<AptReportParams, String> value) {

    static Param date(String name) {
      return new Param(name, "a report date (reportDate)",
          a -> a.reportDate() == null ? null
              : a.reportDate().format(DateTimeFormatter.ISO_LOCAL_DATE));
    }

    static Param managementUnit(String name) {
      return new Param(name, "a management unit (managementUnitId)",
          a -> positive(a.managementUnitId(), AptManagementUnitRules.MANAGEMENT_UNIT_ID_POSITIVE));
    }

    static Param orgUnit(String name) {
      return new Param(name, "a region (orgUnitNo)",
          a -> positive(a.orgUnitNo(), "Organization Unit ID must be a positive integer."));
    }

    /** The id as text; null when absent; 400 when zero or negative. */
    private static String positive(Number id, String message) {
      if (id == null) {
        return null;
      }
      if (id.longValue() < 1) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
      }
      return String.valueOf(id);
    }
  }
}
