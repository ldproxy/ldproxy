/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Text helpers for the Markdown representations of resources, such as llms.txt. */
public final class MarkdownSupport {

  public static final int MAX_DESCRIPTION = 200;

  private static final Pattern CONFORMANCE_CLASS =
      Pattern.compile("https?://www\\.opengis\\.net/spec/([^/]+)/[^/]+/conf/(.+)");
  private static final Pattern OGC_API_SPEC = Pattern.compile("ogcapi-([a-z0-9-]+?)(?:-(\\d+|n))?");
  private static final String OGC_API = "OGC API - ";
  // co-branded standards that share their conformance classes: a class of one is listed as both
  private static final Map<String, String> CO_BRANDED =
      Map.of(
          "ogcapi-common-3", "ogcapi-features-5",
          "ogcapi-features-5", "ogcapi-common-3",
          "ogcapi-common-5", "ogcapi-features-4",
          "ogcapi-features-4", "ogcapi-common-5");
  private static final Map<String, String> OTHER_STANDARDS =
      Map.of("cql2", "CQL2", "json-fg-1", "JSON-FG", "tms", "OGC Two Dimensional Tile Matrix Set");
  private static final Pattern HTML_LINK =
      Pattern.compile(
          "<a\\s[^>]*?href\\s*=\\s*[\"']([^\"']*)[\"'][^>]*>(.*?)</a\\s*>",
          Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
  private static final Pattern HTML_LINE_BREAK =
      Pattern.compile("<br\\s*/?>", Pattern.CASE_INSENSITIVE);
  private static final Pattern HTML_PARAGRAPH =
      Pattern.compile("</?p(\\s[^>]*)?>", Pattern.CASE_INSENSITIVE);
  private static final Pattern HTML_TAG = Pattern.compile("</?[a-zA-Z][^>]*>");
  // a period after a common abbreviation such as "e.g." does not end the sentence
  private static final Pattern SENTENCE_END =
      Pattern.compile("(?<!\\b(?:e\\.g|i\\.e|z\\.B|d\\.h|bzw|ca|vgl|usw))[.!?](\\s|$)");
  private static final Pattern LINK_TEXT_SPECIAL = Pattern.compile("([\\\\\\[\\]])");

  private MarkdownSupport() {}

  /**
   * Descriptions may contain HTML: links become Markdown links, paragraphs and line breaks become
   * line breaks, other tags are removed.
   */
  public static String toMarkdown(String text) {
    String markdown = HTML_LINK.matcher(text).replaceAll("[$2]($1)");
    markdown = HTML_LINE_BREAK.matcher(markdown).replaceAll("\n");
    markdown = HTML_PARAGRAPH.matcher(markdown).replaceAll("\n\n");
    markdown = HTML_TAG.matcher(markdown).replaceAll("");
    markdown =
        markdown
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&amp;", "&");
    return markdown.replaceAll("[ \\t]*\n[ \\t]*", "\n").replaceAll("\n{3,}", "\n\n").trim();
  }

  /** The text on a single line, for headings, list items and table cells. */
  public static String singleLine(String text) {
    return text.trim().replaceAll("\\s*\\n\\s*", " ");
  }

  /** The first sentence of a description, at most 200 characters. */
  public static String firstSentence(String description) {
    String text = singleLine(description);
    Matcher end = SENTENCE_END.matcher(text);
    if (end.find()) {
      text = text.substring(0, end.start() + 1);
    }
    return text.length() <= MAX_DESCRIPTION
        ? text
        : text.substring(0, MAX_DESCRIPTION - 1).trim() + "…";
  }

  /**
   * A Markdown link on a single line. Brackets in the text are escaped; spaces and parentheses in
   * the URL are percent-encoded, because they would end the link.
   */
  public static String link(String text, String href) {
    return "["
        + LINK_TEXT_SPECIAL.matcher(singleLine(text)).replaceAll("\\\\$1")
        + "]("
        + href.replace(" ", "%20").replace("(", "%28").replace(")", "%29")
        + ")";
  }

  /** The link as a Markdown link, with its title or, without a title, its relation type. */
  public static String link(Link link) {
    return link(Optional.ofNullable(link.getTitle()).orElse(link.getRel()), link.getHref());
  }

  /** A coordinate with at most 6 decimal places, without trailing zeros. */
  public static String coordinate(double value) {
    return BigDecimal.valueOf(value)
        .setScale(6, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString();
  }

  /**
   * The standards that the API implements with their parts, OGC API standards first, derived from
   * the URIs of the conformance classes.
   */
  public static Map<String, Set<Integer>> getStandards(
      ExtensionRegistry extensionRegistry, OgcApiDataV2 api) {
    Map<String, Set<Integer>> standards = newStandards();
    extensionRegistry.getExtensionsForType(ConformanceClass.class).stream()
        .filter(conformanceClass -> conformanceClass.isEnabledForApi(api))
        .flatMap(conformanceClass -> conformanceClass.getConformanceClassUris(api).stream())
        .forEach(uri -> addStandardOfConformanceClass(standards, uri));
    return standards;
  }

  /** An empty map of standards, sorted with the OGC API standards first. */
  public static Map<String, Set<Integer>> newStandards() {
    return new TreeMap<>(
        Comparator.comparing((String name) -> !name.startsWith(OGC_API))
            .thenComparing(Comparator.naturalOrder()));
  }

  /** Adds the standard of a conformance class URI, ignores other URIs. */
  public static void addStandardOfConformanceClass(
      Map<String, Set<Integer>> standards, String conformanceClassUri) {
    Matcher uri = CONFORMANCE_CLASS.matcher(conformanceClassUri);
    if (!uri.matches()) {
      return;
    }
    addStandard(standards, uri.group(1));
    Optional.ofNullable(CO_BRANDED.get(uri.group(1)))
        .ifPresent(specId -> addStandard(standards, specId));
  }

  /**
   * "ogcapi-features-1" adds part 1 of "OGC API - Features"; a draft without a part number, such as
   * "ogcapi-features-n", adds only the standard. Other ids are named from a table or stay as they
   * are.
   */
  public static void addStandard(Map<String, Set<Integer>> standards, String specId) {
    Matcher ogcApi = OGC_API_SPEC.matcher(specId);
    if (!ogcApi.matches()) {
      standards.computeIfAbsent(
          OTHER_STANDARDS.getOrDefault(specId, specId), name -> new TreeSet<>());
      return;
    }
    String name =
        OGC_API
            + Arrays.stream(ogcApi.group(1).split("-"))
                .map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1))
                .collect(Collectors.joining(" "));
    Set<Integer> parts = standards.computeIfAbsent(name, key -> new TreeSet<>());
    if (ogcApi.group(2) != null && !"n".equals(ogcApi.group(2))) {
      parts.add(Integer.parseInt(ogcApi.group(2)));
    }
  }

  /** The standards as text, e.g. "OGC API - Features (Parts 1, 3), CQL2". */
  public static String formatStandards(Map<String, Set<Integer>> standards) {
    return standards.entrySet().stream()
        .map(
            standard ->
                switch (standard.getValue().size()) {
                  case 0 -> standard.getKey();
                  case 1 ->
                      standard.getKey() + " (Part " + standard.getValue().iterator().next() + ")";
                  default ->
                      standard.getKey()
                          + " (Parts "
                          + standard.getValue().stream()
                              .map(String::valueOf)
                              .collect(Collectors.joining(", "))
                          + ")";
                })
        .collect(Collectors.joining(", "));
  }

  /** Whether the standards include the part of an OGC API standard, e.g. "Features", 3. */
  public static boolean implementsPart(
      Map<String, Set<Integer>> standards, String ogcApiStandard, int part) {
    return standards.getOrDefault(OGC_API + ogcApiStandard, Set.of()).contains(part);
  }
}
