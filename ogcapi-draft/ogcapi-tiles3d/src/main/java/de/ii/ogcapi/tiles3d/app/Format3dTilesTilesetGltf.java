/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.tiles3d.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ImmutableApiMediaType;
import de.ii.ogcapi.foundation.domain.ImmutableApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.Link;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.tiles3d.domain.Format3dTilesTileset;
import de.ii.ogcapi.tiles3d.domain.Tile3dProviders;
import de.ii.ogcapi.tiles3d.domain.Tiles3dConfiguration;
import de.ii.xtraplatform.tiles3d.domain.spec.Tileset3d;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.core.MediaType;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * The tileset according to 3D Tiles 2.0. It is a JSON format like the 1.x tileset, the version is
 * selected with the profile, see {@link Profile3dTiles}.
 */
@Singleton
@AutoBind
public class Format3dTilesTilesetGltf implements Format3dTilesTileset {

  // the lower quality value has the effect that the other formats are preferred, if a client
  // accepts any media type
  static final ApiMediaType MEDIA_TYPE =
      new ImmutableApiMediaType.Builder()
          .type(new MediaType("model", "gltf+json"))
          .label("3D Tiles 2.0")
          .parameter("json")
          .fileExtension("gltf")
          .qs(500)
          .build();

  private final Tile3dProviders tile3dProviders;

  @Inject
  Format3dTilesTilesetGltf(Tile3dProviders tile3dProviders) {
    this.tile3dProviders = tile3dProviders;
  }

  @Override
  public boolean isEnabledForApi(OgcApiDataV2 apiData) {
    return Format3dTilesTileset.super.isEnabledForApi(apiData)
            && Tiles3dVersion2.isAvailable(tile3dProviders, apiData, Optional.empty())
        || apiData.getCollections().keySet().stream()
            .anyMatch(collectionId -> isEnabledForApi(apiData, collectionId));
  }

  @Override
  public boolean isEnabledForApi(OgcApiDataV2 apiData, String collectionId) {
    return Format3dTilesTileset.super.isEnabledForApi(apiData, collectionId)
        && Tiles3dVersion2.isAvailable(
            tile3dProviders, apiData, apiData.getCollectionData(collectionId));
  }

  @Override
  public ApiMediaType getMediaType() {
    return MEDIA_TYPE;
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return Tiles3dConfiguration.class;
  }

  @Override
  public ApiMediaTypeContent getContent() {
    return new ImmutableApiMediaTypeContent.Builder()
        .schema(OBJECT_SCHEMA)
        .schemaRef(OBJECT_SCHEMA_REF)
        .ogcApiMediaType(MEDIA_TYPE)
        .build();
  }

  @Override
  public Object getEntity(
      Tileset3d tileset,
      List<Link> links,
      Optional<String> collectionId,
      OgcApi api,
      ApiRequestContext requestContext) {
    try {
      return Tiles3dVersion2.deriveTileset(tileset);
    } catch (IOException e) {
      throw new IllegalStateException("Could not write 3D Tiles 2.0 tileset", e);
    }
  }
}
