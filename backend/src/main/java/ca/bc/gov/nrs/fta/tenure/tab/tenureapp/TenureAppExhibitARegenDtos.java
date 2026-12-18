package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import ca.bc.gov.nrs.fta.shared.dto.CodeOptionDto;
import java.util.List;

/** Shapes of Regenerate Exhibit A (legacy FTA306). */
public final class TenureAppExhibitARegenDtos {

  private TenureAppExhibitARegenDtos() {}

  /** FTA306's defaults (FtaConstants): ANSI A, portrait, 1:20000. */
  static final String DEFAULT_MAP_SIZE = "A";

  static final String DEFAULT_ORIENTATION = "P";

  static final String DEFAULT_SCALE = "20000";

  /**
   * {@code GET .../exhibit-a/regenerate}: the popup's lists (IMAGE_MAP_SIZE_CODE,
   * IMAGE_ORIENTATION_CODE, IMAGE_SCALE_SIZE_CODE, "code - description") and its defaults.
   */
  public record TenureAppExhibitARegenOptions(
      List<CodeOptionDto> mapSizes,
      List<CodeOptionDto> orientations,
      List<CodeOptionDto> scales,
      String defaultMapSize,
      String defaultOrientation,
      String defaultScale) {}

  /** {@code POST .../exhibit-a/regenerate}: the three choices, as codes. */
  public record TenureAppExhibitARegenRequest(String mapSize, String orientation, String scale) {}
}
