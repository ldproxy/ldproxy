/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.markdown.app;

import de.ii.ogcapi.foundation.domain.MarkdownSupport;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.tags.Tag;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A summary of an OpenAPI definition: the operations grouped by tag, each with its parameters, and
 * the parameters once with their type and description. The resources of the collections, which the
 * definition repeats for each collection, are listed once with `{collectionId}`.
 */
final class ApiDefinitionMarkdown {

  static final String COLLECTION_ID = "{collectionId}";
  static final String COLLECTION_ID_PARAMETER = "collectionId (path)";
  static final int MAX_ENUM_VALUES = 10;

  private static final Pattern COLLECTION_PATH = Pattern.compile("^/collections/([^/]+)(.*)$");
  private static final String OTHER = "";

  private final OpenAPI openApi;
  private final Map<String, String> collectionLabels;
  private final Map<String, ParameterInfo> parameters =
      new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

  private record OperationEntry(
      String method, String path, String summary, String collectionId, List<String> parameters) {}

  private record ParameterInfo(
      String name, String in, String type, String description, Set<String> values) {}

  /**
   * @param openApi the OpenAPI definition
   * @param collectionLabels the label of each collection by id
   */
  ApiDefinitionMarkdown(OpenAPI openApi, Map<String, String> collectionLabels) {
    this.openApi = openApi;
    this.collectionLabels = collectionLabels;
  }

  void write(MarkdownWriter markdown, String title, Map<String, String> fullDefinitions) {
    markdown.heading(1, title + " - " + markdown.text("markdownApiDefinition"));
    markdown.paragraph(
        markdown.text("markdownApiDefinitionIntro")
            + " "
            + fullDefinitions.entrySet().stream()
                .map(definition -> MarkdownSupport.link(definition.getKey(), definition.getValue()))
                .collect(Collectors.joining(", "))
            + ".");

    Map<String, Map<String, List<OperationEntry>>> operationsByTag = getOperationsByTag();
    boolean hasCollectionPaths = false;
    for (Map.Entry<String, Map<String, List<OperationEntry>>> tag : operationsByTag.entrySet()) {
      markdown.heading(
          2, OTHER.equals(tag.getKey()) ? markdown.text("markdownOperations") : tag.getKey());
      for (List<OperationEntry> group : tag.getValue().values()) {
        markdown.item(formatOperation(markdown, group));
        hasCollectionPaths = hasCollectionPaths || group.get(0).path().contains(COLLECTION_ID);
      }
    }

    if (!parameters.isEmpty() || hasCollectionPaths) {
      markdown.heading(2, markdown.text("markdownParameters"));
      // the definition names the parameter itself where a path uses it as a template
      if (hasCollectionPaths && !parameters.containsKey(COLLECTION_ID_PARAMETER)) {
        markdown.item("`collectionId` (path): " + markdown.text("markdownCollectionIdParameter"));
      }
      parameters.values().forEach(parameter -> markdown.item(formatParameter(markdown, parameter)));
    }
  }

  /** The operations by tag in the order of the declared tags, grouped by method and path. */
  private Map<String, Map<String, List<OperationEntry>>> getOperationsByTag() {
    Map<String, Map<String, List<OperationEntry>>> operationsByTag = new LinkedHashMap<>();
    Optional.ofNullable(openApi.getTags())
        .ifPresent(
            tags ->
                tags.stream()
                    .map(Tag::getName)
                    .forEach(name -> operationsByTag.put(name, new LinkedHashMap<>())));

    Optional.ofNullable(openApi.getPaths())
        .ifPresent(
            paths ->
                paths.forEach(
                    (path, pathItem) ->
                        pathItem
                            .readOperationsMap()
                            .forEach(
                                (method, operation) -> {
                                  OperationEntry entry =
                                      toEntry(method.name(), path, pathItem, operation);
                                  String tag =
                                      Optional.ofNullable(operation.getTags())
                                          .filter(tags -> !tags.isEmpty())
                                          .map(tags -> tags.get(0))
                                          .orElse(OTHER);
                                  operationsByTag
                                      .computeIfAbsent(tag, key -> new LinkedHashMap<>())
                                      .computeIfAbsent(
                                          entry.method() + " " + entry.path(),
                                          key -> new ArrayList<>())
                                      .add(entry);
                                })));

    operationsByTag.values().removeIf(Map::isEmpty);
    return operationsByTag;
  }

  private OperationEntry toEntry(
      String method, String path, PathItem pathItem, Operation operation) {
    String collectionId = null;
    String templatePath = path;
    Matcher collectionPath = COLLECTION_PATH.matcher(path);
    if (collectionPath.matches() && collectionLabels.containsKey(collectionPath.group(1))) {
      collectionId = collectionPath.group(1);
      templatePath = "/collections/" + COLLECTION_ID + collectionPath.group(2);
    }

    String summary =
        Optional.ofNullable(operation.getSummary())
            .or(() -> Optional.ofNullable(operation.getOperationId()))
            .map(MarkdownSupport::singleLine)
            .map(text -> text.endsWith(".") ? text.substring(0, text.length() - 1) : text)
            .orElse("");
    if (collectionId != null) {
      summary =
          summary
              .replace("'" + collectionId + "'", "'" + COLLECTION_ID + "'")
              .replace("'" + collectionLabels.get(collectionId) + "'", "'" + COLLECTION_ID + "'");
    }

    List<String> parameterKeys = new ArrayList<>();
    List<Parameter> allParameters = new ArrayList<>();
    Optional.ofNullable(pathItem.getParameters()).ifPresent(allParameters::addAll);
    Optional.ofNullable(operation.getParameters()).ifPresent(allParameters::addAll);
    for (Parameter parameter : allParameters) {
      resolve(parameter)
          .filter(resolved -> resolved.getName() != null)
          .ifPresent(resolved -> parameterKeys.add(register(resolved)));
    }

    return new OperationEntry(method, templatePath, summary, collectionId, parameterKeys);
  }

