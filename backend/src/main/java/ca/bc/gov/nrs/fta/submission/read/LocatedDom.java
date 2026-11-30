package ca.bc.gov.nrs.fta.submission.read;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.Attributes;
import org.xml.sax.Locator;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Builds a namespace-aware DOM whose elements remember the line they start on
 * ({@link #line(Node)}), so a rule broken by an application or block can point at it — the
 * legacy SAX extractors had the same locator.
 *
 * <p>DOCTYPEs are refused and external entities are off: the file comes from a user.
 */
final class LocatedDom {

  private static final String LINE = "line";

  private LocatedDom() {}

  static Document parse(byte[] xml) throws IOException, SAXException {
    try {
      SAXParserFactory spf = SAXParserFactory.newInstance();
      spf.setNamespaceAware(true);
      spf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      spf.setFeature("http://xml.org/sax/features/external-general-entities", false);
      spf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
      spf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      SAXParser parser = spf.newSAXParser();
      Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
      parser.parse(new ByteArrayInputStream(xml), new Builder(doc));
      return doc;
    } catch (ParserConfigurationException e) {
      throw new IllegalStateException(e);
    }
  }

  /** The line an element starts on, or null. */
  static Integer line(Node node) {
    Object line = node == null ? null : node.getUserData(LINE);
    return line instanceof Integer i ? i : null;
  }

  private static final class Builder extends DefaultHandler {
    private final Document doc;
    private final Deque<Node> stack = new ArrayDeque<>();
    private final StringBuilder text = new StringBuilder();
    private Locator locator;

    Builder(Document doc) {
      this.doc = doc;
      stack.push(doc);
    }

    @Override
    public void setDocumentLocator(Locator locator) {
      this.locator = locator;
    }

    @Override
    public void startElement(String uri, String localName, String qName, Attributes atts) {
      flushText();
      Element el = doc.createElementNS(uri == null || uri.isEmpty() ? null : uri, qName);
      for (int i = 0; i < atts.getLength(); i++) {
        String auri = atts.getURI(i);
        el.setAttributeNS(auri == null || auri.isEmpty() ? null : auri, atts.getQName(i),
            atts.getValue(i));
      }
      if (locator != null) {
        el.setUserData(LINE, locator.getLineNumber(), null);
      }
      stack.peek().appendChild(el);
      stack.push(el);
    }

    @Override
    public void endElement(String uri, String localName, String qName) {
      flushText();
      stack.pop();
    }

    @Override
    public void characters(char[] ch, int start, int length) {
      text.append(ch, start, length);
    }

    private void flushText() {
      if (!text.isEmpty()) {
        stack.peek().appendChild(doc.createTextNode(text.toString()));
        text.setLength(0);
      }
    }
  }
}
