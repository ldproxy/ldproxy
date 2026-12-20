/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.search.app;

import static de.ii.ogcapi.features.core.domain.FeaturesCoreQueriesHandler.GROUP_DATA_READ;

import com.github.azahnen.dagger.annotations.AutoBind;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import de.ii.ogcapi.collections.domain.ImmutableOgcApiResourceData;
import de.ii.ogcapi.common.domain.async.AsyncResponses;
import de.ii.ogcapi.features.core.domain.EndpointRequiresFeatures;
import de.ii.ogcapi.features.core.domain.FeatureFormatExtension;
import de.ii.ogcapi.features.core.domain.FeaturesCoreConfiguration;
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders;
import de.ii.ogcapi.features.search.domain.ImmutableQueryExpression;
import de.ii.ogcapi.features.search.domain.ImmutableQueryInputQuery;
import de.ii.ogcapi.features.search.domain.QueryExpression;
import de.ii.ogcapi.features.search.domain.SearchConfiguration;
import de.ii.ogcapi.features.search.domain.SearchJob;
import de.ii.ogcapi.features.search.domain.SearchQueriesHandler;
import de.ii.ogcapi.features.search.domain.SearchQueriesHandler.Query;
import de.ii.ogcapi.features.search.domain.SearchQueriesHandler.QueryInputQuery;
import de.ii.ogcapi.foundation.domain.ApiEndpointDefinition;
import de.ii.ogcapi.foundation.domain.ApiExtensionHealth;
import de.ii.ogcapi.foundation.domain.ApiHeader;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.ApiOperation;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.ClassSchemaCache;
import de.ii.ogcapi.foundation.domain.ConformanceClass;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.FormatExtension;
import de.ii.ogcapi.foundation.domain.HeaderPrefer;
import de.ii.ogcapi.foundation.domain.HttpMethods;
import de.ii.ogcapi.foundation.domain.ImmutableApiEndpointDefinition;
import de.ii.ogcapi.foundation.domain.ImmutableApiMediaType;
import de.ii.ogcapi.foundation.domain.ImmutableApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter;
import de.ii.xtraplatform.base.domain.auth.User;
import de.ii.xtraplatform.base.domain.resiliency.Volatile2;
import de.ii.xtraplatform.blobs.domain.ResourceStore;
import de.ii.xtraplatform.entities.domain.ImmutableValidationResult;
import de.ii.xtraplatform.entities.domain.ValidationResult;
import de.ii.xtraplatform.entities.domain.ValidationResult.MODE;
import de.ii.xtraplatform.xtralink.domain.Jobs;
import io.dropwizard.auth.Auth;
import io.swagger.v3.oas.models.media.Schema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @title Ad-hoc Query
 * @path search
 * @langEn Execute an ad-hoc query
 * @langDe Eine Ad-hoc-Query ausführen
 * @ref:formats {@link de.ii.ogcapi.features.core.domain.FeatureFormatExtension}
 */
