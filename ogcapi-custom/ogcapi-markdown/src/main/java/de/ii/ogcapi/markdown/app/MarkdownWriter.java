/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.markdown.app;

import static de.ii.ogcapi.foundation.domain.MarkdownSupport.singleLine;

import de.ii.ogcapi.common.domain.OgcApiExtent;
import de.ii.ogcapi.common.domain.OgcApiExtentSpatial;
import de.ii.ogcapi.common.domain.OgcApiExtentTemporal;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.ImmutableApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.Link;
import de.ii.ogcapi.foundation.domain.MarkdownSupport;
import de.ii.xtraplatform.crs.domain.OgcCrs;
import io.swagger.v3.oas.models.media.StringSchema;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Writes a Markdown document: headings, paragraphs and lists, each followed by a blank line. */
final class MarkdownWriter {

  static final ApiMediaTypeContent CONTENT =
      new ImmutableApiMediaTypeContent.Builder()
          .schema(new StringSchema().example("# Title\n\nDescription"))
          .schemaRef("#/components/schemas/markdownSchema")
          .ogcApiMediaType(ApiMediaType.MARKDOWN_MEDIA_TYPE)
          .build();

  private static final Set<String> NAVIGATION_RELS = Set.of("self", "alternate");

  private final StringBuilder markdown = new StringBuilder();
  private final I18n i18n;
  private final Optional<Locale> language;
  private boolean inList;

  MarkdownWriter(I18n i18n, Optional<Locale> language) {
    this.i18n = i18n;
    this.language = language;
  }

  String text(String key) {
    return i18n.get(key, language);
  }

  MarkdownWriter heading(int level, String text) {
    endList();
    markdown.append("#".repeat(level)).append(' ').append(singleLine(text)).append("\n\n");
    return this;
  }

  /** A paragraph; blank text is skipped. */
  MarkdownWriter paragraph(String text) {
    endList();
    if (!text.isBlank()) {
      markdown.append(text.trim()).append("\n\n");
    }
    return this;
  }

  /** A description that may contain HTML; an empty or blank description is skipped. */
  MarkdownWriter description(Optional<String> description) {
    description.map(MarkdownSupport::toMarkdown).ifPresent(this::paragraph);
    return this;
  }

  MarkdownWriter item(String text) {
    inList = true;
    markdown.append("- ").append(text).append('\n');
    return this;
  }

  /** A list item "label: value". */
  MarkdownWriter property(String labelKey, String value) {
    return item(text(labelKey) + ": " + singleLine(value));
  }

  MarkdownWriter link(Link link) {
    return item(MarkdownSupport.link(link));
  }

  MarkdownWriter link(String text, String href) {
    return item(MarkdownSupport.link(text, href));
  }

  /** The metadata that the landing page and the collections share. */
  MarkdownWriter extent(Optional<OgcApiExtent> extent) {
    extent
        .flatMap(OgcApiExtent::getSpatial)
        .ifPresent(spatial -> property("spatialExtentTitle", formatBbox(spatial)));
    extent
        .flatMap(OgcApiExtent::getTemporal)
        .ifPresent(temporal -> property("temporalExtentTitle", formatInterval(temporal)));
    return this;
  }

  /**
   * The links to other resources, without the links to this resource in other formats. A target
   * with several relation types, e.g. `data` and its OGC URI, is listed once.
   */
  MarkdownWriter links(List<Link> links) {
    Set<String> targets = new HashSet<>();
    List<Link> contentLinks =
        links.stream()
            .filter(link -> !NAVIGATION_RELS.contains(link.getRel()))
            .filter(link -> !Objects.equals(link.getTemplated(), true))
            .filter(link -> targets.add(link.getHref()))
            .toList();
    if (!contentLinks.isEmpty()) {
      heading(2, text("linksTitle"));
      contentLinks.forEach(this::link);
    }
    return this;
  }

  /** A table; pipes and line breaks in the cells are escaped. */
  MarkdownWriter table(List<String> header, List<List<String>> rows) {
    endList();
    markdown.append(tableRow(header));
    markdown.append(tableRow(header.stream().map(cell -> "---").toList()));
    rows.forEach(row -> markdown.append(tableRow(row)));
    markdown.append('\n');
    return this;
  }

  private static String tableRow(List<String> cells) {
    return cells.stream()
            .map(cell -> singleLine(cell).replace("|", "\\|"))
            .collect(Collectors.joining(" | ", "| ", " |"))
        + "\n";
  }

  void endList() {
    if (inList) {
      markdown.append('\n');
      inList = false;
    }
  }

  @Override
  public String toString() {
    return markdown.toString().stripTrailing() + "\n";
  }

  /** A non-blank string in the extensions of a resource. */
  static Optional<String> stringExtension(Map<String, Object> extensions, String key) {
    return Optional.ofNullable(extensions.get(key))
        .filter(String.class::isInstance)
        .map(String.class::cast)
        .filter(value -> !value.isBlank());
  }

  static String formatBbox(OgcApiExtentSpatial spatial) {
    double[] bbox = spatial.getBbox()[0];
    String coordinates =
        Arrays.stream(bbox).mapToObj(MarkdownSupport::coordinate).collect(Collectors.joining(", "));
    if (OgcCrs.CRS84_URI.equals(spatial.getCrs())) {
      return coordinates + " (WGS 84 longitude/latitude)";
    }
    if (OgcCrs.CRS84h_URI.equals(spatial.getCrs())) {
      return coordinates + " (WGS 84 longitude/latitude/height)";
    }
    return coordinates + " (" + spatial.getCrs() + ")";
  }

  static String formatInterval(OgcApiExtentTemporal temporal) {
    return temporal.getFirstIntervalIso8601();
  }
}
