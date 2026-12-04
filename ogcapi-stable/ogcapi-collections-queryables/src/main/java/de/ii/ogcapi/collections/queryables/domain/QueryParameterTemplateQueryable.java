/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.collections.queryables.domain;

import com.google.common.collect.ImmutableList;
import de.ii.ogcapi.features.core.domain.FeatureQueryParameter;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExternalDocumentation;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.ListParameterValues;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameterBase;
import de.ii.ogcapi.foundation.domain.SchemaValidator;
import de.ii.ogcapi.foundation.domain.SpecificationMaturity;
import de.ii.ogcapi.foundation.domain.TypedQueryParameter;
import de.ii.xtraplatform.cql.domain.AContains;
import de.ii.xtraplatform.cql.domain.ArrayLiteral;
import de.ii.xtraplatform.cql.domain.BooleanValue2;
import de.ii.xtraplatform.cql.domain.Cql2Expression;
import de.ii.xtraplatform.cql.domain.CqlParseException;
import de.ii.xtraplatform.cql.domain.Eq;
import de.ii.xtraplatform.cql.domain.Function;
import de.ii.xtraplatform.cql.domain.Like;
import de.ii.xtraplatform.cql.domain.Property;
import de.ii.xtraplatform.cql.domain.ScalarLiteral;
import de.ii.xtraplatform.cql.domain.TemporalLiteral;
import de.ii.xtraplatform.features.domain.SchemaBase;
import de.ii.xtraplatform.features.domain.SchemaBase.Type;
import io.swagger.v3.oas.models.media.ComposedSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.immutables.value.Value;

