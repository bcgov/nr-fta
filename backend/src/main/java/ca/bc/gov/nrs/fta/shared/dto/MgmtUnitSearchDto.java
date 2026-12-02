package ca.bc.gov.nrs.fta.shared.dto;

import java.time.LocalDate;

/**
 * A management unit in the Management Unit Search results: legacy SIL004's row
 * ({@code SIL_004_MGMT_SRCH.GET_LIST}).
 *
 * @param mgmtUnitTypeCode the unit's type code, e.g. {@code T}
 * @param mgmtUnitTypeDesc the type as legacy shows it, "code - description"
 * @param mgmtUnitId       the unit's id within its type, e.g. {@code 01}
 * @param description      the unit's name
 * @param expiryDate       when the unit expires (or expired); legacy showed no date, so this
 *                         tells an expired unit from a current one
 */
public record MgmtUnitSearchDto(
    String mgmtUnitTypeCode,
    String mgmtUnitTypeDesc,
    String mgmtUnitId,
    String description,
    LocalDate expiryDate) {}
