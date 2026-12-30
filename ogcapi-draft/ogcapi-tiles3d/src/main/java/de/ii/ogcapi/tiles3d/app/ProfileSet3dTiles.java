/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.tiles3d.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.ProfileSet;
import de.ii.ogcapi.tiles3d.domain.Tiles3dConfiguration;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Set;

/** The versions of 3D Tiles. There is no media type, because it depends on the version. */
@Singleton
@AutoBind
public class ProfileSet3dTiles extends ProfileSet {

  static final String ID = "3dtiles";

  @Inject
  ProfileSet3dTiles(ExtensionRegistry extensionRegistry) {
    super(extensionRegistry, null);
  }

  @Override
  public Set<ResourceType> getResourceTypes() {
    return Set.of(ResourceType.TILESET_3D);
  }

  @Override
  public String getId() {
    return ID;
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return Tiles3dConfiguration.class;
  }
}
