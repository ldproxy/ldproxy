/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.projections.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import com.google.common.base.Splitter;
import de.ii.ogcapi.features.core.domain.FeatureQueryParameter;
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders;
import de.ii.ogcapi.features.core.domain.SchemaInfo;
import de.ii.ogcapi.foundation.domain.ConformanceClass;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExternalDocumentation;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameterBase;
import de.ii.ogcapi.foundation.domain.QueryParameterSet;
import de.ii.ogcapi.foundation.domain.SchemaValidator;
import de.ii.ogcapi.foundation.domain.SpecificationMaturity;
import de.ii.ogcapi.foundation.domain.TypedQueryParameter;
import de.ii.ogcapi.tiles.domain.TileGenerationUserParameter;
import de.ii.xtraplatform.features.domain.ImmutableFeatureQuery.Builder;
import de.ii.xtraplatform.tiles.domain.ImmutableTileGenerationParametersTransient;
import de.ii.xtraplatform.tiles.domain.TileGenerationSchema;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * @title properties
 * @endpoints Features, Feature, Vector Tile
 * @langEn The properties that should be included for each feature. The parameter value is a
 *     comma-separated list of property names. The name of an object selects the whole object, a
 *     path such as `address.street` selects only that member of the object. By default, all feature
 *     properties with a value are returned. An empty value selects no property. In formats with a
 *     separate feature identifier, for example GeoJSON or GML, the identifier is always included.
 * @langDe Die Eigenschaften, die für jedes Feature enthalten sein sollen. Der Parameterwert ist
 *     eine kommagetrennte Liste von Eigenschaftsnamen. Der Name eines Objekts wählt das ganze
 *     Objekt aus, ein Pfad wie `address.street` nur dieses Element des Objekts. Standardmäßig
 *     werden alle Feature-Eigenschaften mit einem Wert zurückgegeben. Ein leerer Wert wählt keine
 *     Eigenschaft aus. In Formaten mit einem eigenen Feature-Identifikator, zum Beispiel GeoJSON
 *     oder GML, ist dieser immer enthalten.
 */
@Singleton
@AutoBind
public class QueryParameterProperties extends OgcApiQueryParameterBase
    implements TypedQueryParameter<List<String>>,
        FeatureQueryParameter,
        TileGenerationUserParameter,
        ConformanceClass {

  static final String NAME = "properties";

  private final SchemaInfo schemaInfo;
  private final SchemaValidator schemaValidator;
  private final FeaturesCoreProviders providers;

  @Inject
  public QueryParameterProperties(
      SchemaInfo schemaInfo, SchemaValidator schemaValidator, FeaturesCoreProviders providers) {
    this.schemaInfo = schemaInfo;
    this.schemaValidator = schemaValidator;
    this.providers = providers;
  }

  @Override
  public String getId(String collectionId) {
    return "properties_" + collectionId;
  }

  @Override
  public String getName() {
    return NAME;
  }

  @Override
  public String getDescription() {
    return "The properties that should be included for each feature. The parameter value is a comma-separated list of property names. The name of an object selects the whole object, a path such as 'address.street' selects only that member of the object. By default, all feature properties with a value are returned. An empty value selects no property. In formats with a separate feature identifier, for example GeoJSON or GML, the identifier is always included.";
  }

  @Override
  public boolean matchesPath(String definitionPath) {
    return "/collections/{collectionId}/items".equals(definitionPath)
        || "/collections/{collectionId}/items/{featureId}".equals(definitionPath)
        || "/collections/{collectionId}/tiles/{tileMatrixSetId}/{tileMatrix}/{tileRow}/{tileCol}"
            .equals(definitionPath);
  }

  private ConcurrentMap<Integer, ConcurrentMap<String, Schema<?>>> schemaMap =
      new ConcurrentHashMap<>();

  @Override
  public Schema<?> getSchema(OgcApiDataV2 apiData) {
    return schemaMap
        .computeIfAbsent(apiData.hashCode(), ignore -> new ConcurrentHashMap<>())
        .computeIfAbsent("*", ignore -> new ArraySchema().items(new StringSchema().minLength(1)));
  }

  @Override
  public Schema<?> getSchema(OgcApiDataV2 apiData, String collectionId) {
    return schemaMap
        .computeIfAbsent(apiData.hashCode(), ignore -> new ConcurrentHashMap<>())
        .computeIfAbsent(
            collectionId,
            ignore ->
                new ArraySchema()
                    .items(
                        new StringSchema()
                            ._enum(
                                schemaInfo.getPropertyNames(
                                    apiData, collectionId, true, false, true))));
  }

  @Override
  public SchemaValidator getSchemaValidator() {
    return schemaValidator;
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return ProjectionsConfiguration.class;
  }

  @Override
  public List<String> parse(
      String value,
      Map<String, Object> typedValues,
      OgcApi api,
      Optional<FeatureTypeConfigurationOgcApi> collectionData) {
    if (Objects.isNull(value)) {
      // no default value
      return null;
    }

    try {
      return Splitter.on(',').omitEmptyStrings().trimResults().splitToList(value);
    } catch (Throwable e) {
      throw new IllegalArgumentException(
          String.format("Invalid value for query parameter '%s'.", getName()), e);
    }
  }

  @Override
  public void applyTo(
      Builder queryBuilder,
      QueryParameterSet parameters,
      OgcApiDataV2 apiData,
      FeatureTypeConfigurationOgcApi collectionData) {
    parameters
        .getValue(this)
        .map(
            properties ->
                SelectableProperties.orOnlyId(
                    properties, providers, apiData, collectionData.getId()))
        .ifPresent(queryBuilder::fields);
  }

  @Override
  public void applyTo(
      ImmutableTileGenerationParametersTransient.Builder userParametersBuilder,
      QueryParameterSet parameters,
      Optional<TileGenerationSchema> generationSchema) {
    parameters.getValue(this).ifPresent(userParametersBuilder::fields);
  }

  @Override
  public Optional<SpecificationMaturity> getSpecificationMaturity() {
    return ProjectionsBuildingBlock.MATURITY;
  }

  @Override
  public Optional<ExternalDocumentation> getSpecificationRef() {
    return ProjectionsBuildingBlock.SPEC;
  }

  @Override
  public List<String> getConformanceClassUris(OgcApiDataV2 apiData) {
    return List.of(
        "http://www.opengis.net/spec/ogcapi-features-6/0.0/conf/properties",
        "http://www.opengis.net/spec/ogcapi-features-6/0.0/conf/properties-features");
  }
}