@Value.Immutable
public abstract class QueryParameterTemplateQueryable extends OgcApiQueryParameterBase
    implements FeatureQueryParameter, TypedQueryParameter<Cql2Expression> {

  public abstract String getApiId();

  public abstract String getCollectionId();

  public abstract Schema<?> getSchema();

  @Override
  public abstract SchemaValidator getSchemaValidator();

  @Override
  @Value.Default
  public String getId() {
    return getName() + "_" + getCollectionId();
  }

  @Override
  public abstract String getName();

  /**
   * The note on wildcards in the description of a parameter whose value may contain one (see {@link
   * #supportsWildcard}).
   */
  public static final String WILDCARD_NOTE =
      "The value may contain '*' as a wildcard for any sequence of characters. Schema constraints"
          + " of the property, for example 'pattern' or 'enum', are not applied to values with a"
          + " wildcard.";

  /**
   * The description of the parameter without the note on wildcards, for descriptions that state the
   * note once for several parameters.
   */
  public abstract String getBaseDescription();

  @Override
  @Value.Derived
  public String getDescription() {
    return supportsWildcard(getType(), getValueType())
        ? getBaseDescription() + " " + WILDCARD_NOTE
        : getBaseDescription();
  }

  public abstract SchemaBase.Type getType();

  public abstract Optional<SchemaBase.Type> getValueType();

  @Override
  @Value.Default
  public boolean getExplode() {
    return false;
  }

  @Override
  public boolean matchesPath(String definitionPath) {
    return "/collections/{collectionId}/items".equals(definitionPath);
  }

  @Override
  public Schema<?> getSchema(OgcApiDataV2 apiData) {
    return getPublishedSchema();
  }

  /**
   * The schema in the API definition and other descriptions of the parameter. A value with a
   * wildcard is accepted without the constraints of the property (see {@link
   * #getSchemaForValidation}), so a string schema with constraints is extended by an alternative
   * for such values; otherwise clients that validate the values against the schema reject them.
   */
  @Value.Lazy
  public Schema<?> getPublishedSchema() {
    Schema<?> schema = getSchema();
    if (!supportsWildcard(getType(), getValueType())
        || !"string".equals(schema.getType())
        || !hasValueConstraints(schema)) {
      return schema;
    }

    // the alternatives only have the constraints, title and description are those of the parameter
    StringSchema withConstraints = new StringSchema();
    withConstraints.setPattern(schema.getPattern());
    withConstraints.setFormat(schema.getFormat());
    withConstraints.setMinLength(schema.getMinLength());
    withConstraints.setMaxLength(schema.getMaxLength());
    if (Objects.nonNull(schema.getEnum())) {
      schema.getEnum().forEach(value -> withConstraints.addEnumItemObject(String.valueOf(value)));
    }
    StringSchema withWildcard = new StringSchema();
    withWildcard.setPattern("\\*");
    ComposedSchema published = new ComposedSchema();
    published.setTitle(schema.getTitle());
    published.setDescription(schema.getDescription());
    published.addAnyOfItem(withConstraints);
    published.addAnyOfItem(withWildcard);
    return published;
  }

  private static boolean hasValueConstraints(Schema<?> schema) {
    return Objects.nonNull(schema.getPattern())
        || Objects.nonNull(schema.getEnum()) && !schema.getEnum().isEmpty()
        || Objects.nonNull(schema.getFormat())
        || Objects.nonNull(schema.getMinLength())
        || Objects.nonNull(schema.getMaxLength());
  }

  /**
   * Whether a value of this parameter may contain a wildcard, that is, whether {@link #parse} maps
   * a value with a wildcard to a LIKE/ALIKE predicate. This is the case for string-valued
   * queryables, including arrays of strings.
   */
  public static boolean supportsWildcard(Type type, Optional<Type> valueType) {
    if (type == Type.VALUE_ARRAY) {
      return valueType.orElse(Type.STRING) == Type.STRING;
    }
    return valueType.orElse(type) == Type.STRING;
  }

  @Override
  public Schema<?> getSchemaForValidation(
      OgcApiDataV2 apiData, Optional<String> collectionId, List<String> values) {
    if (!supportsWildcard(getType(), getValueType())
        || values.stream().noneMatch(v -> Objects.nonNull(v) && v.contains("*"))) {
      return getSchema();
    }

    // a value with a wildcard is a pattern, not a value of the property, so the constraints of the
    // property (pattern, enum, format, length, ...) cannot be applied to it; for arrays the pattern
    // is matched against the array members, so the value is a single string, not a list of values
    StringSchema schema = new StringSchema();
    schema.setTitle(getSchema().getTitle());
    schema.setDescription(getSchema().getDescription());
    return schema;
  }

  /**
   * Like the default, but if the value is a list of values that are each valid, the message says
   * that the parameter takes one value and how several values are selected with a filter.
   */
  @Override
  public Optional<String> validate(
      OgcApiDataV2 apiData, Optional<String> collectionId, List<String> values) {
    Optional<String> result = super.validate(apiData, collectionId, values);
    if (result.isEmpty() || values.size() != 1 || Objects.isNull(values.get(0))) {
      return result;
    }
    List<String> items = ListParameterValues.split(values.get(0));
    if (items.size() < 2
        || items.stream()
            .anyMatch(item -> super.validate(apiData, collectionId, List.of(item)).isPresent())) {
      return result;
    }
    return result.map(
        message -> message + severalValuesHint(items, filterEnabled(apiData, collectionId)));
  }

  private String severalValuesHint(List<String> items, boolean filterEnabled) {
    String hint = " The parameter takes one value, not a list.";
    if (!filterEnabled) {
      return hint;
    }
    boolean numeric =
        Objects.equals(getValueType().orElse(getType()), Type.INTEGER)
            || Objects.equals(getValueType().orElse(getType()), Type.FLOAT);
    String literals =
        items.stream()
            .map(item -> numeric ? item : "'" + item.replace("'", "''") + "'")
            .collect(Collectors.joining(",", "(", ")"));
    String example =
        getType() == Type.VALUE_ARRAY
            ? String.format("A_OVERLAPS(%s,%s)", getName(), literals)
            : String.format("%s IN %s", getName(), literals);
    return hint + " For several values use the parameter 'filter', for example: " + example;
  }

  // the filter building block is not a dependency of this module, so it is identified by its id
  private static boolean filterEnabled(OgcApiDataV2 apiData, Optional<String> collectionId) {
    return collectionId
        .map(id -> apiData.getCollections().get(id))
        .map(
            collection ->
                collection.getMergedExtensions().stream()
                    .anyMatch(
                        extension ->
                            "FILTER".equals(extension.getBuildingBlock())
                                && Boolean.TRUE.equals(extension.getEnabled())))
        .orElse(false);
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return QueryablesConfiguration.class;
  }

  @Override
  public boolean isEnabledForApi(OgcApiDataV2 apiData) {
    return Objects.equals(apiData.getId(), getApiId());
  }

  @Override
  public boolean isEnabledForApi(OgcApiDataV2 apiData, String collectionId) {
    return Objects.equals(apiData.getId(), getApiId())
        && Objects.equals(collectionId, getCollectionId());
  }

  @Override
  public boolean isFilterParameter() {
    return true;
  }

  @Override
  public Cql2Expression parse(
      String value,
      Map<String, Object> typedValues,
      OgcApi api,
      Optional<FeatureTypeConfigurationOgcApi> optionalCollectionData) {
    if (Objects.isNull(value)) {
      // no default value
      return null;
    }

    try {
      // handle array case
      if (getType() == Type.VALUE_ARRAY) {
        if (value.contains("*")) {
          return Function.of(
              "ALIKE",
              ImmutableList.of(
                  Property.of(getName()), ScalarLiteral.of(value.replaceAll("\\*", "%"))));
        }
        List<String> items = ListParameterValues.split(value);
        return AContains.of(
            Property.of(getName()),
            ArrayLiteral.of(
                // an empty value is an empty string, as for a property that is not an array
                (items.isEmpty() ? List.of("") : items)
                    .stream()
                        .map(s -> getScalarLiteral(s, getValueType().orElse(Type.STRING)))
                        .collect(Collectors.toUnmodifiableList())));
      }

      Type t = getValueType().orElse(getType());
      switch (t) {
        case INTEGER:
        case FLOAT:
        case BOOLEAN:
          return Eq.of(getName(), getScalarLiteral(value, t));
        case STRING:
          if (value.contains("*")) {
            return Like.of(getName(), ScalarLiteral.of(value.replaceAll("\\*", "%")));
          }
          return Eq.of(getName(), ScalarLiteral.of(value));
        case DATE:
          return Eq.of(getName(), TemporalLiteral.of(value));
        case DATETIME:
          return Eq.of(getName(), getTemporalLiteral(value));
        default:
          return BooleanValue2.of(false);
      }
    } catch (CqlParseException | NumberFormatException | DateTimeParseException e) {
      throw new IllegalArgumentException(
          String.format(
              "The parameter '%s' is invalid: '%s' is not a valid value (%s).",
              getName(), value, e.getMessage()),
          e);
    }
  }

  @Override
  @Value.Default
  public Optional<SpecificationMaturity> getSpecificationMaturity() {
    return Optional.of(SpecificationMaturity.STABLE_OGC);
  }

  @Override
  public Optional<ExternalDocumentation> getSpecificationRef() {
    return Optional.of(
        ExternalDocumentation.of(
            "https://docs.ogc.org/is/17-069r4/17-069r4.html", "OGC API - Features - Part 1: Core"));
  }

  // the value is a RFC 3339 date-time, which may have an offset, but a timestamp in CQL2 is in UTC
  private static TemporalLiteral getTemporalLiteral(String value) {
    try {
      return TemporalLiteral.of(OffsetDateTime.parse(value).toInstant());
    } catch (DateTimeParseException e) {
      return TemporalLiteral.of(value);
    }
  }

  private ScalarLiteral getScalarLiteral(String value, SchemaBase.Type valueType) {
    switch (valueType) {
      case INTEGER:
        return ScalarLiteral.of(Integer.parseInt(value));
      case FLOAT:
        return ScalarLiteral.of(Double.parseDouble(value));
      case BOOLEAN:
        return ScalarLiteral.of(Boolean.parseBoolean(value));
      case DATE:
        // a value of an array, it is compared as a string, so it must be a valid date
        return ScalarLiteral.of(LocalDate.parse(value).toString());
      case DATETIME:
        return ScalarLiteral.of(OffsetDateTime.parse(value).toInstant().toString());
      default:
        return ScalarLiteral.of(value);
    }
  }
}
