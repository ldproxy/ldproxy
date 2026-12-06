/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.processes.features.app;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.ii.ogcapi.common.domain.QueryParameterProfile;
import de.ii.ogcapi.features.core.domain.FeaturesCoreConfiguration;
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders;
import de.ii.ogcapi.features.core.domain.FeaturesCoreQueriesHandler;
import de.ii.ogcapi.features.core.domain.FeaturesQuery;
import de.ii.ogcapi.features.core.domain.ImmutableQueryInputFeatures;
import de.ii.ogcapi.features.core.domain.UnknownProperties;
import de.ii.ogcapi.features.search.domain.ImmutableQueryExpression;
import de.ii.ogcapi.features.search.domain.ImmutableQueryInputQuery;
import de.ii.ogcapi.features.search.domain.ImmutableSingleQuery;
import de.ii.ogcapi.features.search.domain.QueryExpression;
import de.ii.ogcapi.features.search.domain.SearchConfiguration;
import de.ii.ogcapi.features.search.domain.SearchQueriesHandler;
import de.ii.ogcapi.features.search.domain.StoredQueryExpression;
import de.ii.ogcapi.features.search.domain.StoredQueryRepository;
import de.ii.ogcapi.features.search.domain.StoredQueryResolution;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.EndpointExtension;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.ImmutableApiMediaType;
import de.ii.ogcapi.foundation.domain.ImmutableStaticRequestContext;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter;
import de.ii.ogcapi.foundation.domain.Profile;
import de.ii.ogcapi.foundation.domain.QueryParameterSet;
import de.ii.xtraplatform.base.domain.AppContext;
import de.ii.xtraplatform.cql.domain.And;
import de.ii.xtraplatform.cql.domain.Bbox;
import de.ii.xtraplatform.cql.domain.Cql;
import de.ii.xtraplatform.cql.domain.Cql2Expression;
import de.ii.xtraplatform.cql.domain.CqlParseException;
import de.ii.xtraplatform.cql.domain.In;
import de.ii.xtraplatform.cql.domain.Property;
import de.ii.xtraplatform.cql.domain.SIntersects;
import de.ii.xtraplatform.cql.domain.Scalar;
import de.ii.xtraplatform.cql.domain.ScalarLiteral;
import de.ii.xtraplatform.cql.domain.SpatialLiteral;
import de.ii.xtraplatform.crs.domain.CrsTransformer;
import de.ii.xtraplatform.crs.domain.CrsTransformerFactory;
import de.ii.xtraplatform.crs.domain.EpsgCrs;
import de.ii.xtraplatform.crs.domain.OgcCrs;
import de.ii.xtraplatform.features.domain.FeatureProvider;
import de.ii.xtraplatform.features.domain.FeatureQuery;
import de.ii.xtraplatform.features.domain.FeatureSchema;
import de.ii.xtraplatform.features.domain.ImmutableFeatureQuery;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.StreamingOutput;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.stream.Collectors;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;

/**
 * The selection of the features of a process, the input {@code source}: the features of collections
 * with query parameters of {@code /collections/{collectionId}/items}, or the features of a stored
 * query. The features are read with the queries of the API in the internal {@link
 * FeatureRecordsFormat}, in the native coordinate reference system and limited to the properties
 * that the process needs.
 */
class FeatureSelection {

  static final String INPUT_SOURCE = "source";

  // the parameters that select a page, the properties, the coordinate reference system or the
  // format, and those that only shape or debug a response; the process decides these
  private static final Set<String> IGNORED_PARAMETERS =
      Set.of(
          "pretty",
          "debug",
          "pipeline-skip",
          "f",
          "limit",
          "offset",
          "properties",
          "exclude-properties",
          "crs",
          "sortby",
          "profile",
          "skipgeometry",
          "maxallowableoffset",
          "zoom-level");

  // the parameters that are not accepted in a selection: the permissions are those of the execution
  // request, not of a token in a source
  private static final Set<String> REJECTED_PARAMETERS = Set.of("access_token");

  private static final String FILTER = "filter";
  private static final String FILTER_LANG = "filter-lang";

  // the parameters of a collection source that shape the features that a process returns
  private static final Set<String> OUTPUT_PARAMETERS =
      Set.of("properties", "exclude-properties", "profile");

  // the most stored queries that the message on a parameter of a stored query names
  private static final int MAX_NAMED_QUERIES = 3;

  private static final ApiMediaType GEOJSON =
      new ImmutableApiMediaType.Builder()
          .type(new MediaType("application", "geo+json"))
          .label("GeoJSON")
          .parameter("json")
          .build();

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private final AppContext appContext;
  private final ExtensionRegistry extensionRegistry;
  private final FeaturesCoreProviders providers;
  private final FeaturesQuery featuresQuery;
  private final FeaturesCoreQueriesHandler featuresHandler;
  private final SearchQueriesHandler searchHandler;
  private final StoredQueryResolution storedQueryResolution;
  private final StoredQueryRepository storedQueryRepository;
  private final CrsTransformerFactory crsTransformerFactory;
  private final Cql cql;

  FeatureSelection(
      AppContext appContext,
      ExtensionRegistry extensionRegistry,
      FeaturesCoreProviders providers,
      FeaturesQuery featuresQuery,
      FeaturesCoreQueriesHandler featuresHandler,
      SearchQueriesHandler searchHandler,
      StoredQueryResolution storedQueryResolution,
      StoredQueryRepository storedQueryRepository,
      CrsTransformerFactory crsTransformerFactory,
      Cql cql) {
    this.appContext = appContext;
    this.extensionRegistry = extensionRegistry;
    this.providers = providers;
    this.featuresQuery = featuresQuery;
    this.featuresHandler = featuresHandler;
    this.searchHandler = searchHandler;
    this.storedQueryResolution = storedQueryResolution;
    this.storedQueryRepository = storedQueryRepository;
    this.crsTransformerFactory = crsTransformerFactory;
    this.cql = cql;
  }

