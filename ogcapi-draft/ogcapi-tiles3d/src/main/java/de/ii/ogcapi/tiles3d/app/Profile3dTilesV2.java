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
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.tiles3d.domain.Tile3dProviders;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;

/** 3D Tiles 2.0, only for tilesets that can be derived from the 1.1 tileset. */
@Singleton
@AutoBind
public class Profile3dTilesV2 extends Profile3dTiles {

  static final String ID = "3dtiles-v2";

  private final Tile3dProviders tile3dProviders;

  @Inject
  Profile3dTilesV2(ExtensionRegistry extensionRegistry, Tile3dProviders tile3dProviders) {
    super(extensionRegistry);
    this.tile3dProviders = tile3dProviders;
  }

  @Override
  public String getId() {
    return ID;
  }

  @Override
  public String getLabel() {
    return "3D Tiles 2.0";
  }

  @Override
  public ApiMediaType getMediaType() {
    return Format3dTilesTilesetGltf.MEDIA_TYPE;
  }

  @Override
  public boolean isEnabledForApi(OgcApiDataV2 apiData) {
    return super.isEnabledForApi(apiData)
        && Tiles3dVersion2.isAvailable(tile3dProviders, apiData, Optional.empty());
  }

  @Override
  public boolean isEnabledForApi(OgcApiDataV2 apiData, String collectionId) {
    return super.isEnabledForApi(apiData, collectionId)
        && Tiles3dVersion2.isAvailable(
            tile3dProviders, apiData, apiData.getCollectionData(collectionId));
  }
}
