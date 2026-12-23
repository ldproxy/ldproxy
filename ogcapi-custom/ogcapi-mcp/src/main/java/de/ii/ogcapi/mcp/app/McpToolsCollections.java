/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.ii.ogcapi.features.core.domain.FeaturesCoreConfiguration;
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders;
import de.ii.ogcapi.features.core.domain.FeaturesCoreQueriesHandler;
import de.ii.ogcapi.features.core.domain.FeaturesQuery;
import de.ii.ogcapi.features.core.domain.ImmutableQueryInputFeatures;
import de.ii.ogcapi.foundation.domain.ApiRequestAuthorizer;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter;
import de.ii.ogcapi.foundation.domain.Profile;
import de.ii.ogcapi.foundation.domain.QueryParameterSet;
import de.ii.ogcapi.mcp.domain.McpConfiguration;
import de.ii.ogcapi.mcp.domain.McpTool;
import de.ii.xtraplatform.base.domain.AppContext;
import de.ii.xtraplatform.features.domain.FeatureProvider;
import de.ii.xtraplatform.features.domain.FeatureQuery;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.media.Schema;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** The features of the collections, a tool per collection. */
final class McpToolsCollections implements McpToolSource {

  static final String PREFIX = "collection_";

  // the query parameters of the features that are arguments of a tool, besides the queryables
  private static final List<String> PARAMETERS =
      List.of(
          "bbox",
          "datetime",
          "ids",
          "limit",
          "offset",
          "sortby",
          "properties",
          McpToolUtils.EXCLUDE_PROPERTIES,
          "filter",
          "zoom-level",
          "crs");

  private final AppContext appContext;
  private final ExtensionRegistry extensionRegistry;
  private final FeaturesCoreProviders providers;
  private final FeaturesQuery ogcApiFeaturesQuery;
  private final FeaturesCoreQueriesHandler featuresCoreQueriesHandler;
  private final ApiRequestAuthorizer apiRequestAuthorizer;
  private final ObjectMapper mcpObjectMapper;
  // the tools per collection behind the generic tools, by API id
  private final Map<String, CachedTools> collectionTools = new ConcurrentHashMap<>();

  McpToolsCollections(
      AppContext appContext,
      ExtensionRegistry extensionRegistry,
      FeaturesCoreProviders providers,
      FeaturesQuery ogcApiFeaturesQuery,
      FeaturesCoreQueriesHandler featuresCoreQueriesHandler,
      ApiRequestAuthorizer apiRequestAuthorizer,
      ObjectMapper mcpObjectMapper) {
    this.appContext = appContext;
    this.extensionRegistry = extensionRegistry;
    this.providers = providers;
    this.ogcApiFeaturesQuery = ogcApiFeaturesQuery;
    this.featuresCoreQueriesHandler = featuresCoreQueriesHandler;
    this.apiRequestAuthorizer = apiRequestAuthorizer;
    this.mcpObjectMapper = mcpObjectMapper;
  }

  @Override
  public String getPrefix() {
    return PREFIX;
  }

  @Override
  public List<McpTool> getTools(OgcApi api, McpConfiguration configuration) {
    if (McpGenericCollectionTools.isGeneric(configuration)) {
      Map<String, McpTool> tools = collectionTools(api, configuration);
      return McpGenericCollectionTools.tools(
          api.getData(), configuration, tools, collectionsWithGeometry(api, tools.keySet()));
    }
    return McpToolUtils.filterAndCreateCollections(
        configuration, api, extensionRegistry, providers, PARAMETERS);
  }

  /**
   * The tools per collection behind the generic tools, by collection id. All queryables are
   * arguments, the generic query tool accepts each of them. They are kept until the API changes. If
   * there are none, this is not kept, the definition of the features endpoint is empty while the
   * endpoint is not available, for example while its feature provider is starting.
   */
  private Map<String, McpTool> collectionTools(OgcApi api, McpConfiguration configuration) {
    String cacheKey = api.getId() + "/" + api.getData().getStableHash();
    CachedTools cached = collectionTools.get(api.getId());
    if (Objects.nonNull(cached) && cached.cacheKey().equals(cacheKey)) {
      return cached.tools();
    }
    Map<String, McpTool> byId =
        McpToolUtils.filterAndCreateCollections(
                configuration, api, extensionRegistry, providers, PARAMETERS, false)
            .stream()
            .collect(
                Collectors.toMap(tool -> tool.getId().substring(PREFIX.length()), tool -> tool));
    // in the order of the collections of the API
    Map<String, McpTool> tools = new LinkedHashMap<>();
    api.getData().getCollections().keySet().stream()
        .filter(byId::containsKey)
        .forEach(collectionId -> tools.put(collectionId, byId.get(collectionId)));
    if (!tools.isEmpty()) {
      collectionTools.put(
          api.getId(), new CachedTools(cacheKey, Collections.unmodifiableMap(tools)));
    }
    return tools;
  }

