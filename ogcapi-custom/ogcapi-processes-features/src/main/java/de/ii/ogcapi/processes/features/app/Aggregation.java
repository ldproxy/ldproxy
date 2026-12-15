/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.processes.features.app;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** The inputs of {@code feature-aggregate:execute} that define the groups and the aggregates. */
record Aggregation(List<GroupKey> groupBy, List<Aggregate> aggregates, Optional<Integer> limit) {

  static final String AREA = "$area";
  static final String LENGTH = "$length";
  // only as a group key with a bucket, the width of a cell of a grid in meters
  static final String GEOMETRY = "$geometry";
  // only as a group key, the id of the collection of the feature
  static final String COLLECTION = "$collection";

  static final String INPUT_GROUP_BY = "groupBy";
  static final String INPUT_AGGREGATES = "aggregates";
  static final String INPUT_LIMIT = "limit";

  // the member of a group with the values of its keys
  static final String KEY = "key";

  enum Function {
    COUNT,
    SUM,
    MIN,
    MAX,
    AVG,
    MEDIAN;

    String id() {
      return name().toLowerCase(Locale.ROOT);
    }

    boolean isNumeric() {
      return this == SUM || this == AVG || this == MEDIAN;
    }
  }

  enum Bucket {
    YEAR,
    MONTH,
    WIDTH
  }

  /** A group key: a property, optionally with a bucket for temporal or numeric values. */
  record GroupKey(String property, Optional<Bucket> bucket, double width) {}

  /**
   * An aggregate: a function, optionally of a property; an average optionally weighted by a second
   * property. An aggregate with a filter (CQL2 text as a string or CQL2 JSON as an object) uses
   * only the features of the source that also meet the filter, and needs a name ({@code as}).
   */
  record Aggregate(
      Function function,
      Optional<String> property,
      Optional<String> weight,
      Optional<Object> filter,
      Optional<String> as) {
    Aggregate(Function function, Optional<String> property) {
      this(function, property, Optional.empty(), Optional.empty(), Optional.empty());
    }

    String name() {
      if (as.isPresent()) {
        return as.get();
      }
      return property
          .map(
              p ->
                  weight
                      .map(w -> String.format("%s(%s, weight=%s)", function.id(), p, w))
                      .orElse(String.format("%s(%s)", function.id(), p)))
          .orElse(function.id());
    }
  }

  /**
   * One read of the features: the filter on top of the source, none for the features of the source
   * as they are, and the indices of the aggregates that use these features.
   */
  record Read(Optional<Object> filter, List<Integer> aggregates) {}

  /**
   * The reads, one per distinct filter of the aggregates, in the order of their first aggregate.
   */
  List<Read> reads() {
    Map<Optional<Object>, List<Integer>> reads = new LinkedHashMap<>();
    for (int i = 0; i < aggregates.size(); i++) {
      reads.computeIfAbsent(aggregates.get(i).filter(), filter -> new ArrayList<>()).add(i);
    }
    return reads.entrySet().stream()
        .map(entry -> new Read(entry.getKey(), List.copyOf(entry.getValue())))
        .toList();
  }

  /** The properties of the features that the groups and aggregates need. */
  List<String> properties() {
    List<String> properties = new ArrayList<>();
    groupBy.forEach(key -> properties.add(key.property()));
    aggregates.forEach(
        aggregate -> {
          aggregate.property().ifPresent(properties::add);
          aggregate.weight().ifPresent(properties::add);
        });
    return properties.stream().distinct().toList();
  }

  boolean needsGeometry() {
    return properties().stream().anyMatch(Aggregation::isGeometric);
  }

  /** Whether the collection is an explicit group key. */
  boolean groupsByCollection() {
    return groupBy.stream().anyMatch(key -> COLLECTION.equals(key.property()));
  }

  /** Whether an aggregate or a group key uses the area or the length of the geometry. */
  boolean needsMeasures() {
    return properties().stream().anyMatch(p -> AREA.equals(p) || LENGTH.equals(p));
  }

