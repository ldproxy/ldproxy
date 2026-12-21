/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app;

import de.ii.ogcapi.collections.queryables.domain.QueryParameterTemplateQueryable;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter;
import de.ii.ogcapi.foundation.domain.SchemaCopy;
import de.ii.ogcapi.mcp.domain.ImmutableMcpTool;
import de.ii.ogcapi.mcp.domain.McpConfiguration;
import de.ii.ogcapi.mcp.domain.McpTool;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The two tools for the features of all collections, if the option collectionTools is GENERIC: a
 * tool that queries the features of a collection and a tool that describes a collection. They are
 * derived from the tools per collection, which are kept to execute a call.
 */
final class McpGenericCollectionTools {

  static final String QUERY = McpToolsCollections.PREFIX + "query";
  static final String DESCRIBE = McpToolsCollections.PREFIX + "describe";
  static final String COLLECTION = "collection";

  private static final String COLLECTION_DESCRIPTION = "The id of the collection.";

  // the queryables are not arguments in the definition of the query tool, they differ between the
  // collections; the description says that each one is accepted
  private static final String QUERYABLES_HINT =
      "Each queryable of the collection can be given as an argument of its own, named after the"
          + " property, to filter by its value. "
          + DESCRIBE
          + " lists the queryables of a collection with their types and values, the properties"
          + " of the objects and the properties that are left out of the result by default.";

  private static final String DEPENDS_ON_COLLECTION =
      "The allowed values and the default depend on the collection.";

  private McpGenericCollectionTools() {}

  static boolean isGeneric(McpConfiguration configuration) {
    return configuration
            .getCollectionTools()
            .orElse(McpConfiguration.CollectionTools.PER_COLLECTION)
        == McpConfiguration.CollectionTools.GENERIC;
  }

  /**
   * @param collectionTools the tools per collection, by collection id
   * @param collectionsWithGeometry the ids of the collections whose features have a geometry
   */
  static List<McpTool> tools(
      OgcApiDataV2 apiData,
      McpConfiguration configuration,
      Map<String, McpTool> collectionTools,
      Set<String> collectionsWithGeometry) {
    if (collectionTools.isEmpty()) {
      return List.of();
    }
    return List.of(
        queryTool(apiData, configuration, collectionTools, collectionsWithGeometry),
        describeTool(apiData, configuration, collectionTools));
  }

  private static McpTool queryTool(
      OgcApiDataV2 apiData,
      McpConfiguration configuration,
      Map<String, McpTool> collectionTools,
      Set<String> collectionsWithGeometry) {
    ObjectSchema inputSchema = new ObjectSchema();
    inputSchema.addProperty(COLLECTION, collectionArgument(collectionTools));
    inputSchema.addRequiredItem(COLLECTION);

    // the other arguments, in the order of the tools per collection
    Map<String, List<Schema<?>>> arguments = new LinkedHashMap<>();
    collectionTools
        .values()
        .forEach(
            tool -> {
              List<String> queryables = queryables(tool);
              properties(tool).entrySet().stream()
                  .filter(argument -> !queryables.contains(argument.getKey()))
                  .forEach(
                      argument ->
                          arguments
                              .computeIfAbsent(argument.getKey(), name -> new ArrayList<>())
                              .add((Schema<?>) argument.getValue()));
            });
    arguments.forEach(
        (name, schemas) -> inputSchema.addProperty(name, commonSchema(name, schemas)));
    inputSchema.setAdditionalProperties(true);

    boolean wildcards =
        collectionTools.values().stream()
            .flatMap(tool -> tool.getQueryParameters().stream())
            .anyMatch(
                param ->
                    param instanceof QueryParameterTemplateQueryable queryable
                        && QueryParameterTemplateQueryable.supportsWildcard(
                            queryable.getType(), queryable.getValueType()));

    // what the tool is for first, clients may only show the beginning
    String description =
        "The objects (features) of a collection. The collections:"
            + System.lineSeparator()
            + collectionTools.keySet().stream()
                .map(collectionId -> "- " + summary(apiData.getCollections().get(collectionId)))
                .collect(Collectors.joining(System.lineSeparator()))
            + System.lineSeparator()
            + QUERYABLES_HINT
            + System.lineSeparator()
            + (wildcards ? McpToolUtils.WILDCARD_HINT + System.lineSeparator() : "")
            + geometryHint(apiData, collectionTools, collectionsWithGeometry)
                .map(hint -> hint + System.lineSeparator())
                .orElse("")
            + McpToolUtils.apiDescription(apiData, configuration)
                .map(desc -> desc + System.lineSeparator())
                .orElse("");

    return new ImmutableMcpTool.Builder()
        .id(QUERY)
        .name("Collection Query")
        .description(description)
        .inputSchema(inputSchema)
        .outputSchema(new ObjectSchema())
        .build();
  }

