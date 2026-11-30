package ca.bc.gov.nrs.fta.user;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

/**
 * Turns the user ids FTA's records hold ({@code IDIR\JSMITH}, or a bare {@code JSMITH}) into
 * display names through nr-user-lookup-api — FSP's batch resolver, IDIR only — and searches
 * IDIR by id or name for a screen that picks a user (Manage Zone's contact).
 *
 * <p>Best-effort: an id that can't be resolved (not found, lookup unconfigured, upstream error)
 * is left out of the result and the screen keeps showing the id. Names are cached in memory —
 * a found name for {@code fta.user-lookup.cache-ttl} (default 12h), a miss for a minute — since
 * the same few clerks appear on every screen and each lookup is a network call.
 */
@Service
public class UserDirectoryService {

  private static final Logger LOG = LoggerFactory.getLogger(UserDirectoryService.class);

  /** The most ids one request resolves; the rest are left for the screen to show as ids. */
  static final int MAX_IDS = 100;

  private static final Duration MISS_TTL = Duration.ofMinutes(1);

  private final UserLookupClient client;
  private final Duration ttl;
  private final Clock clock;
  private final Map<String, Entry> cache = new ConcurrentHashMap<>();

  @Autowired
  public UserDirectoryService(
      UserLookupClient client, @Value("${fta.user-lookup.cache-ttl:PT12H}") Duration ttl) {
    this(client, ttl, Clock.systemUTC());
  }

  UserDirectoryService(UserLookupClient client, Duration ttl, Clock clock) {
    this.client = client;
    this.ttl = ttl;
    this.clock = clock;
  }

  /**
   * Display names for the given ids, keyed by each id exactly as sent. Ids that can't be
   * resolved are absent.
   */
  public Map<String, String> resolveDisplayNames(Collection<String> userIds) {
    Map<String, String> out = new LinkedHashMap<>();
    if (userIds == null || !client.isConfigured()) {
      return out;
    }
    int looked = 0;
    for (String raw : userIds) {
      if (raw == null || out.containsKey(raw) || looked++ >= MAX_IDS) {
        continue;
      }
      resolve(raw).ifPresent(name -> out.put(raw, name));
    }
    return out;
  }

  private Optional<String> resolve(String raw) {
    String bare = bareIdir(raw);
    if (bare == null) {
      return Optional.empty();
    }
    Instant now = clock.instant();
    Entry hit = cache.get(bare);
    if (hit != null && now.isBefore(hit.expires())) {
      return Optional.ofNullable(hit.name());
    }
    try {
      Optional<String> name = client.getIdirDetail(bare)
          .map(u -> displayName(u.firstName(), u.lastName()))
          .filter(StringUtils::hasText);
      if (name.isEmpty()) {
        LOG.debug("user-lookup: no IDIR account found for {}", raw);
      }
      cache.put(bare, new Entry(name.orElse(null), now.plus(name.isPresent() ? ttl : MISS_TTL)));
      return name;
    } catch (RuntimeException ex) {
      // Not cached, so the next screen retries. WARN, as this is a broken lookup (bad
      // credentials, service down) rather than an unknown user, and the screen only shows ids.
      LOG.warn("user-lookup failed for {}: {}", raw, ex.getMessage());
      return Optional.empty();
    }
  }

  /** The most search results returned; the rest are counted in {@code total}. */
  static final int MAX_SEARCH_RESULTS = 50;

  static final String SEARCH_TOO_SHORT =
      "Enter at least 2 characters in one of the fields to search.";
  static final String LOOKUP_UNAVAILABLE = "The IDIR directory is not available.";

  /**
   * IDIR users matching the user id, first name and last name given (each a prefix; blank ones
   * ignored), sorted by name, at most {@link #MAX_SEARCH_RESULTS}.
   *
   * @throws ResponseStatusException 400 unless one field has 2 or more characters; 503 if the
   *     lookup is not configured or fails
   */
  public UserSearchResult search(String userId, String firstName, String lastName) {
    int longest = Stream.of(userId, firstName, lastName)
        .mapToInt(v -> v == null ? 0 : v.trim().length())
        .max()
        .orElse(0);
    if (longest < 2) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, SEARCH_TOO_SHORT);
    }
    if (!client.isConfigured()) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, LOOKUP_UNAVAILABLE);
    }
    List<UserSummary> all;
    try {
      all = client.searchIdir(bareIdir(userId), firstName, lastName).stream()
          .filter(u -> u != null && StringUtils.hasText(u.userId()))
          .map(u -> new UserSummary(
              u.userId().trim().toUpperCase(Locale.ROOT),
              displayName(u.firstName(), u.lastName()),
              u.email() == null ? null : u.email().trim()))
          .sorted(Comparator.comparing(
                  (UserSummary u) -> u.displayName().toUpperCase(Locale.ROOT))
              .thenComparing(UserSummary::userId))
          .toList();
    } catch (RuntimeException ex) {
      LOG.warn("user-lookup search failed: {}", ex.getMessage());
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, LOOKUP_UNAVAILABLE);
    }
    return new UserSearchResult(
        all.size() > MAX_SEARCH_RESULTS ? all.subList(0, MAX_SEARCH_RESULTS) : all, all.size());
  }

  /** One IDIR user found: the bare, upper-cased id, the name, the e-mail address. */
  public record UserSummary(String userId, String displayName, String email) {}

  /** A page of users found, and how many matched in all. */
  public record UserSearchResult(List<UserSummary> results, int total) {}

  /**
   * The bare, upper-cased IDIR name: {@code IDIR\jsmith} and {@code jsmith} give
   * {@code JSMITH}. Null for an id in another directory, or a blank one.
   */
  static String bareIdir(String raw) {
    if (!StringUtils.hasText(raw)) {
      return null;
    }
    String id = raw.trim();
    int slash = id.indexOf('\\');
    if (slash >= 0) {
      if (!"IDIR".equalsIgnoreCase(id.substring(0, slash).trim())) {
        return null;
      }
      id = id.substring(slash + 1).trim();
    }
    return id.isEmpty() ? null : id.toUpperCase(Locale.ROOT);
  }

  static String displayName(String firstName, String lastName) {
    String first = firstName == null ? "" : firstName.trim();
    String last = lastName == null ? "" : lastName.trim();
    return (first + " " + last).trim();
  }

  private record Entry(String name, Instant expires) {}
}
