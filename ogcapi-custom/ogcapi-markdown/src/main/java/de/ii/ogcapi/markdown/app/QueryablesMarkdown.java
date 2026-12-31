/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.markdown.app;

import de.ii.ogcapi.foundation.domain.MarkdownSupport;
import de.ii.xtraplatform.features.domain.FeatureSchema;
import de.ii.xtraplatform.features.domain.SchemaBase.Type;
import de.ii.xtraplatform.geometries.domain.GeometryType;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** The type and description of a queryable in a table of the Markdown representation. */
final class QueryablesMarkdown {

  static final int MAX_ENUM_VALUES = 10;

  private QueryablesMarkdown() {}

  static String typeOf(FeatureSchema schema) {
    return switch (schema.getType()) {
      case VALUE_ARRAY -> "array of " + typeOf(schema.getValueType().orElse(Type.STRING));
      case GEOMETRY ->
          schema
              .getGeometryType()
              .filter(geometryType -> geometryType != GeometryType.ANY)
              .map(geometryType -> "geometry (" + geometryName(geometryType) + ")")
              .orElse("geometry");
      case FEATURE_REF -> "reference";
      case FEATURE_REF_ARRAY -> "array of references";
      default -> typeOf(schema.getType());
    };
  }

  private static String typeOf(Type type) {
    return switch (type) {
      case INTEGER -> "integer";
      case FLOAT -> "number";
      case BOOLEAN -> "boolean";
      case DATETIME -> "date-time";
      case DATE -> "date";
      default -> type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    };
  }

  /** "MULTI_POLYGON" becomes "MultiPolygon". */
  private static String geometryName(GeometryType geometryType) {
    return Arrays.stream(geometryType.name().split("_"))
        .map(word -> word.charAt(0) + word.substring(1).toLowerCase(Locale.ROOT))
        .collect(Collectors.joining());
  }

  /** The first sentence of the description or the label, and the allowed values. */
  static String descriptionOf(MarkdownWriter markdown, FeatureSchema schema) {
    StringBuilder text =
        new StringBuilder(
            schema
                .getDescription()
                .or(schema::getLabel)
                .map(MarkdownSupport::toMarkdown)
                .map(MarkdownSupport::firstSentence)
                .orElse(""));
    schema
        .getConstraints()
        .ifPresent(
            constraints -> {
              List<String> values = constraints.getEnumValues();
              if (!values.isEmpty() && values.size() <= MAX_ENUM_VALUES) {
                append(
                    text,
                    markdown.text("markdownValues")
                        + ": "
                        + values.stream()
                            .map(value -> "`" + value + "`")
                            .collect(Collectors.joining(", ")));
              } else {
                constraints
                    .getCodelist()
                    .ifPresent(
                        codelist ->
                            append(
                                text, markdown.text("markdownCodelist") + ": `" + codelist + "`"));
              }
            });
    return text.toString();
  }

  private static void append(StringBuilder text, String addition) {
    if (!text.isEmpty()) {
      text.append(text.toString().endsWith(".") ? " " : ". ");
    }
    text.append(addition).append('.');
  }
}
