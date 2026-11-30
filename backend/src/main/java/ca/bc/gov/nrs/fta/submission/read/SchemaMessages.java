package ca.bc.gov.nrs.fta.submission.read;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rewrites the XML schema validator's messages into plain sentences, as legacy ESF's
 * MessageReformatter did with its match/replace templates (validationMessages.properties). The
 * JDK's validator words its messages differently from ESF's old Xerces, so the templates are
 * rewritten here per {@code cvc-} code; anything unmatched keeps the validator's text without
 * namespace URIs.
 */
final class SchemaMessages {

  private static final Pattern CODE = Pattern.compile("^(cvc-[A-Za-z0-9.-]+):\\s*(.*)$", Pattern.DOTALL);
  /** {"http://ns":local} and "http://ns":local → local. */
  private static final Pattern QNAME = Pattern.compile("\"[^\"]*\":");

  private SchemaMessages() {}

  /** The validator's code ({@code cvc-…}) of a message, or null. */
  static String code(String message) {
    Matcher m = CODE.matcher(message == null ? "" : message);
    return m.matches() ? m.group(1) : null;
  }

  static String friendly(String message) {
    if (message == null) {
      return "The file does not match the FTA submission schema.";
    }
    Matcher m = CODE.matcher(message);
    String code = m.matches() ? m.group(1) : null;
    String text = clean(m.matches() ? m.group(2) : message);
    if (code == null) {
      return text;
    }
    Matcher g;
    switch (code) {
      case "cvc-complex-type.2.4.a" -> {
        g = Pattern.compile("starting with element '([^']+)'\\. One of '\\{?([^}']*)\\}?' is expected").matcher(text);
        if (g.find()) {
          return "Tag '" + g.group(1) + "' is not expected here. Expected one of: " + g.group(2) + ".";
        }
      }
      case "cvc-complex-type.2.4.b" -> {
        g = Pattern.compile("content of element '([^']+)' is not complete\\. One of '\\{?([^}']*)\\}?' is expected").matcher(text);
        if (g.find()) {
          return "Tag '" + g.group(1) + "' is incomplete. Missing one of: " + g.group(2) + ".";
        }
      }
      case "cvc-complex-type.2.4.d" -> {
        g = Pattern.compile("starting with element '([^']+)'").matcher(text);
        if (g.find()) {
          return "Tag '" + g.group(1) + "' is not expected here. No further tag is allowed at this point.";
        }
      }
      case "cvc-enumeration-valid" -> {
        g = Pattern.compile("Value '([^']*)' is not facet-valid with respect to enumeration '\\[([^\\]]*)\\]'").matcher(text);
        if (g.find()) {
          return "Value '" + g.group(1) + "' is not one of the valid values: " + g.group(2) + ".";
        }
      }
      case "cvc-maxLength-valid" -> {
        g = Pattern.compile("Value '([^']*)' with length = '(\\d+)' is not facet-valid with respect to maxLength '(\\d+)'").matcher(text);
        if (g.find()) {
          return "Value '" + g.group(1) + "' is longer than the maximum allowed length of " + g.group(3) + ".";
        }
      }
      case "cvc-pattern-valid" -> {
        g = Pattern.compile("Value '([^']*)' is not facet-valid with respect to pattern '([^']*)'").matcher(text);
        if (g.find()) {
          return "Value '" + g.group(1) + "' does not have the required format (" + g.group(2) + ").";
        }
      }
      case "cvc-type.3.1.3" -> {
        g = Pattern.compile("The value '([^']*)' of element '([^']+)' is not valid").matcher(text);
        if (g.find()) {
          return "Tag '" + g.group(2) + "' has an invalid value '" + g.group(1) + "'.";
        }
      }
      case "cvc-datatype-valid.1.2.1" -> {
        g = Pattern.compile("'([^']*)' is not a valid value for '([^']+)'").matcher(text);
        if (g.find()) {
          return "'" + g.group(1) + "' is not a valid " + g.group(2) + ".";
        }
      }
      case "cvc-complex-type.3.2.2" -> {
        g = Pattern.compile("Attribute '([^']+)' is not allowed to appear in element '([^']+)'").matcher(text);
        if (g.find()) {
          return "Tag '" + g.group(2) + "' has an attribute '" + g.group(1) + "' the schema does not define.";
        }
      }
      default -> {
        // keep the validator's text
      }
    }
    return text;
  }

  private static String clean(String s) {
    return QNAME.matcher(s.replace("{", "").replace("}", "")).replaceAll("").trim();
  }
}
