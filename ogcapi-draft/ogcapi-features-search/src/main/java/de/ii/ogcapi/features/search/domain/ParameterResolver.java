/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.search.domain;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.ii.ogcapi.foundation.domain.QueryParameterSet;
import de.ii.ogcapi.foundation.domain.SchemaValidator;
import de.ii.xtraplatform.cql.domain.Cql;
import de.ii.xtraplatform.cql.domain.Cql.Format;
import de.ii.xtraplatform.cql.domain.Cql2Expression;
import de.ii.xtraplatform.crs.domain.EpsgCrs;
import de.ii.xtraplatform.crs.domain.OgcCrs;
import de.ii.xtraplatform.jsonschema.domain.JsonSchema;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class ParameterResolver implements ParameterResolverBase {

  private final QueryParameterSet queryParameterSet;
  private final SchemaValidator schemaValidator;
  private final Cql cql;
  private final ObjectMapper mapper;

  public ParameterResolver(
      QueryParameterSet queryParameterSet, SchemaValidator schemaValidator, Cql cql) {
    this.queryParameterSet = queryParameterSet;
    this.schemaValidator = schemaValidator;
    this.cql = cql;
    this.mapper = new ObjectMapper();
  }

  public QueryExpression visit(StoredQueryExpression storedQuery) {
    if (Objects.isNull(storedQuery)) {
      return null;
    }

    final Map<String, JsonSchema> parameters = storedQuery.getAllParameters();
    EpsgCrs filterCrs = OgcCrs.CRS84;

    ImmutableQueryExpression.Builder builder =
        new ImmutableQueryExpression.Builder()
            .id(storedQuery.getId())
            .title(storedQuery.getTitle())
            .description(storedQuery.getDescription());
    storedQuery.getDeduplicate().ifPresent(builder::deduplicate);
    storedQuery.getSupportPaging().ifPresent(builder::supportPaging);
    storedQuery.getOffset().ifPresent(builder::offset);

    storedQuery
        .getCollections()
        .forEach(v -> builder.addCollections(resolveParameter(v, parameters)));
    storedQuery.getCrs().ifPresent(v -> builder.crs(resolveParameter(v, parameters)));
    storedQuery
        .getVerticalCrs()
        .ifPresent(v -> builder.verticalCrs(resolveParameter(v, parameters)));
    if (storedQuery.getFilterCrs().isPresent()) {
      String s = resolveParameter(storedQuery.getFilterCrs().get(), parameters);
      builder.filterCrs(s);
      filterCrs = EpsgCrs.fromString(s);
    }
    storedQuery
        .getFilterOperator()
        .ifPresent(v -> builder.filterOperator(resolveParameter(v, parameters)));
    storedQuery.getLimit().ifPresent(v -> builder.limit(resolveParameter(v, parameters)));
    storedQuery
        .getMaxAllowableOffset()
        .ifPresent(v -> builder.maxAllowableOffset(resolveParameter(v, parameters)));
    storedQuery.getProfiles().ifPresent(v -> builder.profiles(resolveParameters(v, parameters)));
    storedQuery
        .getProperties()
        .ifPresent(v -> builder.properties(resolveParameters(v, parameters)));
    storedQuery
        .getExcludeProperties()
        .ifPresent(
            v ->
                builder
                    .excludeProperties(resolveParameters(v, parameters))
                    .excludePropertiesSet(true));
    storedQuery.getSortby().ifPresent(v -> builder.sortby(resolveParameters(v, parameters)));

    ParameterResolverCql cqlParameterResolver =
        new ParameterResolverCql(
            queryParameterSet,
            storedQuery.getParameters(),
            schemaValidator,
            Optional.of(filterCrs));
    if (storedQuery.getFilter().isPresent()) {
      try {
        Cql2Expression expression =
            cql.read(
                mapper.writeValueAsString(storedQuery.getFilter().get()),
                Format.JSON,
                filterCrs,
                true);
        builder.filter((Cql2Expression) expression.accept(cqlParameterResolver));
      } catch (JsonProcessingException e) {
        throw new RuntimeException(e);
      }
    }

    storedQuery
        .getQueries()
        .forEach(
            query -> {
              ImmutableSingleQuery.Builder builder2 = new ImmutableSingleQuery.Builder();

              query
                  .getCollections()
                  .forEach(v -> builder2.addCollections(resolveParameter(v, parameters)));
              query
                  .getProperties()
                  .ifPresent(v -> builder2.properties(resolveParameters(v, parameters)));
              query
                  .getExcludeProperties()
                  .ifPresent(
                      v ->
                          builder2
                              .excludeProperties(resolveParameters(v, parameters))
                              .excludePropertiesSet(true));
              query.getSortby().ifPresent(v -> builder2.sortby(resolveParameters(v, parameters)));
              query
                  .getFilter()
                  .ifPresent(v -> builder2.filter((Cql2Expression) v.accept(cqlParameterResolver)));
              builder2.resultSets(query.getResultSets());
              query.getResultSet().ifPresent(builder2::resultSet);
              builder2.resultSetOnly(query.getResultSetOnly());

              builder.addQueries(builder2.build());
            });

    return builder.build();
  }

  private String resolveParameter(StringOrParameter value, Map<String, JsonSchema> parameters) {
    return value
        .getValue()
        .or(() -> value.getParameter().map(param -> (String) resolveParameter(param, parameters)))
        .orElseThrow();
  }

  private FilterOperator resolveParameter(
      FilterOperatorOrParameter value, Map<String, JsonSchema> parameters) {
    return value
        .getValue()
        .or(
            () ->
                value
                    .getParameter()
                    .map(param -> (FilterOperator) resolveParameter(param, parameters)))
        .orElseThrow();
  }

  private int resolveParameter(IntegerOrParameter value, Map<String, JsonSchema> parameters) {
    return value
        .getValue()
        .or(
            () ->
                value
                    .getParameter()
                    .map(param -> toInt(param.getName(), resolveParameter(param, parameters))))
        .orElseThrow();
  }

  private static int toInt(String name, Object value) {
    // a JSON integer outside the 32-bit range is parsed as a Long or BigInteger
    if (value instanceof Number num) {
      try {
        return new BigDecimal(num.toString()).intValueExact();
      } catch (ArithmeticException | NumberFormatException e) {
        // not an integer or out of range, rejected below
      }
    }
    throw new IllegalArgumentException(
        String.format(
            "The value '%s' of parameter '%s' is not an integer between %d and %d.",
            value, name, Integer.MIN_VALUE, Integer.MAX_VALUE));
  }

  private double resolveParameter(DoubleOrParameter value, Map<String, JsonSchema> parameters) {
    return value
        .getValue()
        .or(
            () ->
                value
                    .getParameter()
                    .map(param -> toDouble(param.getName(), resolveParameter(param, parameters))))
        .orElseThrow();
  }

  private static double toDouble(String name, Object value) {
    // a JSON number without a fraction is parsed as an Integer or Long
    if (value instanceof Number num) {
      return num.doubleValue();
    }
    throw new IllegalArgumentException(
        String.format("The value '%s' of parameter '%s' is not a number.", value, name));
  }

  private List<String> resolveParameters(
      ParameterOrListOfStringOrParameter value, Map<String, JsonSchema> parameters) {
    return value
        .getValue()
        .map(list -> list.stream().map(v -> resolveParameter(v, parameters)).toList())
        .or(
            () ->
                value
                    .getParameter()
                    .map(param -> (List<String>) resolveParameter(param, parameters)))
        .orElseThrow();
  }

  private Object resolveParameter(ParameterValue param, Map<String, JsonSchema> parameters) {
    return resolveParameter(
        param.getName(),
        parameters.getOrDefault(param.getName(), param.getSchema()),
        queryParameterSet,
        schemaValidator);
  }
}
