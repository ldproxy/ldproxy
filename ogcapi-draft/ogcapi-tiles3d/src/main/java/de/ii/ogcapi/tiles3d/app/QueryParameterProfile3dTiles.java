/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.tiles3d.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.common.domain.QueryParameterProfile;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.Profile;
import de.ii.ogcapi.foundation.domain.ProfileExtension.ResourceType;
import de.ii.ogcapi.foundation.domain.SchemaValidator;
import de.ii.ogcapi.foundation.domain.SpecificationMaturity;
import de.ii.ogcapi.tiles3d.domain.Tiles3dConfiguration;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Optional;

/**
 * @title profile
 * @endpoints 3D Tiles Tileset
 * @langEn Selects the version of 3D Tiles. `3dtiles-v1` is version 1.0 or 1.1, `3dtiles-v2` is
 *     version 2.0. If no value is provided, the default version is used, unless the "Accept" header
 *     excludes the media type of that version. The parameter has no effect on the HTML
 *     representation.
 * @langDe Wählt die Version von 3D Tiles aus. `3dtiles-v1` ist Version 1.0 oder 1.1, `3dtiles-v2`
 *     ist Version 2.0. Wenn kein Wert angegeben wird, wird die Standardversion verwendet, außer der
 *     "Accept"-Header schließt den Media-Type dieser Version aus. Der Parameter hat keine
 *     Auswirkung auf die HTML-Darstellung.
 * @default 3dtiles-v1
 */
@Singleton
@AutoBind
public class QueryParameterProfile3dTiles extends QueryParameterProfile {

  @Inject
  public QueryParameterProfile3dTiles(
      ExtensionRegistry extensionRegistry, SchemaValidator schemaValidator) {
    super(extensionRegistry, schemaValidator);
  }

  @SuppressWarnings("unchecked")
  public static List<Profile> getRequestedProfiles(ApiRequestContext requestContext) {
    return (List<Profile>)
        requestContext.getQueryParameterSet().getTypedValues().getOrDefault(PROFILE, List.of());
  }

  @Override
  public String getId() {
    return "profile3dTiles";
  }

  @Override
  public String getId(String collectionId) {
    return "profile3dTiles_" + collectionId;
  }

  @Override
  public boolean matchesPath(String definitionPath) {
    return definitionPath.endsWith("/3dtiles");
  }

  @Override
  public ResourceType getResourceType() {
    return ResourceType.TILESET_3D;
  }

  @Override
  public int getPriority() {
    return 2;
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return Tiles3dConfiguration.class;
  }

  @Override
  public Optional<SpecificationMaturity> getSpecificationMaturity() {
    return Optional.of(SpecificationMaturity.DRAFT_LDPROXY);
  }
}