  /** The width of the cells of the grid, if the features are grouped by grid cell. */
  Optional<Double> cellWidth() {
    return groupBy.stream()
        .filter(key -> GEOMETRY.equals(key.property()))
        .map(GroupKey::width)
        .findFirst();
  }

  static boolean isVirtual(String property) {
    return isGeometric(property) || COLLECTION.equals(property);
  }

  // the virtual properties that are derived from the geometry
  private static boolean isGeometric(String property) {
    return AREA.equals(property) || LENGTH.equals(property) || GEOMETRY.equals(property);
  }

  /**
   * @throws IllegalArgumentException if an input is invalid
   */
  static Aggregation of(Map<String, Object> inputs) {
    List<GroupKey> groupBy = new ArrayList<>();
    for (Object key : list(inputs.get(INPUT_GROUP_BY), INPUT_GROUP_BY)) {
      groupBy.add(groupKey(key));
    }

    List<Aggregate> aggregates = new ArrayList<>();
    for (Object aggregate : list(inputs.get(INPUT_AGGREGATES), INPUT_AGGREGATES)) {
      aggregates.add(aggregate(aggregate));
    }
    if (aggregates.isEmpty()) {
      aggregates.add(new Aggregate(Function.COUNT, Optional.empty()));
    }
    for (String virtual : List.of(GEOMETRY, COLLECTION)) {
      if (groupBy.stream().filter(key -> virtual.equals(key.property())).count() > 1) {
        throw new IllegalArgumentException(
            String.format("The input 'groupBy' contains the group key '%s' twice.", virtual));
      }
    }
    Set<String> names = new HashSet<>();
    for (Aggregate aggregate : aggregates) {
      if (!names.add(aggregate.name())) {
        throw new IllegalArgumentException(
            String.format(
                "The input 'aggregates' contains the aggregate '%s' twice; give one of them another name with the member 'as'.",
                aggregate.name()));
      }
    }

    Optional<Integer> limit = Optional.empty();
    Object limitValue = inputs.get(INPUT_LIMIT);
    if (Objects.nonNull(limitValue)) {
      if (!(limitValue instanceof Number number) || number.intValue() < 1) {
        throw new IllegalArgumentException("The input 'limit' must be a positive integer.");
      }
      limit = Optional.of(number.intValue());
    }

    return new Aggregation(List.copyOf(groupBy), List.copyOf(aggregates), limit);
  }

  private static List<?> list(Object value, String input) {
    if (Objects.isNull(value)) {
      return List.of();
    }
    if (value instanceof List<?> list) {
      return list;
    }
    throw new IllegalArgumentException(String.format("The input '%s' must be an array.", input));
  }

  private static GroupKey groupKey(Object value) {
    GroupKey key = groupKeyOf(value);
    if (GEOMETRY.equals(key.property()) && key.bucket().filter(Bucket.WIDTH::equals).isEmpty()) {
      throw new IllegalArgumentException(
          String.format(
              "The group key '%s' needs a bucket, the width of a cell of the grid in meters.",
              GEOMETRY));
    }
    if (COLLECTION.equals(key.property()) && key.bucket().isPresent()) {
      throw new IllegalArgumentException(
          String.format("The group key '%s' takes no bucket.", COLLECTION));
    }
    return key;
  }

  private static GroupKey groupKeyOf(Object value) {
    if (value instanceof String property) {
      return new GroupKey(property(property, INPUT_GROUP_BY), Optional.empty(), 0);
    }
    if (value instanceof Map<?, ?> map && map.get("property") instanceof String property) {
      Object bucket = map.get("bucket");
      if (Objects.isNull(bucket)) {
        return new GroupKey(property(property, INPUT_GROUP_BY), Optional.empty(), 0);
      }
      if (bucket instanceof Number width && width.doubleValue() > 0) {
        return new GroupKey(
            property(property, INPUT_GROUP_BY), Optional.of(Bucket.WIDTH), width.doubleValue());
      }
      if ("year".equals(bucket)) {
        return new GroupKey(property(property, INPUT_GROUP_BY), Optional.of(Bucket.YEAR), 0);
      }
      if ("month".equals(bucket)) {
        return new GroupKey(property(property, INPUT_GROUP_BY), Optional.of(Bucket.MONTH), 0);
      }
      throw new IllegalArgumentException(
          String.format(
              "The bucket of the group key '%s' must be 'year', 'month' or a positive number.",
              property));
    }
    throw new IllegalArgumentException(
        "A group key must be the name of a property or an object with the member 'property'.");
  }

