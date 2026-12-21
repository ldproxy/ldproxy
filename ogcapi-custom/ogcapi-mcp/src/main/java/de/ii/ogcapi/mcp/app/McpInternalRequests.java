/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app;

import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.ApiOperation;
import de.ii.ogcapi.foundation.domain.ApiRequestAuthorizer;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.ImmutableApiMediaType;
import de.ii.ogcapi.foundation.domain.ImmutableStaticRequestContext;
import de.ii.ogcapi.foundation.domain.ListParameterValues;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter;
import de.ii.ogcapi.mcp.domain.McpTool;
import de.ii.xtraplatform.base.domain.AppContext;
import de.ii.xtraplatform.web.domain.URICustomizer;
import io.swagger.v3.oas.models.media.Schema;
import jakarta.ws.rs.core.MediaType;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Helpers for the tools that execute a request to a resource of the API. */
final class McpInternalRequests {

  // the encoding of the features in the result of a tool
  static final ApiMediaType GEOJSON =
      new ImmutableApiMediaType.Builder()
          .type(new MediaType("application", "geo+json"))
          .label("GeoJSON")
          .parameter("json")
          .build();

  private McpInternalRequests() {}

  // the other encodings of the operation of the tool, as in a request to the API; the response then
  // links to them, for example to the HTML page with a map, and its self link keeps the query
  // parameters
  static Set<ApiMediaType> alternateMediaTypes(McpTool tool, ApiMediaType mediaType) {
    return tool.getOperation().flatMap(ApiOperation::getSuccess).stream()
        .flatMap(response -> response.getContent().values().stream())
        .map(ApiMediaTypeContent::getOgcApiMediaType)
        .filter(candidate -> !candidate.type().isCompatible(mediaType.type()))
        .collect(Collectors.toUnmodifiableSet());
  }

  // the context of an internal request to a resource of the API; it is derived from the MCP request
  // like a request to the API (forwarded host and prefix), so the links in the response are the
  // same as in the API; the parameters of the tool call are the query parameters of the request, so
  // that the link to the next page keeps them
  static ImmutableStaticRequestContext.Builder internalRequest(
      AppContext appContext,
      OgcApi api,
      Optional<ApiRequestContext> mcpRequest,
      Map<String, String> parameters,
      String... path) {
    List<String> pathSegments =
        Stream.concat(api.getData().getSubPath().stream(), Arrays.stream(path)).toList();
    ImmutableStaticRequestContext.Builder builder =
        new ImmutableStaticRequestContext.Builder().webContext(appContext).api(api);

    URICustomizer uri =
        mcpRequest
            .map(request -> request.getBaseUriCustomizer().copy())
            .orElseGet(() -> new URICustomizer(api.getUri()))
            .setPathSegments(pathSegments);
    parameters.forEach(uri::setParameter);
    mcpRequest.ifPresent(request -> builder.basePathSegments(request.getBasePathSegments()));

    return builder
        .requestUri(URI.create(uri.toString()))
        .user(mcpRequest.flatMap(ApiRequestContext::getUser));
  }