  /**
   * The note that the result has no geometry by default, if the option geometryByDefault leaves it
   * out in a collection; the tools per collection state it in the argument exclude-properties. The
   * geometry is left out if the default of the argument differs from the one of the query parameter
   * (see McpToolUtils.withGeometryExcluded). The collections are only named if the geometry is
   * returned by default in another collection with a geometry.
   */
  static Optional<String> geometryHint(
      OgcApiDataV2 apiData,
      Map<String, McpTool> collectionTools,
      Set<String> collectionsWithGeometry) {
    List<String> withoutGeometry =
        collectionTools.entrySet().stream()
            .filter(entry -> excludesGeometry(apiData, entry.getKey(), entry.getValue()))
            .map(Map.Entry::getKey)
            .toList();
    if (withoutGeometry.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(
        "By default, the result has no geometry"
            + (withoutGeometry.containsAll(collectionsWithGeometry)
                ? ""
                : " in the collections " + String.join(", ", withoutGeometry))
            + ", it is needed only for maps and spatial calculations; to get it, name it in"
            + " properties or give an empty exclude-properties.");
  }

  private static boolean excludesGeometry(
      OgcApiDataV2 apiData, String collectionId, McpTool collectionTool) {
    Schema<?> argument = properties(collectionTool).get(McpToolUtils.EXCLUDE_PROPERTIES);
    if (Objects.isNull(argument) || Objects.isNull(argument.getDefault())) {
      return false;
    }
    return collectionTool.getQueryParameters().stream()
        .filter(param -> McpToolUtils.EXCLUDE_PROPERTIES.equals(param.getName()))
        .findFirst()
        .map(param -> param.getSchema(apiData, collectionId))
        .map(parameter -> !argument.getDefault().equals(parameter.getDefault()))
        .orElse(false);
  }

  private static McpTool describeTool(
      OgcApiDataV2 apiData, McpConfiguration configuration, Map<String, McpTool> collectionTools) {
    ObjectSchema inputSchema = new ObjectSchema();
    inputSchema.addProperty(COLLECTION, collectionArgument(collectionTools));
    inputSchema.addRequiredItem(COLLECTION);

    String description =
        "Describes a collection of the tool "
            + QUERY
            + ": what the objects are, the queryables, which "
            + QUERY
            + " accepts as arguments and in the argument filter, with their types and values, the"
            + " properties of the objects and the properties that are left out of the result by"
            + " default."
            + McpToolUtils.apiDescription(apiData, configuration)
                .map(desc -> System.lineSeparator() + desc)
                .orElse("");

    return new ImmutableMcpTool.Builder()
        .id(DESCRIBE)
        .name("Collection Description")
        .description(description)
        .inputSchema(inputSchema)
        .outputSchema(new ObjectSchema())
        .build();
  }

  private static Schema<?> collectionArgument(Map<String, McpTool> collectionTools) {
    StringSchema collection = new StringSchema();
    collection.setEnum(List.copyOf(collectionTools.keySet()));
    collection.setDescription(COLLECTION_DESCRIPTION);
    return collection;
  }

  // the id, the title and the first sentence of the description of a collection; the complete
  // description is returned by the describe tool
  static String summary(FeatureTypeConfigurationOgcApi collection) {
    return collection.getId()
        + " ("
        + collection.getLabel()
        + ")"
        + collection
            .getDescription()
            .map(McpGenericCollectionTools::firstSentence)
            .filter(sentence -> !sentence.isBlank())
            .map(sentence -> ": " + sentence)
            .orElse("");
  }

  static String firstSentence(String text) {
    BreakIterator sentences = BreakIterator.getSentenceInstance(Locale.ROOT);
    sentences.setText(text);
    int end = sentences.next();
    return (end == BreakIterator.DONE ? text : text.substring(0, end)).strip();
  }

  /**
   * The schema of an argument that is not a queryable: the schema of the tools per collection, if
   * it is the same in all of them; otherwise the values that depend on the collection, for example
   * the property names in properties or the default of exclude-properties, are left out.
   */
  static Schema<?> commonSchema(String name, List<Schema<?>> schemas) {
    Schema<?> first = schemas.get(0);
    if (schemas.stream().allMatch(first::equals)) {
      return first;
    }
    Schema<?> copy = SchemaCopy.shallow(first);
    copy.setEnum(null);
    copy.setDefault(null);
    copy.setDefaultSetFlag(false);
    copy.setMaximum(null);
    if (Objects.nonNull(first.getItems()) && Objects.nonNull(first.getItems().getEnum())) {
      Schema<?> items = SchemaCopy.shallow(first.getItems());
      items.setEnum(null);
      copy.setItems(items);
    }
    copy.setDescription(
        Optional.ofNullable(McpToolUtils.ARGUMENT_DESCRIPTIONS.get(name))
                .or(() -> Optional.ofNullable(first.getDescription()))
                .map(description -> description + " ")
                .orElse("")
            + DEPENDS_ON_COLLECTION);
    return copy;
  }

  /**
   * The tool of the collection in a call of a generic tool.
   *
   * @throws IllegalArgumentException if the call has no collection or one without a tool
   */
  static McpTool collectionTool(Map<String, McpTool> collectionTools, Object collection) {
    if (Objects.isNull(collection)) {
      throw new IllegalArgumentException(
          "The argument '%s' is required. The collections are: %s."
              .formatted(COLLECTION, String.join(", ", collectionTools.keySet())));
    }
    McpTool tool = collectionTools.get(String.valueOf(collection));
    if (Objects.isNull(tool)) {
      throw new IllegalArgumentException(
          "Unknown collection '%s'. The collections are: %s."
              .formatted(collection, String.join(", ", collectionTools.keySet())));
    }
    return tool;
  }

  static Map<String, Object> withoutCollection(Map<String, Object> arguments) {
    Map<String, Object> rest = new LinkedHashMap<>(arguments);
    rest.remove(COLLECTION);
    return rest;
  }

  /**
   * The description of a collection: its description, the queryables with the schemas of the
   * arguments of the tool of the collection, the properties of the objects and the properties that
   * are left out by default; the extents and the number of objects if the option addMetadataAsText
   * is set.
   *
   * @param toJson converts a schema of an argument to JSON Schema
   */
  static Map<String, Object> describe(
      OgcApi api,
      McpConfiguration configuration,
      String collectionId,
      McpTool collectionTool,
      Function<Schema<?>, Map<String, Object>> toJson) {
    FeatureTypeConfigurationOgcApi collection = api.getData().getCollections().get(collectionId);
    Map<String, Schema> arguments = properties(collectionTool);
    Map<String, Object> result = new LinkedHashMap<>();

    result.put("collection", collectionId);
    result.put("title", collection.getLabel());
    collection.getDescription().ifPresent(description -> result.put("description", description));

    Map<String, Object> queryables = new LinkedHashMap<>();
    queryables(collectionTool)
        .forEach(
            name ->
                Optional.ofNullable(arguments.get(name))
                    .ifPresent(schema -> queryables.put(name, toJson.apply(schema))));
    result.put("queryables", queryables);

    Optional.ofNullable(arguments.get("properties"))
        .map(Schema::getItems)
        .map(Schema::getEnum)
        .ifPresent(names -> result.put("properties", names));
    Optional.ofNullable(arguments.get(McpToolUtils.EXCLUDE_PROPERTIES))
        .map(Schema::getDefault)
        .ifPresent(excluded -> result.put("excludedByDefault", excluded));

    if (configuration.getAddMetadataAsText().orElse(false)) {
      api.getSpatialExtent(collectionId)
          .ifPresent(
              bbox ->
                  result.put(
                      "spatialExtent",
                      List.of(bbox.getXmin(), bbox.getYmin(), bbox.getXmax(), bbox.getYmax())));
      api.getTemporalExtent(collectionId)
          .ifPresent(interval -> result.put("temporalExtent", interval.humanReadable(Locale.US)));
      api.getItemCount(collectionId).ifPresent(count -> result.put("numberOfObjects", count));
    }

    return result;
  }

  private static List<String> queryables(McpTool tool) {
    return tool.getQueryParameters().stream()
        .filter(param -> param instanceof QueryParameterTemplateQueryable)
        .map(OgcApiQueryParameter::getName)
        .toList();
  }

  @SuppressWarnings("rawtypes")
  private static Map<String, Schema> properties(McpTool tool) {
    return Objects.requireNonNullElse(tool.getInputSchema().getProperties(), Map.of());
  }
}