  /**
   * A checked selection, ready to run.
   *
   * @param collections the collections that the features are read from; with a source of several
   *     collections, only those in which the conditions can select features
   * @param outputParameters the parameters of a collection source that shape the features that a
   *     process returns, see {@link #features}
   * @param sourceCollections the collections of the source
   */
  record Selection(
      OgcApi api,
      List<String> collections,
      Map<String, QueryParameterSet> itemsParameters,
      Optional<StoredQueryResolution.Resolved> storedQuery,
      Map<String, String> outputParameters,
      List<String> sourceCollections) {

    boolean isMultiCollection() {
      return sourceCollections.size() > 1;
    }
  }

  /**
   * Parses and checks the input {@code source}.
   *
   * @throws IllegalArgumentException if the input is invalid
   */
  Selection select(OgcApi api, Object input) {
    return select(api, input, Optional.empty());
  }

  /**
   * Parses and checks the input {@code source} with a condition that the features must also meet,
   * on top of the parameters of the source. Only a source of the features of collections takes a
   * condition.
   *
   * @param condition the condition, see {@link #condition}
   * @throws IllegalArgumentException if the input is invalid or a condition is given for a stored
   *     query
   */
  Selection select(OgcApi api, Object input, Optional<Cql2Expression> condition) {
    if (!(input instanceof Map<?, ?> source)) {
      throw new IllegalArgumentException("The input 'source' must be an object.");
    }
    if (source.get("href") instanceof String href) {
      return fromHref(api, href, condition);
    }

    Map<String, String> parameters = parameters(source.get("parameters"));
    Object collection = source.get("collection");
    Object query = source.get("query");
    if (Objects.nonNull(collection) == Objects.nonNull(query)) {
      throw new IllegalArgumentException(
          "The input 'source' must have exactly one of the members 'collection', 'query' and 'href'.");
    }
    if (query instanceof String queryId) {
      noCondition(condition);
      return storedQuery(api, queryId, parameters);
    }
    return items(api, collections(collection), parameters, condition);
  }

  /**
   * Parses a condition on the features: CQL2 text as a string or CQL2 JSON as an object.
   *
   * @throws IllegalArgumentException if the condition is invalid
   */
  Cql2Expression condition(Object value) {
    try {
      if (value instanceof String text) {
        return cql.read(text, Cql.Format.TEXT);
      }
      return cql.read(MAPPER.writeValueAsString(value), Cql.Format.JSON);
    } catch (CqlParseException | JsonProcessingException e) {
      throw new IllegalArgumentException(
          String.format("The filter is invalid. %s", e.getMessage()), e);
    }
  }

  private static void noCondition(Optional<Cql2Expression> condition) {
    if (condition.isPresent()) {
      throw new IllegalArgumentException(
          "A filter of an aggregate needs a source of the features of collections, not of a stored query.");
    }
  }

  // the filter of a collection source AND the condition
  private Optional<Cql2Expression> filter(
      Map<String, String> parameters, Optional<Cql2Expression> condition) {
    Optional<Cql2Expression> filter = filter(parameters);
    if (condition.isEmpty()) {
      return filter;
    }
    return Optional.of(
        filter
            .<Cql2Expression>map(sourceFilter -> And.of(sourceFilter, condition.get()))
            .orElse(condition.get()));
  }

  /**
   * The names of the properties that can be grouped or aggregated in the collections of the
   * selection; geometries are left out, their values are the virtual properties.
   */
  Set<String> properties(Selection selection) {
    Set<String> properties = new LinkedHashSet<>();
    for (String collectionId : selection.sourceCollections()) {
      queryables(selection.api(), collectionId)
          .ifPresent(
              schema ->
                  schema.getAllNestedProperties().stream()
                      .filter(property -> !property.isSpatial())
                      .forEach(property -> properties.add(property.getFullPathAsString())));
    }
    return properties;
  }

  /**
   * The native coordinate reference system of the features, which must be projected for distances
   * and areas.
   *
   * @throws IllegalArgumentException if it is not projected
   */
  CrsTransformer toNative(OgcApi api) {
    EpsgCrs nativeCrs = nativeCrs(api);
    Optional<CrsTransformer> transformer =
        OgcCrs.CRS84.equals(nativeCrs)
            ? Optional.empty()
            : crsTransformerFactory.getTransformer(OgcCrs.CRS84, nativeCrs, true);
    if (transformer.isEmpty() || transformer.get().getTargetUnitEquivalentInMeters() != 1.0) {
      throw new IllegalArgumentException(
          String.format(
              "Distances and areas need a projected coordinate reference system with meters, the features are in %s.",
              nativeCrs.toUriString()));
    }
    return transformer.get();
  }

  /**
   * The transformation from the native, projected coordinate reference system to CRS84.
   *
   * @throws IllegalArgumentException if the native coordinate reference system is not projected
   */
  CrsTransformer fromNative(OgcApi api) {
    toNative(api);
    EpsgCrs nativeCrs = nativeCrs(api);
    return crsTransformerFactory
        .getTransformer(nativeCrs, OgcCrs.CRS84, true)
        .orElseThrow(
            () ->
                new IllegalArgumentException(
                    String.format(
                        "The features cannot be transformed from %s to CRS84.",
                        nativeCrs.toUriString())));
  }

  /**
   * Reads the selected features and passes them to the consumer.
   *
   * @param properties the property paths that the process needs
   * @param geometry whether the process needs the primary geometry
   * @param area the area that the features must intersect, in the native coordinate reference
   *     system; used as a pre-filter of the features of collections, the process checks the
   *     intersection itself
   * @param maximum the maximum number of features, none if empty
   * @return the number of features read, at most {@code maximum + 1}
   * @throws IllegalArgumentException if a query of the selection fails with a client error
   */
  long read(
      Selection selection,
      List<String> properties,
      boolean geometry,
      Optional<Geometry> area,
      OptionalInt maximum,
      Consumer<FeatureRecord> consumer)
      throws IOException {
    long max = maximum.isPresent() ? maximum.getAsInt() : Long.MAX_VALUE;
    // one more than the maximum, to detect a selection with too many features
    int limit = maximum.isPresent() ? maximum.getAsInt() + 1 : Integer.MAX_VALUE;
    long[] count = {0};
    Consumer<FeatureRecord> limited =
        record -> {
          count[0]++;
          if (count[0] <= max) {
            consumer.accept(record);
          }
        };

    if (selection.storedQuery().isPresent()) {
      readStoredQuery(selection, properties, geometry, limit, limited);
    } else {
      // a selection with too many features fails before the features are read
      if (maximum.isPresent()) {
        long matched = 0;
        for (String collectionId : selection.collections()) {
          long collectionCount = countItems(selection, collectionId, area);
          if (collectionCount < 0) {
            matched = -1;
            break;
          }
          matched += collectionCount;
        }
        if (matched > max) {
          return matched;
        }
      }
      for (String collectionId : selection.collections()) {
        if (count[0] > max) {
          break;
        }
        readItems(selection, collectionId, properties, geometry, area, limit, limited);
      }
    }

    return count[0];
  }