  private static Aggregate aggregate(Object value) {
    if (value instanceof String function) {
      return new Aggregate(function(function), Optional.empty());
    }
    if (value instanceof Map<?, ?> map && map.get("function") instanceof String function) {
      Function f = function(function);
      Optional<Object> filter = filter(map);
      Optional<String> as = as(map);
      if (filter.isPresent() && as.isEmpty()) {
        throw new IllegalArgumentException(
            String.format(
                "The aggregate '%s' with a filter needs a name, the member 'as'.", function));
      }
      Object property = map.get("property");
      if (Objects.isNull(property)) {
        if (f != Function.COUNT) {
          throw new IllegalArgumentException(
              String.format("The aggregate '%s' needs a property.", function));
        }
        return new Aggregate(f, Optional.empty(), Optional.empty(), filter, as);
      }
      if (GEOMETRY.equals(property) || COLLECTION.equals(property)) {
        throw new IllegalArgumentException(
            String.format("The property '%s' can only be a group key.", property));
      }
      if (property instanceof String p) {
        return new Aggregate(
            f, Optional.of(property(p, INPUT_AGGREGATES)), weight(f, map), filter, as);
      }
    }
    throw new IllegalArgumentException(
        "An aggregate must be 'count' or an object with the members 'function' and 'property'.");
  }

  // the optional filter of an aggregate, CQL2 text or CQL2 JSON
  private static Optional<Object> filter(Map<?, ?> aggregate) {
    Object filter = aggregate.get("filter");
    if (Objects.isNull(filter)) {
      return Optional.empty();
    }
    if ((filter instanceof String text && !text.isBlank()) || filter instanceof Map<?, ?>) {
      return Optional.of(filter);
    }
    throw new IllegalArgumentException(
        "The filter of an aggregate must be CQL2 text (a string) or CQL2 JSON (an object).");
  }

  // the optional name of an aggregate in the groups and the total
  private static Optional<String> as(Map<?, ?> aggregate) {
    Object as = aggregate.get("as");
    if (Objects.isNull(as)) {
      return Optional.empty();
    }
    if (!(as instanceof String name) || name.isBlank()) {
      throw new IllegalArgumentException("The name of an aggregate ('as') must be a string.");
    }
    if (KEY.equals(name)) {
      throw new IllegalArgumentException(
          String.format("The name '%s' is reserved for the key of a group.", KEY));
    }
    return Optional.of(name);
  }

  // the optional weight of an average
  private static Optional<String> weight(Function function, Map<?, ?> aggregate) {
    Object weight = aggregate.get("weight");
    if (Objects.isNull(weight)) {
      return Optional.empty();
    }
    if (function != Function.AVG) {
      throw new IllegalArgumentException(
          String.format("Only the aggregate 'avg' takes a weight, not '%s'.", function.id()));
    }
    if (GEOMETRY.equals(weight) || COLLECTION.equals(weight)) {
      throw new IllegalArgumentException(
          String.format("The property '%s' can only be a group key.", weight));
    }
    if (weight instanceof String w) {
      return Optional.of(property(w, INPUT_AGGREGATES));
    }
    throw new IllegalArgumentException(
        "The weight of an aggregate must be the name of a property.");
  }

  private static Function function(String function) {
    for (Function f : Function.values()) {
      if (f.id().equals(function)) {
        return f;
      }
    }
    throw new IllegalArgumentException(
        String.format(
            "Unknown aggregate function '%s', the functions are count, sum, min, max, avg and median.",
            function));
  }

  private static String property(String property, String input) {
    if (property.isBlank()) {
      throw new IllegalArgumentException(
          String.format("The input '%s' contains an empty property name.", input));
    }
    return property;
  }
}
