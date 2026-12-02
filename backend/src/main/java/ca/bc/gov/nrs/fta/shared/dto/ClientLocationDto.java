package ca.bc.gov.nrs.fta.shared.dto;

/**
 * One location of a forest client ({@code CLIENT_LOCATION}), as the location field beside a
 * picked client lists it.
 *
 * @param clientLocnCode the location code, e.g. {@code 00}
 * @param clientLocnName the location's name, often blank
 * @param city           the location's city
 * @param expired        {@code LOCN_EXPIRED_IND = 'Y'}
 */
public record ClientLocationDto(
    String clientLocnCode, String clientLocnName, String city, boolean expired) {}