  /**
   * Features of a collection as GeoJSON, as returned by {@code /collections/{collectionId}/items}
   * for their ids: the links of a feature are only those of the relations in {@code
   * embeddedFeatureLinkRels}. The parameters {@code properties}, {@code exclude-properties} and
   * {@code profile} of a collection source apply.
   *
   * @param requestedProfiles the profiles that the request of the execution asks for, unless the
   *     source has the parameter {@code profile}
   * @return the features by id; a feature that no longer exists is missing
   * @throws IllegalArgumentException if the query of the features fails with a client error
   */
  @SuppressWarnings("unchecked")
  Map<String, Map<String, Object>> features(
      Selection selection,
      String collectionId,
      List<String> featureIds,
      List<String> requestedProfiles)
      throws IOException {
    OgcApi api = selection.api();
    OgcApiDataV2 apiData = api.getData();
    FeatureTypeConfigurationOgcApi collectionData =
        apiData.getCollectionData(collectionId).orElseThrow();
    FeaturesCoreConfiguration coreConfiguration =
        collectionData.getExtension(FeaturesCoreConfiguration.class).orElseThrow();

    Map<String, String> parameters = new LinkedHashMap<>(selection.outputParameters());
    String path = String.format("/collections/%s/items", collectionId);
    List<OgcApiQueryParameter> definitions = queryParameters(api, path);
    List<String> errors = validate(apiData, Optional.of(collectionId), definitions, parameters);
    if (!errors.isEmpty()) {
      throw new IllegalArgumentException(String.join(" ", errors));
    }
    QueryParameterSet parameterSet =
        QueryParameterSet.of(definitions, parameters).evaluate(api, Optional.of(collectionData));

    // the filter of the parameter ids, which a collection may not offer
    FeatureQuery query =
        ImmutableFeatureQuery.builder()
            .from(
                featuresQuery.requestToFeatureQuery(
                    apiData,
                    collectionData,
                    coreConfiguration.getDefaultEpsgCrs(),
                    coreConfiguration.getCoordinatePrecision(),
                    featureIds.size(),
                    parameterSet,
                    false))
            .addFilters(
                In.of(featureIds.stream().map(id -> (Scalar) ScalarLiteral.of(id)).toList()))
            .limit(featureIds.size())
            .offset(0)
            .build();

    URICustomizer requestUri = new URICustomizer(api.getUri());
    requestUri.appendPathSegments("collections", collectionId, "items");

    FeaturesCoreQueriesHandler.QueryInputFeatures queryInput =
        new ImmutableQueryInputFeatures.Builder()
            .collectionId(collectionId)
            .query(query)
            .profiles(profiles(parameterSet, requestedProfiles))
            .defaultProfilesResource(defaultProfiles(coreConfiguration))
            .featureProvider(providers.getFeatureProviderOrThrow(apiData, collectionData))
            .defaultCrs(coreConfiguration.getDefaultEpsgCrs())
            .defaultPageSize(Optional.of(featureIds.size()))
            .sendResponseAsStream(false)
            .includeBodyLinks(false)
            .shouldAuditLog(false)
            .build();

    ApiRequestContext requestContext =
        new ImmutableStaticRequestContext.Builder()
            .webContext(appContext)
            .api(api)
            .requestUri(URI.create(requestUri.toString()))
            .mediaType(GEOJSON)
            .alternateMediaTypes(Set.of())
            .language(Optional.empty())
            .queryParameterSet(parameterSet)
            .build();

    Map<String, Object> collection;
    try (Response response =
        featuresHandler.handle(
            FeaturesCoreQueriesHandler.Query.FEATURES, queryInput, requestContext)) {
      if (response.getStatus() >= 400) {
        throw new WebApplicationException(
            String.format("The query of the features failed with status %d.", response.getStatus()),
            response.getStatus());
      }
      Object entity = response.getEntity();
      if (entity instanceof StreamingOutput streamingOutput) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        streamingOutput.write(bytes);
        entity = bytes.toByteArray();
      }
      collection = MAPPER.readValue((byte[]) entity, Map.class);
    }