  // a tool call requires the same permissions as a request to the operation of the tool; a policy
  // may change the request, e.g. add a filter, so the request that is returned is executed
  static ApiRequestContext authorize(
      ApiRequestAuthorizer authorizer,
      McpTool tool,
      ApiRequestContext internalRequest,
      Optional<byte[]> body) {
    return authorizer.checkAuthorization(
        internalRequest,
        tool.getOperation()
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "The MCP tool '%s' has no operation.".formatted(tool.getId()))),
        internalRequest.getUser(),
        body);
  }

  /**
   * Rejects arguments that are not query parameters of the tool. The query parameter set ignores
   * unknown parameters, so a misspelled argument would otherwise return an unfiltered result.
   *
   * @param hint a sentence added to the message, for example where else a value can be given
   */
  static void checkArguments(McpTool tool, Map<String, Object> arguments, Optional<String> hint) {
    Set<String> known =
        tool.getQueryParameters().stream()
            .map(OgcApiQueryParameter::getName)
            .collect(Collectors.toSet());
    List<String> unknown =
        arguments.entrySet().stream()
            .filter(e -> Objects.nonNull(e.getValue()) && !known.contains(e.getKey()))
            .map(Entry::getKey)
            .sorted()
            .toList();
    if (!unknown.isEmpty()) {
      List<String> advertised =
          Objects.nonNull(tool.getInputSchema().getProperties())
              ? List.copyOf(tool.getInputSchema().getProperties().keySet())
              : List.of();
      throw new IllegalArgumentException(
          "Unknown argument%s: %s. The arguments of the tool are: %s.%s"
              .formatted(
                  unknown.size() == 1 ? "" : "s",
                  unknown.stream().map(name -> "'" + name + "'").collect(Collectors.joining(", ")),
                  String.join(", ", advertised),
                  hint.map(text -> " " + text).orElse("")));
    }
    checkExcludedProperties(tool, arguments.get("exclude-properties"));
  }

  /**
   * Rejects names in exclude-properties that are not properties of the objects. The argument does
   * not list the names, the argument properties does (see McpToolUtils.argumentSchema), and the
   * schema validation of the tool call does not check them; the query parameter set would ignore an
   * unknown name.
   */
  static void checkExcludedProperties(McpTool tool, Object excluded) {
    Map<String, Schema> arguments = tool.getInputSchema().getProperties();
    Schema<?> properties = Objects.nonNull(arguments) ? arguments.get("properties") : null;
    if (Objects.isNull(excluded)
        || Objects.isNull(properties)
        || Objects.isNull(properties.getItems())
        || Objects.isNull(properties.getItems().getEnum())) {
      return;
    }
    List<String> names = properties.getItems().getEnum().stream().map(String::valueOf).toList();
    Stream<String> values =
        excluded instanceof List<?> list
            ? list.stream().map(String::valueOf)
            : Arrays.stream(String.valueOf(excluded).split(",")).map(String::trim);
    List<String> unknown = values.filter(value -> !names.contains(value)).distinct().toList();
    if (!unknown.isEmpty()) {
      throw new IllegalArgumentException(
          "Unknown propert%s in exclude-properties: %s. The properties are: %s."
              .formatted(
                  unknown.size() == 1 ? "y" : "ies",
                  unknown.stream().map(name -> "'" + name + "'").collect(Collectors.joining(", ")),
                  String.join(", ", names)));
    }
  }

  /**
   * Rejects values that the API would reject in a request, with the same message. The schema of a
   * tool argument does not always carry the constraints of the query parameter, for example the
   * sort keys of a collection are missing in the generic tool, and a value the API rejects would
   * otherwise reach the provider.
   *
   * @param values the arguments of the call as values of the query parameters
   */
  static void checkValues(
      OgcApiDataV2 apiData,
      String collectionId,
      List<OgcApiQueryParameter> queryParameters,
      Map<String, String> values) {
    values.forEach(
        (name, value) ->
            queryParameters.stream()
                .filter(param -> param.getName().equals(name))
                .findFirst()
                .flatMap(
                    param -> param.validate(apiData, Optional.of(collectionId), List.of(value)))
                .ifPresent(
                    message -> {
                      throw new IllegalArgumentException(message);
                    }));
  }

  // the arguments of a tool call as the values of query parameters
  static Map<String, String> queryParameterValues(
      Map<String, Object> arguments,
      List<OgcApiQueryParameter> queryParameters,
      Function<OgcApiQueryParameter, Schema<?>> schemaOf) {
    return arguments.entrySet().stream()
        .filter(e -> Objects.nonNull(e.getValue()))
        .collect(
            Collectors.toMap(
                Entry::getKey,
                e -> {
                  Schema<?> schema =
                      queryParameters.stream()
                          .filter(p -> p.getName().equals(e.getKey()))
                          .findFirst()
                          .map(schemaOf)
                          .orElse(null);
                  return parseParameterValue(schema, e.getValue());
                }));
  }

  private static String parseParameterValue(Schema<?> schema, Object value) {
    // a list is passed as in a request, also for a parameter that takes one value: the validation
    // of the parameter then says how to select several values
    if (value instanceof List<?> list) {
      // a comma separates the items, a comma within an item is kept as an encoded comma
      return list.stream()
          .map(item -> item.toString().replace(',', ListParameterValues.ENCODED_COMMA))
          .collect(Collectors.joining(","));
    }
    if (schema != null && "array".equals(schema.getType())) {
      if (value instanceof String str) {
        return str.replaceAll("^\\[|\\]$", "");
      }
    }
    return value.toString();
  }
}
