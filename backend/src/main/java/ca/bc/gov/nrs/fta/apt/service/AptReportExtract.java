package ca.bc.gov.nrs.fta.apt.service;

import java.util.Locale;
import java.util.Optional;

/**
 * APT's two CSV data extracts, APT2's {@code APTR013_CSV_EXTRACT} and
 * {@code APTR041_CSV_EXTRACT} functions ported to SQL ({@link AptReportExtractSql}). The
 * download is named as APT2 named it ({@code TSA_Apportionment_Data_APTR013.csv}), without the
 * day. (APT2 dropped APTR065's TSA exception extract.)
 */
public enum AptReportExtract {
  APTR013("TSA_Apportionment_Data_APTR013"),
  APTR041("Linkages_and_Licences_Data_APTR041");

  private final String fileName;

  AptReportExtract(String fileName) {
    this.fileName = fileName;
  }

  /** The download's name without {@code .csv}. */
  public String fileName() {
    return fileName;
  }

  /** The extract for a code such as {@code APTR041} or {@code aptr041}. */
  public static Optional<AptReportExtract> of(String code) {
    if (code == null) {
      return Optional.empty();
    }
    try {
      return Optional.of(valueOf(code.trim().toUpperCase(Locale.ROOT)));
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }
}
