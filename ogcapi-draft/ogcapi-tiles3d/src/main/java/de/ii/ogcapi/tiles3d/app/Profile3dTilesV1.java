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
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** 3D Tiles 1.0 or 1.1, both versions use the same media type and are supported by all clients. */
@Singleton
@AutoBind
public class Profile3dTilesV1 extends Profile3dTiles {

  static final String ID = "3dtiles-v1";

  @Inject
  Profile3dTilesV1(ExtensionRegistry extensionRegistry) {
    super(extensionRegistry);
  }

  @Override
  public String getId() {
    return ID;
  }

  @Override
  public String getLabel() {
    return "3D Tiles 1.x";
  }

  @Override
  public ApiMediaType getMediaType() {
    return Format3dTilesTilesetJson.MEDIA_TYPE;
  }
}