@Singleton
@AutoBind
public class EndpointAdHocQuery extends EndpointRequiresFeatures
    implements ConformanceClass, ApiExtensionHealth {

  private static final List<String> TAGS = ImmutableList.of("Discover and execute queries");
  private static final ApiMediaType REQUEST_MEDIA_TYPE =
      new ImmutableApiMediaType.Builder()
          .type(MediaType.APPLICATION_JSON_TYPE)
          .label("JSON")
          .parameter("json")
          .build();

  private final SearchQueriesHandler queryHandler;
  private final FeaturesCoreProviders providers;
  private final Schema<?> schema;
  private final Map<String, Schema<?>> referencedSchemas;
  private final Jobs jobs;
  private final ResourceStore resultStore;

  @Inject
  public EndpointAdHocQuery(
      ExtensionRegistry extensionRegistry,
      SearchQueriesHandler queryHandler,
      FeaturesCoreProviders providers,
      ClassSchemaCache classSchemaCache,
      Jobs jobs,
      ResourceStore resourceStore) {
    super(extensionRegistry);
    this.queryHandler = queryHandler;
    this.providers = providers;
    this.schema = classSchemaCache.getSchema(QueryExpression.class);
    this.referencedSchemas = classSchemaCache.getReferencedSchemas(QueryExpression.class);
    this.jobs = jobs;
    this.resultStore = resourceStore.with(Jobs.RESOURCE_TYPE, SearchJob.KIND);
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return SearchConfiguration.class;
  }

  @Override
  public ValidationResult onStartup(OgcApi api, MODE apiValidation) {
    ValidationResult result = super.onStartup(api, apiValidation);

    if (apiValidation == MODE.NONE) {
      return result;
    }

    ImmutableValidationResult.Builder builder =
        ImmutableValidationResult.builder().from(result).mode(apiValidation);

    return builder.build();
  }

  @Override
  public List<? extends FormatExtension> getResourceFormats() {
    if (formats == null) {
      // Search responses may mix collections, so only formats that can represent a heterogeneous
      // feature collection are offered (excludes fixed-schema formats such as CSV / FlatGeobuf).
      formats =
          extensionRegistry.getExtensionsForType(FeatureFormatExtension.class).stream()
              .filter(FeatureFormatExtension::supportsHeterogeneousFeatureCollections)
              .collect(Collectors.toList());
    }
    return formats;
  }

  @Override
  public Map<MediaType, ApiMediaTypeContent> getRequestContent(OgcApiDataV2 apiData) {
    return ImmutableMap.of(
        REQUEST_MEDIA_TYPE.type(),
        new ImmutableApiMediaTypeContent.Builder()
            .ogcApiMediaType(REQUEST_MEDIA_TYPE)
            .schema(schema)
            .schemaRef(QueryExpression.SCHEMA_REF)
            .referencedSchemas(referencedSchemas)
            .build());
  }

  public Map<MediaType, ApiMediaTypeContent> getFeatureContent(
      List<? extends FormatExtension> formats,
      OgcApiDataV2 apiData,
      Optional<String> collectionId,
      boolean featureCollection) {
    return formats.stream()
        .filter(f -> f instanceof FeatureFormatExtension)
        .map(f -> (FeatureFormatExtension) f)
        .filter(
            f ->
                collectionId
                    .map(s -> f.isEnabledForApi(apiData, s))
                    .orElseGet(() -> f.isEnabledForApi(apiData)))
        .map(f -> f.getFeatureContent(apiData, collectionId, featureCollection))
        .filter(Objects::nonNull)
        .collect(Collectors.toMap(c -> c.getOgcApiMediaType().type(), c -> c));
  }

  @Override
  protected ApiEndpointDefinition computeDefinition(OgcApiDataV2 apiData) {
    ImmutableApiEndpointDefinition.Builder definitionBuilder =
        new ImmutableApiEndpointDefinition.Builder()
            .apiEntrypoint("search")
            .sortPriority(ApiEndpointDefinition.SORT_PRIORITY_SEARCH_AD_HOC);
    String path = "/search";
    HttpMethods method = HttpMethods.POST;
    List<OgcApiQueryParameter> queryParameters =
        getQueryParameters(extensionRegistry, apiData, path, method);
    List<ApiHeader> headers = getHeaders(extensionRegistry, apiData, path, method);
    String operationSummary = "execute an ad-hoc query";
    String description =
        "An ad-hoc query expression is expressed as a JSON object. The query expression object "
            + "can describe a single query (the properties \"collections\", \"filter\", "
            + "\"properties\", \"excludeProperties\" and \"sortby\" are members of the query "
            + "expression object) or multiple queries (a \"queries\" member with an array of query "
            + "objects is present) in a single request. The members \"title\", \"description\", "
            + "\"filterCrs\", \"filterOperator\", \"crs\", \"verticalCrs\", \"profiles\", "
            + "\"maxAllowableOffset\" and \"deduplicate\" are always members of the query "
            + "expression object and apply to all queries.\n"
            + "<p>For each query:</p>"
            + "<ul><li>The value of \"collections\" is an array with one item, the identifier of "
            + "the collection to query.\n"
            + "<li>The value of \"filter\" is a CQL2 JSON filter expression.\n"
            + "<li>The value of \"properties\" is an array with the names of properties to include "
            + "in the response.\n"
            + "<li>The value of \"excludeProperties\" is an array with the names of properties to "
            + "exclude from the response. The properties that are selected by \"properties\" (all "
            + "properties, if it is absent) are returned without them.\n"
            + "<li>The value of \"sortby\" is used to sort the features in the response.\n"
            + "<li>The value of \"resultSets\" is an object that declares named result sets. Each "
            + "value is an object: if it is empty, the result set consists of the ids of the "
            + "features selected by the query; with a member \"values\" naming a property, it "
            + "consists of the ids referenced by that property of the selected features; with a "
            + "member \"key\", it consists of composite keys, one member per key part, mapping the "
            + "name of the part to the property that holds it. \"resultSet\" with a name is a "
            + "shorthand for a single result set of the selected ids.\n"
            + "<li>A later query selects features that are related to a result set with the CQL2 "
            + "predicate {\"op\": \"inResultSet\", \"args\": [ { \"property\": \"...\" }, "
            + "\"name\" ]} or, for a composite-key result set, {\"op\": \"inResultSetByKey\", "
            + "\"args\": [ { \"&lt;part&gt;\": { \"property\": \"...\" }, ... }, \"name\" ]} in "
            + "its \"filter\". A result set of the selected features can also be consumed by "
            + "geometry with {\"op\": \"inResultSetByGeometry\", \"args\": [ { \"property\": "
            + "\"...\" }, \"name\", { \"tolerance\": 0.02 } ]}: it selects the features whose "
            + "geometry meets the geometry of a feature in the result set within the tolerance.\n"
            + "<li>With \"resultSetOnly\": true, a query only declares its result sets; it "
            + "contributes no features to the response.\n</ul>"
            + "<p>For multiple queries:</p>"
            + "<ul><li>If multiple queries are specified, the results are concatenated. The response "
            + "is a single feature collection. The feature ids in the response to a "
            + "multi-collection query must be unique. Since the identifier of a feature only has to "
            + "be unique per collection, they need to be combined with the collection identifier. "
            + "A concatenation with \".\" as the joining character is used (e.g., "
            + "\"apronelement.123456\"). If the feature provider declares that its feature ids are "
            + "globally unique, the ids are not rewritten.\n"
            + "<li>The direct members \"filter\", \"properties\" and \"excludeProperties\" "
            + "represent \"global\" constraints that must be combined with the corresponding member "
            + "in each query. The global and local property selection list are concatenated, the "
            + "global and local exclusion list are unioned and then subtracted from the selection, "
            + "and the global and local filters are combined using the logical operator specified "
            + "by the \"filterOperator\" member (\"AND\" or \"OR\", the default is \"AND\").\n"
            + "<li>The global member \"filter\" must only reference queryables that are common to "
            + "all collections being queried.\n"
            + "<li>The global member \"properties\" must only reference presentables that are "
            + "common to all collections being queried.\n"
            + "<li>The global member \"excludeProperties\" may reference a presentable that only "
            + "some of the collections being queried have; a name that none of them has is an "
            + "error.\n"
            + "<li>With \"deduplicate\": true, a feature that is selected by more than one query is "
            + "only included in the response once.\n</ul>"
            + "<p>General remarks:</p>"
            + "<ul><li>A \"title\" and \"description\" for the query expression can be added. "
            + "Providing both is strongly recommended to explain the query to users.\n"
            + "<li>Ad-hoc queries are not paged: all matching features are returned, the "
            + "\"limit\" and \"offset\" members have no effect and \"supportPaging\": true is "
            + "rejected. The server may cap the number of features per query. The response is "
            + "returned with a \"Content-Disposition: attachment\" header and HTML is not "
            + "supported.\n"
            + "<li>The value of \"filterCrs\" is the URI of the coordinate reference system of the "
            + "coordinates in all filters of the query expression. The default is "
            + "\"http://www.opengis.net/def/crs/OGC/1.3/CRS84\".\n"
            + "<li>The values of \"crs\" and \"verticalCrs\" are the URIs of the coordinate "
            + "reference systems of the coordinates in the response. If \"verticalCrs\" is "
            + "specified, \"crs\" must be specified, too, and be a horizontal 2D coordinate "
            + "reference system.\n"
            + "<li>The value of \"profiles\" is an array of profile identifiers, as in the query "
            + "parameter \"profile\" of the features resources (e.g., \"rel-as-link\" or "
            + "\"val-as-title\"). The profiles are negotiated for each queried collection and the "
            + "output format. A profile that selects the coordinate reference system of the "
            + "response is only used if \"crs\" is absent.\n"
            + "<li>The value of \"maxAllowableOffset\" simplifies all geometries in the response "
            + "with the Douglas-Peucker algorithm. It is the maximum distance between the original "
            + "and the simplified geometry, in the units of the coordinate reference system of the "
            + "response.\n"
            + "<li>\"sortby\" will only apply per query. A global \"sortby\" would require that "
            + "the results of all queries are compiled first and then the combined result set is "
            + "sorted. This would not support \"streaming\" the response.</ul>";
    Optional<String> operationDescription = Optional.of(description);
    ImmutableOgcApiResourceData.Builder resourceBuilder =
        new ImmutableOgcApiResourceData.Builder().path(path);
    Map<MediaType, ApiMediaTypeContent> requestContent = getRequestContent(apiData);
    Map<MediaType, ApiMediaTypeContent> responseContent =
        getFeatureContent(getResourceFormats(), apiData, Optional.empty(), true);
    ApiOperation.of(
            requestContent,
            responseContent,
            queryParameters,
            headers,
            operationSummary,
            operationDescription,
            Optional.empty(),
            getOperationId("getAdhocQuery"),
            GROUP_DATA_READ,
            TAGS,
            SearchBuildingBlock.MATURITY,
            SearchBuildingBlock.SPEC)
        .map(operation -> AsyncResponses.withAccepted(operation, isAsync(apiData)))
        .ifPresent(operation -> resourceBuilder.putOperations(method.toString(), operation));
    definitionBuilder.putResources(path, resourceBuilder.build());

    return definitionBuilder.build();
  }

  @POST
  @Path("/")
  public Response getAdhocQuery(
      @Auth Optional<User> optionalUser,
      @HeaderParam("Prefer") List<String> prefer,
      @Context OgcApi api,
      @Context ApiRequestContext requestContext,
      @Context HttpServletRequest request,
      InputStream requestBody) {

    OgcApiDataV2 apiData = api.getData();
    ensureSupportForFeatures(apiData);

    QueryExpression query;
    try {
      query = QueryExpression.of(requestBody);
    } catch (IOException e) {
      // the message of the cause is added to the response
      throw new IllegalArgumentException("The content of the query expression is invalid", e);
    }

    // ad-hoc queries are submitted via POST and have no addressable GET resource, so they cannot
    // offer paging links; paging is not supported and the result is always single-shot
    if (query.getSupportPaging().orElse(false)) {
      throw new IllegalArgumentException(
          "Paging is not supported for ad-hoc queries; there is no addressable resource to page "
              + "through. Use a stored query for paging, or set \"supportPaging\" to false.");
    }
    query = new ImmutableQueryExpression.Builder().from(query).supportPaging(false).build();

    FeaturesCoreConfiguration coreConfiguration =
        apiData.getExtension(FeaturesCoreConfiguration.class).orElseThrow();

    QueryInputQuery queryInput =
        new ImmutableQueryInputQuery.Builder()
            .from(getGenericQueryInput(apiData))
            .query(query)
            .featureProvider(providers.getFeatureProviderOrThrow(apiData))
            .defaultCrs(coreConfiguration.getDefaultEpsgCrs())
            .minimumPageSize(Optional.ofNullable(coreConfiguration.getMinimumPageSize()))
            .defaultPageSize(Optional.ofNullable(coreConfiguration.getDefaultPageSize()))
            .maximumPageSize(Optional.ofNullable(coreConfiguration.getMaximumPageSize()))
            .allLinksAreLocal(
                api.getData()
                    .getExtension(SearchConfiguration.class)
                    .map(SearchConfiguration::getAllLinksAreLocal)
                    .orElse(false))
            .isStoredQuery(false)
            .build();

    if (HeaderPrefer.containsToken(prefer, "respond-async") && isAsync(apiData)) {
      // an invalid query is rejected before a job is created, as by a synchronous request
      queryHandler.validate(queryInput, requestContext);
      return SearchAsync.submit(jobs, resultStore, requestContext, prefer, query, false);
    }

    return queryHandler.handle(Query.QUERY, queryInput, requestContext);
  }

  @Override
  public List<String> getConformanceClassUris(OgcApiDataV2 apiData) {
    return ImmutableList.of(
        "http://www.opengis.net/spec/ogcapi-features-10/0.0/conf/adhoc-query",
        "http://www.opengis.net/spec/ogcapi-features-10/0.0/conf/query-expression-json");
  }

  @Override
  public Set<Volatile2> getVolatiles(OgcApiDataV2 apiData) {
    return Set.of(queryHandler, providers.getFeatureProviderOrThrow(apiData));
  }

  private static boolean isAsync(OgcApiDataV2 apiData) {
    return apiData
        .getExtension(SearchConfiguration.class)
        .map(SearchConfiguration::isAsync)
        .orElse(false);
  }
}