  private Optional<Parameter> resolve(Parameter parameter) {
    if (parameter.get$ref() == null) {
      return Optional.of(parameter);
    }
    String name = parameter.get$ref().substring(parameter.get$ref().lastIndexOf('/') + 1);
    return Optional.ofNullable(openApi.getComponents())
        .map(components -> components.getParameters())
        .map(componentParameters -> componentParameters.get(name));
  }

  /** Registers the parameter by name and location, the first description wins. */
  private String register(Parameter parameter) {
    String key =
        parameter.getName() + " (" + Objects.requireNonNullElse(parameter.getIn(), "") + ")";
    ParameterInfo info =
        parameters.computeIfAbsent(
            key,
            ignore ->
                new ParameterInfo(
                    parameter.getName(),
                    Objects.requireNonNullElse(parameter.getIn(), ""),
                    typeOf(parameter.getSchema()),
                    Optional.ofNullable(parameter.getDescription())
                        .map(MarkdownSupport::toMarkdown)
                        .map(MarkdownSupport::firstSentence)
                        .orElse(""),
                    new LinkedHashSet<>()));
    enumOf(parameter.getSchema()).forEach(info.values()::add);
    return key;
  }

  private static String typeOf(Schema<?> schema) {
    if (schema == null) {
      return "";
    }
    if ("array".equals(schema.getType()) && schema.getItems() != null) {
      return "array of " + typeOf(schema.getItems());
    }
    return Objects.requireNonNullElse(schema.getType(), "");
  }

  private static List<String> enumOf(Schema<?> schema) {
    if (schema == null) {
      return List.of();
    }
    if (schema.getEnum() != null) {
      return schema.getEnum().stream().map(String::valueOf).toList();
    }
    if (schema.getItems() != null && schema.getItems().getEnum() != null) {
      return schema.getItems().getEnum().stream().map(String::valueOf).toList();
    }
    return List.of();
  }

  private String formatOperation(MarkdownWriter markdown, List<OperationEntry> group) {
    OperationEntry first = group.get(0);
    StringBuilder text =
        new StringBuilder("`").append(first.method()).append(' ').append(first.path()).append('`');

    List<String> groupCollections =
        group.stream().map(OperationEntry::collectionId).filter(Objects::nonNull).toList();
    if (!groupCollections.isEmpty() && groupCollections.size() < collectionLabels.size()) {
      text.append(" (")
          .append(markdown.text("markdownForCollections"))
          .append(' ')
          .append(formatCollections(groupCollections))
          .append(')');
    }
    if (!first.summary().isBlank()) {
      text.append(": ").append(first.summary());
    }

    Map<String, List<String>> collectionsByParameter = new LinkedHashMap<>();
    group.forEach(
        entry ->
            entry
                .parameters()
                .forEach(
                    key ->
                        collectionsByParameter
                            .computeIfAbsent(key, ignore -> new ArrayList<>())
                            .add(entry.collectionId())));
    if (!collectionsByParameter.isEmpty()) {
      text.append(". ")
          .append(markdown.text("markdownParameters"))
          .append(": ")
          .append(
              collectionsByParameter.entrySet().stream()
                  .map(
                      parameter ->
                          formatParameterName(
                              markdown, parameter.getKey(), parameter.getValue(), group))
                  .distinct()
                  .collect(Collectors.joining(", ")));
    }
    return text.toString();
  }

  /**
   * A parameter that only some collections of the group have names the collections, or the
   * collections without it if they are fewer.
   */
  private String formatParameterName(
      MarkdownWriter markdown,
      String key,
      List<String> parameterCollections,
      List<OperationEntry> group) {
    String name = "`" + parameters.get(key).name() + "`";
    if (parameterCollections.size() == group.size()) {
      return name;
    }
    List<String> groupCollections =
        group.stream().map(OperationEntry::collectionId).filter(Objects::nonNull).toList();
    if (parameterCollections.size() * 2 > group.size()) {
      return name
          + " ("
          + markdown.text("markdownNotForCollections")
          + " "
          + formatCollections(
              groupCollections.stream().filter(id -> !parameterCollections.contains(id)).toList())
          + ")";
    }
    return name
        + " ("
        + markdown.text("markdownForCollections")
        + " "
        + formatCollections(parameterCollections.stream().filter(Objects::nonNull).toList())
        + ")";
  }

  private static String formatCollections(List<String> ids) {
    return ids.stream().map(id -> "`" + id + "`").collect(Collectors.joining(", "));
  }

  private static String formatParameter(MarkdownWriter markdown, ParameterInfo parameter) {
    StringBuilder text = new StringBuilder("`").append(parameter.name()).append("` (");
    text.append(parameter.in());
    if (!parameter.type().isBlank()) {
      text.append(", ").append(parameter.type());
    }
    text.append(')');
    if (!parameter.description().isBlank()) {
      text.append(": ").append(parameter.description());
    }
    if (!parameter.values().isEmpty() && parameter.values().size() <= MAX_ENUM_VALUES) {
      text.append(parameter.description().isBlank() ? ": " : " ")
          .append(markdown.text("markdownValues"))
          .append(": ")
          .append(
              parameter.values().stream()
                  .sorted(Comparator.naturalOrder())
                  .map(value -> "`" + value + "`")
                  .collect(Collectors.joining(", ")))
          .append('.');
    }
    return text.toString();
  }
}