    Map<String, Map<String, Object>> features = new LinkedHashMap<>();
    if (collection.get("features") instanceof List<?> list) {
      for (Object feature : list) {
        if (feature instanceof Map<?, ?> map && Objects.nonNull(map.get("id"))) {
          features.put(String.valueOf(map.get("id")), (Map<String, Object>) map);
        }
      }
    }
    return features;
  }

  // the profiles of the source, else those that the request of the execution asks for
  @SuppressWarnings("unchecked")
  private List<Profile> profiles(QueryParameterSet parameterSet, List<String> requestedProfiles) {
    List<Profile> sourceProfiles =
        (List<Profile>)
            Objects.requireNonNullElse(
                parameterSet.getTypedValues().get(QueryParameterProfile.PROFILE), List.of());
    if (!sourceProfiles.isEmpty() || requestedProfiles.isEmpty()) {
      return sourceProfiles;
    }
    return Profile.of(extensionRegistry, requestedProfiles.toArray(String[]::new));
  }

  // the default profiles of the collection, as for a request of the features
  private List<Profile> defaultProfiles(FeaturesCoreConfiguration coreConfiguration) {
    return extensionRegistry.getExtensionsForType(Profile.class).stream()
        .filter(
            profile ->
                profile
                    .getId()
                    .equals(coreConfiguration.getDefaultProfiles().get(profile.getProfileSet())))
        .toList();
  }

  private Selection items(
      OgcApi api,
      List<String> collections,
      Map<String, String> allParameters,
      Optional<Cql2Expression> condition) {
    Map<String, String> parameters = withoutOutput(allParameters);
    Map<String, QueryParameterSet> parameterSets =
        selectInCollections(api, collections, parameters, condition);
    Map<String, String> outputParameters = new LinkedHashMap<>();
    allParameters.forEach(
        (name, value) -> {
          if (OUTPUT_PARAMETERS.contains(name.toLowerCase(Locale.ROOT))) {
            outputParameters.put(name.toLowerCase(Locale.ROOT), value);
          }
        });
    return new Selection(
        api,
        List.copyOf(parameterSets.keySet()),
        parameterSets,
        Optional.empty(),
        outputParameters,
        List.copyOf(collections));
  }

  /**
   * The selection in the collections of a source; with several collections it is the union of the
   * selections in each collection. A condition on a property that a collection does not have
   * selects no feature there (the property has no value), a property with a constant value in a
   * collection, such as the object type, has that value. A collection in which the conditions
   * select no feature is not read. A parameter is an error only if no collection accepts it, so a
   * source with one collection is checked as strictly as a request of its features. A condition
   * applies on top of the parameter {@code filter}.
   */
  private Map<String, QueryParameterSet> selectInCollections(
      OgcApi api,
      List<String> collections,
      Map<String, String> parameters,
      Optional<Cql2Expression> condition) {
    OgcApiDataV2 apiData = api.getData();
    Optional<Cql2Expression> sourceFilter = filter(parameters);
    Optional<Cql2Expression> filter = filter(parameters, condition);
    Map<String, QueryParameterSet> parameterSets = new LinkedHashMap<>();
    // per parameter: the number of collections that reject it, and the messages of those that
    // know the parameter but not its value
    Map<String, Integer> rejections = new LinkedHashMap<>();
    Map<String, Set<String>> invalid = new LinkedHashMap<>();
    Set<String> validParameters = new LinkedHashSet<>();
    Set<String> filterProperties = new HashSet<>();

    for (String collectionId : collections) {
      FeatureTypeConfigurationOgcApi collectionData = collectionData(api, collectionId);
      List<OgcApiQueryParameter> definitions = queryParameters(api, itemsPath(collectionId));
      List<OgcApiQueryParameter> publicParameters = publicParameters(definitions);
      publicParameters.stream()
          .map(OgcApiQueryParameter::getName)
          .filter(name -> !IGNORED_PARAMETERS.contains(name.toLowerCase(Locale.ROOT)))
          .forEach(validParameters::add);
      Map<String, String> constants = constants(apiData, collectionData);
      Set<String> queryables = queryableNames(api, collectionId);
      filterProperties.addAll(queryables);
      filterProperties.addAll(constants.keySet());

      Map<String, String> collectionParameters = new LinkedHashMap<>(parameters);
      boolean selects = true;

      // a parameter with the name of a property with a constant value
      for (Map.Entry<String, String> parameter : parameters.entrySet()) {
        String name = parameter.getKey();
        if (constants.containsKey(name)
            && publicParameters.stream().noneMatch(p -> p.getName().equalsIgnoreCase(name))) {
          collectionParameters.remove(name);
          if (!Objects.equals(constants.get(name), parameter.getValue())) {
            selects = false;
            rejections.merge(name, 1, Integer::sum);
            invalid
                .computeIfAbsent(name, key -> new LinkedHashSet<>())
                .add(
                    String.format(
                        "In collection '%s', %s is '%s'.",
                        collectionId, name, constants.get(name)));
          }
        }
      }

      if (filter.isPresent()) {
        Cql2Expression collectionFilter =
            CollectionFilter.of(cql, filter.get(), queryables, constants);
        if (CollectionFilter.isFalse(collectionFilter)) {
          selects = false;
        } else if (CollectionFilter.isTrue(collectionFilter)) {
          removeParameter(collectionParameters, FILTER);
          removeParameter(collectionParameters, FILTER_LANG);
        } else if (condition.isPresent() || !collectionFilter.equals(filter.get())) {
          removeParameter(collectionParameters, FILTER);
          removeParameter(collectionParameters, FILTER_LANG);
          collectionParameters.put(FILTER, cql.write(collectionFilter, Cql.Format.TEXT));
          collectionParameters.put(FILTER_LANG, "cql2-text");
        }
      }

      for (String name : unknownParameters(publicParameters, collectionParameters)) {
        rejections.merge(name, 1, Integer::sum);
        selects = false;
      }
      for (Map.Entry<String, String> parameter : collectionParameters.entrySet()) {
        for (OgcApiQueryParameter definition : publicParameters) {
          if (definition.getName().equalsIgnoreCase(parameter.getKey())) {
            Optional<String> error =
                definition.validate(
                    apiData, Optional.of(collectionId), List.of(parameter.getValue()));
            if (error.isPresent()) {
              selects = false;
              rejections.merge(parameter.getKey(), 1, Integer::sum);
              invalid
                  .computeIfAbsent(parameter.getKey(), key -> new LinkedHashSet<>())
                  .add(error.get());
            }
          }
        }
      }

      if (selects) {
        parameterSets.put(
            collectionId,
            QueryParameterSet.of(definitions, collectionParameters)
                .evaluate(api, Optional.of(collectionData)));
      }
    }

    List<String> errors =
        selectionErrors(collections.size(), rejections, invalid, List.copyOf(validParameters));
    invalidProperties(condition, filterProperties)
        .ifPresent(
            properties ->
                errors.add(
                    0,
                    String.format(
                        "The filter is invalid. Unknown or forbidden properties used: %s",
                        properties)));
    invalidProperties(sourceFilter, filterProperties)
        .ifPresent(
            properties ->
                errors.add(
                    0,
                    String.format(
                        "The parameter 'filter' is invalid. Unknown or forbidden properties used: %s",
                        properties)));
    if (!errors.isEmpty()) {
      List<String> rejected =
          rejections.entrySet().stream()
              .filter(entry -> entry.getValue() == collections.size())
              .filter(entry -> !invalid.containsKey(entry.getKey()))
              .map(Map.Entry::getKey)
              .toList();
      storedQueryHint(rejected, storedQueryParameters(apiData)).ifPresent(errors::add);
      throw new IllegalArgumentException(String.join(" ", errors));
    }
    return parameterSets;
  }

  // the message on the unknown properties of a filter, if any
  private Optional<String> invalidProperties(
      Optional<Cql2Expression> filter, Set<String> filterProperties) {
    return filter
        .map(expression -> cql.findInvalidProperties(expression, filterProperties))
        .filter(properties -> !properties.isEmpty())
        .map(properties -> UnknownProperties.message(properties, filterProperties));
  }

  /**
   * The errors of a selection in the collections of a source: the parameters that every collection
   * rejects.
   *
   * @param collections the number of collections
   * @param rejections per parameter, the number of collections that reject it
   * @param invalid per parameter, the messages of the collections that know it but not its value
   * @param validParameters the parameters of the collections
   */
  static List<String> selectionErrors(
      int collections,
      Map<String, Integer> rejections,
      Map<String, Set<String>> invalid,
      List<String> validParameters) {
    List<String> errors = new ArrayList<>();
    List<String> everywhere =
        rejections.entrySet().stream()
            .filter(entry -> entry.getValue() == collections)
            .map(Map.Entry::getKey)
            .sorted()
            .toList();
    List<String> unknown = everywhere.stream().filter(name -> !invalid.containsKey(name)).toList();
    if (!unknown.isEmpty()) {
      errors.add(
          String.format(
              "The following parameters are rejected%s: %s. Valid parameters are: %s.",
              collections == 1 ? "" : " by all collections",
              String.join(", ", unknown),
              String.join(", ", validParameters)));
    }
    everywhere.stream()
        .filter(invalid::containsKey)
        .forEach(
            name ->
                errors.add(
                    collections == 1
                        ? String.join(" ", invalid.get(name))
                        : String.format(
                            "No collection accepts the parameter '%s' with this value. %s",
                            name, String.join(" ", invalid.get(name)))));
    return errors;
  }

  // the parsed filter of a collection source
  private Optional<Cql2Expression> filter(Map<String, String> parameters) {
    Optional<String> filter = parameter(parameters, FILTER);
    if (filter.isEmpty()) {
      return Optional.empty();
    }
    Cql.Format format =
        parameter(parameters, FILTER_LANG).filter("cql2-json"::equalsIgnoreCase).isPresent()
            ? Cql.Format.JSON
            : Cql.Format.TEXT;
    try {
      return Optional.of(cql.read(filter.get(), format));
    } catch (CqlParseException e) {
      throw new IllegalArgumentException(
          String.format("The parameter 'filter' is invalid. %s", e.getMessage()), e);
    }
  }

  private static Optional<String> parameter(Map<String, String> parameters, String name) {
    return parameters.entrySet().stream()
        .filter(entry -> entry.getKey().equalsIgnoreCase(name))
        .map(Map.Entry::getValue)
        .findFirst();
  }

  private static void removeParameter(Map<String, String> parameters, String name) {
    parameters.keySet().removeIf(key -> key.equalsIgnoreCase(name));
  }

  private FeatureTypeConfigurationOgcApi collectionData(OgcApi api, String collectionId) {
    return api.getData()
        .getCollectionData(collectionId)
        .filter(collection -> collection.getExtension(FeaturesCoreConfiguration.class).isPresent())
        .orElseThrow(
            () ->
                new IllegalArgumentException(
                    String.format(
                        "The collection '%s' does not exist in API '%s'.",
                        collectionId, api.getId())));
  }

  private static String itemsPath(String collectionId) {
    return String.format("/collections/%s/items", collectionId);
  }

  // the properties with a constant value in the collection, such as the name of the object type
  private Map<String, String> constants(
      OgcApiDataV2 apiData, FeatureTypeConfigurationOgcApi collectionData) {
    Map<String, String> constants = new LinkedHashMap<>();
    providers
        .getFeatureSchema(apiData, collectionData)
        .ifPresent(
            schema ->
                schema.getProperties().stream()
                    .filter(property -> property.getConstantValue().isPresent())
                    .forEach(
                        property ->
                            constants.put(property.getName(), property.getConstantValue().get())));
    return constants;
  }

  private Set<String> queryableNames(OgcApi api, String collectionId) {
    return queryables(api, collectionId)
        .map(
            schema ->
                schema.getAllNestedProperties().stream()
                    .map(FeatureSchema::getFullPathAsString)
                    .collect(Collectors.toSet()))
        .orElse(Set.of());
  }

  private Selection storedQuery(OgcApi api, String queryId, Map<String, String> parameters) {
    StoredQueryResolution.Resolved resolved =
        storedQueryResolution.resolve(api, queryId, withoutOutput(parameters));
    List<String> collections =
        resolved.getQuery().getQueries().stream()
            .filter(query -> !query.getResultSetOnly())
            .flatMap(query -> query.getCollections().stream())
            .distinct()
            .toList();
    if (collections.isEmpty()) {
      collections = resolved.getQuery().getCollections();
    }
    return new Selection(api, collections, Map.of(), Optional.of(resolved), Map.of(), collections);
  }

  // an /items or /search URL of the same API
  private Selection fromHref(OgcApi api, String href, Optional<Cql2Expression> condition) {
    URI uri;
    try {
      uri = URI.create(href);
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException(String.format("The URL '%s' is invalid.", href), e);
    }
    URI apiUri = api.getUri();
    String apiPath = apiUri.getPath().endsWith("/") ? apiUri.getPath() : apiUri.getPath() + "/";
    boolean sameApi =
        Objects.equals(uri.getScheme(), apiUri.getScheme())
            && Objects.equals(uri.getHost(), apiUri.getHost())
            && uri.getPort() == apiUri.getPort()
            && Objects.nonNull(uri.getPath())
            && uri.getPath().startsWith(apiPath);
    if (!sameApi) {
      throw new IllegalArgumentException(
          String.format("The URL '%s' is not a URL of API '%s'.", href, api.getId()));
    }

    String[] segments = uri.getPath().substring(apiPath.length()).split("/");
    Map<String, String> parameters = queryString(uri.getRawQuery());
    if (segments.length == 3 && "collections".equals(segments[0]) && "items".equals(segments[2])) {
      return items(api, List.of(segments[1]), parameters, condition);
    }
    if (segments.length == 2 && "search".equals(segments[0])) {
      noCondition(condition);
      return storedQuery(api, segments[1], parameters);
    }
    throw new IllegalArgumentException(
        String.format(
            "The URL '%s' is neither a request of the features of a collection nor of a stored query.",
            href));
  }

  private void readItems(
      Selection selection,
      String collectionId,
      List<String> properties,
      boolean geometry,
      Optional<Geometry> area,
      int limit,
      Consumer<FeatureRecord> consumer)
      throws IOException {
    FeatureQuery query =
        itemsQuery(selection, collectionId, area)
            .fields(
                fields(
                    selection.api(),
                    collectionId,
                    properties,
                    geometry ? geometryPath(selection.api(), collectionId) : Optional.empty()))
            .limit(limit)
            .build();
    try (Response response = handleItems(selection, collectionId, query)) {
      readResponse(response, consumer, count -> {});
    }
  }

  // the number of matching features, -1 if unknown
  private long countItems(Selection selection, String collectionId, Optional<Geometry> area)
      throws IOException {
    FeatureQuery query =
        itemsQuery(selection, collectionId, area)
            .fields(fields(selection.api(), collectionId, List.of(), Optional.empty()))
            .hitsOnly(true)
            .build();
    long[] matched = {-1};
    try (Response response = handleItems(selection, collectionId, query)) {
      readResponse(response, record -> {}, count -> matched[0] = count);
    }
    return matched[0];
  }

  private Optional<String> geometryPath(OgcApi api, String collectionId) {
    return queryables(api, collectionId)
        .flatMap(FeatureSchema::getFilterGeometry)
        .map(FeatureSchema::getFullPathAsString);
  }

  // the query of the request, in the native coordinate reference system and with the area as a
  // pre-filter
  private ImmutableFeatureQuery.Builder itemsQuery(
      Selection selection, String collectionId, Optional<Geometry> area) {
    OgcApi api = selection.api();
    OgcApiDataV2 apiData = api.getData();
    FeatureTypeConfigurationOgcApi collectionData =
        apiData.getCollectionData(collectionId).orElseThrow();
    FeaturesCoreConfiguration coreConfiguration =
        collectionData.getExtension(FeaturesCoreConfiguration.class).orElseThrow();
    QueryParameterSet parameterSet = selection.itemsParameters().get(collectionId);
    Optional<String> geometryPath = geometryPath(api, collectionId);
    EpsgCrs nativeCrs = nativeCrs(api);

    FeatureQuery query =
        featuresQuery.requestToFeatureQuery(
            apiData,
            collectionData,
            coreConfiguration.getDefaultEpsgCrs(),
            coreConfiguration.getCoordinatePrecision(),
            coreConfiguration.getDefaultPageSize(),
            parameterSet,
            true);

    ImmutableFeatureQuery.Builder builder =
        ImmutableFeatureQuery.builder().from(query).crs(nativeCrs).offset(0);
    if (area.isPresent() && geometryPath.isPresent()) {
      Envelope envelope = area.get().getEnvelopeInternal();
      builder.addFilters(
          SIntersects.of(
              Property.of(geometryPath.get()),
              SpatialLiteral.of(
                  Bbox.of(
                      envelope.getMinX(),
                      envelope.getMinY(),
                      envelope.getMaxX(),
                      envelope.getMaxY(),
                      nativeCrs))));
    }
    return builder;
  }

  private Response handleItems(Selection selection, String collectionId, FeatureQuery query) {
    OgcApi api = selection.api();
    OgcApiDataV2 apiData = api.getData();
    FeatureTypeConfigurationOgcApi collectionData =
        apiData.getCollectionData(collectionId).orElseThrow();
    FeaturesCoreConfiguration coreConfiguration =
        collectionData.getExtension(FeaturesCoreConfiguration.class).orElseThrow();

    URICustomizer requestUri = new URICustomizer(api.getUri());
    requestUri.appendPathSegments("collections", collectionId, "items");

    FeaturesCoreQueriesHandler.QueryInputFeatures queryInput =
        new ImmutableQueryInputFeatures.Builder()
            .collectionId(collectionId)
            .query(query)
            .featureProvider(providers.getFeatureProviderOrThrow(apiData, collectionData))
            .defaultCrs(coreConfiguration.getDefaultEpsgCrs())
            .defaultPageSize(Optional.of(coreConfiguration.getDefaultPageSize()))
            .sendResponseAsStream(true)
            .includeBodyLinks(false)
            .shouldAuditLog(false)
            .build();

    return featuresHandler.handle(
        FeaturesCoreQueriesHandler.Query.FEATURES,
        queryInput,
        requestContext(api, requestUri, selection.itemsParameters().get(collectionId)));
  }

  private void readStoredQuery(
      Selection selection,
      List<String> properties,
      boolean geometry,
      int limit,
      Consumer<FeatureRecord> consumer)
      throws IOException {
    OgcApi api = selection.api();
    OgcApiDataV2 apiData = api.getData();
    FeaturesCoreConfiguration coreConfiguration =
        apiData.getExtension(FeaturesCoreConfiguration.class).orElseThrow();
    StoredQueryResolution.Resolved resolved = selection.storedQuery().orElseThrow();
    QueryExpression resolvedQuery = resolved.getQuery();

    Set<String> fields = new LinkedHashSet<>();
    for (String collectionId : selection.collections()) {
      Optional<String> geometryPath =
          queryables(api, collectionId)
              .flatMap(FeatureSchema::getFilterGeometry)
              .map(FeatureSchema::getFullPathAsString);
      fields.addAll(
          fields(api, collectionId, properties, geometry ? geometryPath : Optional.empty()));
    }

    // the properties of the process replace those of the stored query and of its queries
    QueryExpression query =
        new ImmutableQueryExpression.Builder()
            .from(resolvedQuery)
            .properties(List.copyOf(fields))
            .excludeProperties(List.of())
            .crs(nativeCrs(api).toUriString())
            .limit(limit)
            .offset(0)
            .queries(
                resolvedQuery.getQueries().stream()
                    .map(
                        single ->
                            new ImmutableSingleQuery.Builder()
                                .from(single)
                                .properties(List.of())
                                .excludeProperties(List.of())
                                .build())
                    .toList())
            .build();

    URICustomizer requestUri = new URICustomizer(api.getUri());
    requestUri.appendPathSegments("search", resolvedQuery.getId());

    SearchQueriesHandler.QueryInputQuery queryInput =
        new ImmutableQueryInputQuery.Builder()
            .query(query)
            .featureProvider(providers.getFeatureProviderOrThrow(apiData))
            .defaultCrs(coreConfiguration.getDefaultEpsgCrs())
            .minimumPageSize(Optional.ofNullable(coreConfiguration.getMinimumPageSize()))
            .defaultPageSize(Optional.ofNullable(coreConfiguration.getDefaultPageSize()))
            .maximumPageSize(Optional.of(limit))
            .allLinksAreLocal(
                apiData
                    .getExtension(SearchConfiguration.class)
                    .map(SearchConfiguration::getAllLinksAreLocal)
                    .orElse(false))
            .isStoredQuery(true)
            .includeBodyLinks(false)
            .build();

    try (Response response =
        searchHandler.handle(
            SearchQueriesHandler.Query.QUERY,
            queryInput,
            requestContext(api, requestUri, resolved.getQueryParameterSet()))) {
      readResponse(response, consumer, count -> {});
    }
  }

  private ApiRequestContext requestContext(
      OgcApi api, URICustomizer requestUri, QueryParameterSet parameterSet) {
    return new ImmutableStaticRequestContext.Builder()
        .webContext(appContext)
        .api(api)
        .requestUri(URI.create(requestUri.toString()))
        .mediaType(FeatureRecordsFormat.MEDIA_TYPE)
        .alternateMediaTypes(Set.of())
        .language(Optional.empty())
        .queryParameterSet(parameterSet)
        .build();
  }

  private static void readResponse(
      Response response, Consumer<FeatureRecord> consumer, LongConsumer numberMatched)
      throws IOException {
    if (response.getStatus() >= 400) {
      throw new WebApplicationException(
          String.format("The query of the features failed with status %d.", response.getStatus()),
          response.getStatus());
    }
    try (FeatureRecordReader reader = new FeatureRecordReader(consumer, numberMatched)) {
      Object entity = response.getEntity();
      if (entity instanceof StreamingOutput streamingOutput) {
        streamingOutput.write(reader);
      } else if (entity instanceof byte[] bytes) {
        reader.write(bytes);
      }
    }
  }

  // the id is always read, the provider needs at least one property
  private List<String> fields(
      OgcApi api, String collectionId, List<String> properties, Optional<String> geometryPath) {
    List<String> fields = new ArrayList<>();
    providers
        .getFeatureSchema(
            api.getData(), api.getData().getCollectionData(collectionId).orElseThrow())
        .flatMap(FeatureSchema::getIdProperty)
        .map(FeatureSchema::getFullPathAsString)
        .ifPresent(fields::add);
    properties.stream().filter(p -> !Aggregation.isVirtual(p)).forEach(fields::add);
    geometryPath.ifPresent(fields::add);
    return fields.stream().distinct().toList();
  }

  private Optional<FeatureSchema> queryables(OgcApi api, String collectionId) {
    return api.getData()
        .getCollectionData(collectionId)
        .flatMap(collectionData -> providers.getQueryablesSchema(api.getData(), collectionData));
  }

  private EpsgCrs nativeCrs(OgcApi api) {
    FeatureProvider provider = providers.getFeatureProviderOrThrow(api.getData());
    return provider.crs().isAvailable() ? provider.crs().get().getNativeCrs() : OgcCrs.CRS84;
  }

  private List<OgcApiQueryParameter> queryParameters(OgcApi api, String path) {
    return extensionRegistry.getExtensionsForType(EndpointExtension.class).stream()
        .filter(endpoint -> endpoint.isEnabledForApi(api.getData()))
        .map(endpoint -> endpoint.getDefinition(api.getData()))
        .filter(Objects::nonNull)
        .map(definition -> definition.getOperation(path, "GET"))
        .flatMap(Optional::stream)
        .findFirst()
        .orElseThrow(
            () ->
                new IllegalArgumentException(
                    String.format("The features at '%s' cannot be queried.", path)))
        .getQueryParameters();
  }

  // the checks of the request dispatcher for the parameters of a GET request; the message on
  // unknown
  // parameters lists those that can select features
  static List<String> validate(
      OgcApiDataV2 apiData,
      Optional<String> collectionId,
      List<OgcApiQueryParameter> definitions,
      Map<String, String> values) {
    List<String> errors = new ArrayList<>();
    List<OgcApiQueryParameter> publicParameters = publicParameters(definitions);

    List<String> unknown = unknownParameters(publicParameters, values);
    if (!unknown.isEmpty()) {
      errors.add(
          String.format(
              "The following parameters are rejected: %s. Valid parameters are: %s.",
              String.join(", ", unknown),
              publicParameters.stream()
                  .map(OgcApiQueryParameter::getName)
                  .filter(name -> !IGNORED_PARAMETERS.contains(name.toLowerCase(Locale.ROOT)))
                  .collect(Collectors.joining(", "))));
    }

    values.forEach(
        (name, value) ->
            publicParameters.stream()
                .filter(parameter -> parameter.getName().equalsIgnoreCase(name))
                .forEach(
                    parameter ->
                        parameter
                            .validate(apiData, collectionId, List.of(value))
                            .ifPresent(errors::add)));

    return errors;
  }

  private static List<OgcApiQueryParameter> publicParameters(
      List<OgcApiQueryParameter> definitions) {
    return definitions.stream()
        .filter(parameter -> !parameter.isInternal())
        .filter(
            parameter ->
                !REJECTED_PARAMETERS.contains(parameter.getName().toLowerCase(Locale.ROOT)))
        .toList();
  }

  private static List<String> unknownParameters(
      List<OgcApiQueryParameter> publicParameters, Map<String, String> values) {
    return values.keySet().stream()
        .filter(
            name ->
                publicParameters.stream()
                    .noneMatch(parameter -> parameter.getName().equalsIgnoreCase(name)))
        .sorted()
        .toList();
  }

  // the parameter names of the stored queries of the API, by query id; none without stored queries
  private Map<String, Set<String>> storedQueryParameters(OgcApiDataV2 apiData) {
    if (apiData
        .getExtension(SearchConfiguration.class)
        .filter(SearchConfiguration::isEnabled)
        .isEmpty()) {
      return Map.of();
    }
    Map<String, Set<String>> parameters = new LinkedHashMap<>();
    for (StoredQueryExpression query : storedQueryRepository.getAll(apiData)) {
      parameters.put(query.getId(), query.getParameterNames());
    }
    return parameters;
  }

  /**
   * The message on parameters of stored queries in a collection source: names the parameters and
   * the stored queries that have most of them, and how to select the features of a stored query.
   *
   * @param unknown the parameters that the collection does not know
   * @param storedQueryParameters the parameter names of the stored queries, by query id
   * @return the message, if a stored query has one of the parameters
   */
  static Optional<String> storedQueryHint(
      List<String> unknown, Map<String, Set<String>> storedQueryParameters) {
    Map<String, List<String>> matches = new LinkedHashMap<>();
    storedQueryParameters.forEach(
        (queryId, names) -> {
          List<String> matching =
              unknown.stream()
                  .filter(name -> names.stream().anyMatch(name::equalsIgnoreCase))
                  .toList();
          if (!matching.isEmpty()) {
            matches.put(queryId, matching);
          }
        });
    if (matches.isEmpty()) {
      return Optional.empty();
    }
    List<String> parameters =
        unknown.stream()
            .filter(name -> matches.values().stream().anyMatch(list -> list.contains(name)))
            .toList();
    int most = matches.values().stream().mapToInt(List::size).max().orElse(0);
    List<String> queries =
        matches.entrySet().stream()
            .filter(entry -> entry.getValue().size() == most)
            .map(Map.Entry::getKey)
            .sorted()
            .limit(MAX_NAMED_QUERIES)
            .toList();
    String subject =
        parameters.size() == 1
            ? String.format("The parameter %s is a parameter", parameters.get(0))
            : String.format("The parameters %s are parameters", String.join(", ", parameters));
    return Optional.of(
        String.format(
            "%s of stored queries, not of collections. To select the features of a stored query,"
                + " give its id in 'source.query' instead of 'source.collection' and its parameters"
                + " in 'source.parameters', for example 'source.query': '%s'.",
            subject, String.join("' or '", queries)));
  }

  private static List<String> collections(Object collection) {
    if (collection instanceof String collectionId) {
      return List.of(collectionId);
    }
    if (collection instanceof List<?> list
        && !list.isEmpty()
        && list.stream().allMatch(String.class::isInstance)) {
      return list.stream().map(String.class::cast).distinct().toList();
    }
    throw new IllegalArgumentException(
        "The member 'collection' of the input 'source' must be a collection id or a list of ids.");
  }

  // the values as in a query string, lists are comma-separated; the ignored parameters are dropped
  static Map<String, String> parameters(Object input) {
    Map<String, String> parameters = new LinkedHashMap<>();
    if (Objects.isNull(input)) {
      return parameters;
    }
    if (!(input instanceof Map<?, ?> map)) {
      throw new IllegalArgumentException(
          "The member 'parameters' of the input 'source' must be an object.");
    }
    map.forEach(
        (name, value) -> {
          if (Objects.isNull(value) || isDropped(String.valueOf(name))) {
            return;
          }
          if (value instanceof List<?> list) {
            parameters.put(
                String.valueOf(name),
                list.stream().map(String::valueOf).collect(Collectors.joining(",")));
          } else if (value instanceof Map<?, ?>) {
            throw new IllegalArgumentException(
                String.format("The value of the parameter '%s' must not be an object.", name));
          } else {
            parameters.put(String.valueOf(name), String.valueOf(value));
          }
        });
    return parameters;
  }

  private static Map<String, String> queryString(String rawQuery) {
    Map<String, String> parameters = new LinkedHashMap<>();
    if (Objects.isNull(rawQuery) || rawQuery.isEmpty()) {
      return parameters;
    }
    for (String pair : rawQuery.split("&")) {
      if (pair.isEmpty()) {
        continue;
      }
      int separator = pair.indexOf('=');
      String name =
          URLDecoder.decode(
              separator < 0 ? pair : pair.substring(0, separator), StandardCharsets.UTF_8);
      String value =
          separator < 0
              ? ""
              : URLDecoder.decode(pair.substring(separator + 1), StandardCharsets.UTF_8);
      if (!isDropped(name)) {
        parameters.put(name, value);
      }
    }
    return parameters;
  }

  private static boolean isIgnored(String name) {
    return IGNORED_PARAMETERS.contains(name.toLowerCase(Locale.ROOT));
  }

  private static boolean isOutput(String name) {
    return OUTPUT_PARAMETERS.contains(name.toLowerCase(Locale.ROOT));
  }

  // the output parameters are kept until the selection is checked, see items()
  private static boolean isDropped(String name) {
    return isIgnored(name) && !isOutput(name);
  }

  private static Map<String, String> withoutOutput(Map<String, String> parameters) {
    Map<String, String> selection = new LinkedHashMap<>(parameters);
    selection.keySet().removeIf(FeatureSelection::isOutput);
    return selection;
  }
}