  private Set<String> collectionsWithGeometry(OgcApi api, Set<String> collectionIds) {
    return collectionIds.stream()
        .filter(
            collectionId ->
                !McpToolUtils.geometryProperties(
                        providers, api.getData(), api.getData().getCollections().get(collectionId))
                    .isEmpty())
        .collect(Collectors.toSet());
  }

  private record CachedTools(String cacheKey, Map<String, McpTool> tools) {}

  // the maximum page size can differ between the collections
  @Override
  public Optional<Integer> getMaximumLimit(
      OgcApi api, McpTool tool, Map<String, Object> arguments) {
    boolean isGeneric =
        api.getData()
            .getExtension(McpConfiguration.class)
            .filter(McpGenericCollectionTools::isGeneric)
            .isPresent();
    String collectionId =
        isGeneric
            ? String.valueOf(arguments.get(McpGenericCollectionTools.COLLECTION))
            : tool.getId().substring(PREFIX.length());
    return api.getData()
        .getCollectionData(collectionId)
        .flatMap(collection -> collection.getExtension(FeaturesCoreConfiguration.class))
        .map(FeaturesCoreConfiguration::getMaximumPageSize);
  }

  @Override
  @SuppressWarnings("unchecked")
  public Map<String, Object> call(
      OgcApi api,
      McpTool tool,
      Map<String, Object> arguments,
      Optional<ApiRequestContext> mcpRequest)
      throws IOException {
    McpConfiguration configuration =
        api.getData().getExtension(McpConfiguration.class).orElseThrow();
    if (McpGenericCollectionTools.isGeneric(configuration)) {
      return callGeneric(api, configuration, tool, arguments, mcpRequest);
    }
    String collectionId = tool.getId().substring(PREFIX.length());
    McpInternalRequests.checkArguments(
        tool,
        arguments,
        Optional.of(
            "Other queryables of the collection can be used in the argument 'filter', see its"
                + " description."));
    String result = handleCollectionQuery(api, mcpRequest, tool, collectionId, arguments);

    return McpServerImpl.forToolResult(mcpObjectMapper.readValue(result, Map.class));
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> callGeneric(
      OgcApi api,
      McpConfiguration configuration,
      McpTool tool,
      Map<String, Object> arguments,
      Optional<ApiRequestContext> mcpRequest)
      throws IOException {
    Map<String, McpTool> tools = collectionTools(api, configuration);
    McpTool collectionTool =
        McpGenericCollectionTools.collectionTool(
            tools, arguments.get(McpGenericCollectionTools.COLLECTION));
    String collectionId = collectionTool.getId().substring(PREFIX.length());

    if (McpGenericCollectionTools.DESCRIBE.equals(tool.getId())) {
      return McpGenericCollectionTools.describe(
          api, configuration, collectionId, collectionTool, this::toJsonSchema);
    }

    Map<String, Object> collectionArguments =
        McpGenericCollectionTools.withoutCollection(arguments);
    McpInternalRequests.checkArguments(
        collectionTool,
        collectionArguments,
        Optional.of(
            "The queryables differ between the collections, "
                + McpGenericCollectionTools.DESCRIBE
                + " lists them."));
    String result =
        handleCollectionQuery(api, mcpRequest, collectionTool, collectionId, collectionArguments);

    return McpServerImpl.forToolResult(mcpObjectMapper.readValue(result, Map.class));
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> toJsonSchema(Schema<?> schema) {
    try {
      return McpSchemaVersions.toJsonSchema2020(
          mcpObjectMapper.readValue(Json.pretty(schema), Map.class));
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  // the default of the argument exclude-properties in the tool definition
  private static Object argumentDefault(McpTool tool) {
    Map<String, Schema> arguments = tool.getInputSchema().getProperties();
    Schema<?> argument =
        Objects.nonNull(arguments) ? arguments.get(McpToolUtils.EXCLUDE_PROPERTIES) : null;
    return Objects.nonNull(argument) ? argument.getDefault() : null;
  }

  /**
   * The arguments of a call with the default of exclude-properties in the tool definition, if the
   * call selects no properties itself and the default differs from the one of the query parameter,
   * which the query applies anyway; it differs if the geometry is only returned on request (see
   * McpToolUtils.withGeometryExcluded). The default applies to the query only: the links in the
   * result are written from the arguments of the call, see handleCollectionQuery.
   */
  static Map<String, Object> withDefaultExclusions(
      Map<String, Object> arguments, Object argumentDefault, Object parameterDefault) {
    if (Objects.nonNull(arguments.get("properties"))
        || Objects.nonNull(arguments.get(McpToolUtils.EXCLUDE_PROPERTIES))
        || Objects.isNull(argumentDefault)
        || argumentDefault.equals(parameterDefault)) {
      return arguments;
    }
    Map<String, Object> withDefault = new LinkedHashMap<>(arguments);
    withDefault.put(McpToolUtils.EXCLUDE_PROPERTIES, argumentDefault);
    return withDefault;
  }

  private String handleCollectionQuery(
      OgcApi api,
      Optional<ApiRequestContext> mcpRequest,
      McpTool tool,
      String collectionId,
      Map<String, Object> parameters) {
    OgcApiDataV2 apiData = api.getData();
    List<OgcApiQueryParameter> queryParameters = tool.getQueryParameters();

    Map<String, Object> withDefaults =
        withDefaultExclusions(
            parameters,
            argumentDefault(tool),
            queryParameters.stream()
                .filter(param -> McpToolUtils.EXCLUDE_PROPERTIES.equals(param.getName()))
                .findFirst()
                .map(param -> param.getSchema(apiData, collectionId))
                .map(Schema::getDefault)
                .orElse(null));
    Map<String, String> stringParams =
        McpInternalRequests.queryParameterValues(
            withDefaults, queryParameters, param -> param.getSchema(apiData, collectionId));
    McpInternalRequests.checkValues(apiData, collectionId, queryParameters, stringParams);
    // the default exclusions of the tool apply to the result of the tool only; the links in the
    // result are written from the arguments of the call, so they return what the HTTP API returns
    // by default, for example the geometry for a map
    Map<String, String> linkParams =
        withDefaults == parameters
            ? stringParams
            : McpInternalRequests.queryParameterValues(
                parameters, queryParameters, param -> param.getSchema(apiData, collectionId));

    QueryParameterSet parameterSet = QueryParameterSet.of(queryParameters, stringParams);

    FeatureTypeConfigurationOgcApi collectionData = apiData.getCollections().get(collectionId);
    parameterSet = parameterSet.evaluate(api, Optional.of(collectionData));

    FeatureProvider featureProvider = providers.getFeatureProviderOrThrow(apiData, collectionData);

    FeaturesCoreConfiguration coreConfiguration =
        collectionData
            .getExtension(FeaturesCoreConfiguration.class)
            .filter(ExtensionConfiguration::isEnabled)
            .filter(
                cfg ->
                    cfg.getItemType().orElse(FeaturesCoreConfiguration.ItemType.feature)
                        != FeaturesCoreConfiguration.ItemType.unknown)
            .orElseThrow(
                () ->
                    new NotFoundException(
                        String.format(
                            "Features are not supported in collection '%s'.", collectionId)));

    // the same permissions as a request to the features of the collection; the query is derived
    // from the parameters of the request that is returned, a policy may have added some
    ApiRequestContext requestContext =
        McpInternalRequests.internalRequest(
                appContext, api, mcpRequest, linkParams, "collections", collectionId, "items")
            .method("GET")
            .mediaType(McpInternalRequests.GEOJSON)
            .alternateMediaTypes(
                McpInternalRequests.alternateMediaTypes(tool, McpInternalRequests.GEOJSON))
            .queryParameterSet(parameterSet)
            .build();
    requestContext =
        McpInternalRequests.authorize(apiRequestAuthorizer, tool, requestContext, Optional.empty());
    parameterSet = requestContext.getQueryParameterSet();

    int defaultPageSize = coreConfiguration.getDefaultPageSize();

    FeatureQuery query =
        ogcApiFeaturesQuery.requestToFeatureQuery(
            apiData,
            collectionData,
            coreConfiguration.getDefaultEpsgCrs(),
            coreConfiguration.getCoordinatePrecision(),
            defaultPageSize,
            parameterSet,
            false);

    FeaturesCoreQueriesHandler.QueryInputFeatures queryInput =
        new ImmutableQueryInputFeatures.Builder()
            .collectionId(collectionId)
            .query(query)
            .featureProvider(featureProvider)
            .defaultCrs(coreConfiguration.getDefaultEpsgCrs())
            .defaultPageSize(Optional.of(defaultPageSize))
            .profiles(Profile.of(extensionRegistry, ProfileRelAsKeyTitle.ID))
            .sendResponseAsStream(false)
            .build();

    try (Response response =
        featuresCoreQueriesHandler.handle(
            FeaturesCoreQueriesHandler.Query.FEATURES, queryInput, requestContext)) {

      Object entity = response.getEntity();

      return entity instanceof byte[] ? new String((byte[]) entity) : "";
    }
  }
}
