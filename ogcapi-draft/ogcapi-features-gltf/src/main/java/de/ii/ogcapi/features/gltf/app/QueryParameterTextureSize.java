/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.features.gltf.domain.GltfConfiguration;
import de.ii.ogcapi.features.gltf.domain.GltfQueryParameter;
import de.ii.ogcapi.features.gltf.domain.ImmutableFeatureTransformationContextGltf;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameterBase;
import de.ii.ogcapi.foundation.domain.QueryParameterSet;
import de.ii.ogcapi.foundation.domain.SchemaValidator;
import de.ii.ogcapi.foundation.domain.TypedQueryParameter;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.Schema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

// Internal parameter for the maximum width and height of the texture image. It cannot be set by
// clients and is not part of the API definition, it is only used to generate 3D tiles, where the
// size depends on the level of the tile.
@Singleton
@AutoBind
public class QueryParameterTextureSize extends OgcApiQueryParameterBase
    implements TypedQueryParameter<Integer>, GltfQueryParameter {

  private final SchemaValidator schemaValidator;

  @Inject
  public QueryParameterTextureSize(SchemaValidator schemaValidator) {
    super();
    this.schemaValidator = schemaValidator;
  }

  @Override
  public String getName() {
    return "textureSize";
  }

  @Override
  public String getDescription() {
    return "Internal parameter for the maximum width and height of the texture image in 3D tiles.";
  }

  @Override
  public boolean isInternal() {
    return true;
  }

  @Override
  public boolean matchesPath(String definitionPath) {
    return "/collections/{collectionId}/items".equals(definitionPath);
  }

  @Override
  public Integer parse(
      String value,
      Map<String, Object> typedValues,
      OgcApi api,
      Optional<FeatureTypeConfigurationOgcApi> optionalCollectionData) {
    return Objects.isNull(value) ? null : Integer.valueOf(value);
  }

  @Override
  public Schema<?> getSchema(OgcApiDataV2 apiData) {
    return new IntegerSchema();
  }

  @Override
  public SchemaValidator getSchemaValidator() {
    return schemaValidator;
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return GltfConfiguration.class;
  }

  @Override
  public void applyTo(
      ImmutableFeatureTransformationContextGltf.Builder builder,
      QueryParameterSet queryParameterSet) {
    queryParameterSet.getValue(this).ifPresent(builder::textureSize);
  }
}
