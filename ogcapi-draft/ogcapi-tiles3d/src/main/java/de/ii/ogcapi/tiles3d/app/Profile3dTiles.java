/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.tiles3d.app;

import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.ImmutableLink;
import de.ii.ogcapi.foundation.domain.Link;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.Profile;
import de.ii.ogcapi.foundation.domain.ProfileGeneric;
import de.ii.ogcapi.tiles3d.domain.Tiles3dConfiguration;
import de.ii.xtraplatform.web.domain.URICustomizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;

/** A version of 3D Tiles. The versions use different media types for the tileset. */
public abstract class Profile3dTiles extends ProfileGeneric {

  protected Profile3dTiles(ExtensionRegistry extensionRegistry) {
    super(extensionRegistry);
  }

  /** The versions that are available for the tileset of a collection or of the dataset. */
  static List<Profile3dTiles> getAvailable(
      ExtensionRegistry extensionRegistry, OgcApiDataV2 apiData, Optional<String> collectionId) {
    return extensionRegistry.getExtensionsForType(Profile3dTiles.class).stream()
        .filter(
            profile ->
                collectionId
                    .map(id -> profile.isEnabledForApi(apiData, id))
                    .orElseGet(() -> profile.isEnabledForApi(apiData)))
        .sorted(Comparator.comparing(Profile3dTiles::getId))
        .toList();
  }

  /**
   * A requested version has precedence. Otherwise it is the default version, unless the client does
   * not accept its media type. If the default version is not available, it is the first version.
   */
  static Optional<Profile3dTiles> negotiate(
      List<Profile> requested,
      String defaultVersion,
      List<Profile3dTiles> available,
      Predicate<Profile3dTiles> isAccepted) {
    return available.stream()
        .filter(requested::contains)
        .findFirst()
        .or(
            () ->
                available.stream()
                    .filter(isAccepted)
                    .min(Comparator.comparing(profile -> !profile.getId().equals(defaultVersion))));
  }

  /** Links to the tileset in all versions. The version is explicit, the default may change. */
  static List<Link> getLinks(
      ExtensionRegistry extensionRegistry,
      OgcApiDataV2 apiData,
      Optional<String> collectionId,
      URICustomizer tilesetUri,
      I18n i18n,
      Optional<Locale> language) {
    return getAvailable(extensionRegistry, apiData, collectionId).stream()
        .<Link>map(
            profile ->
                new ImmutableLink.Builder()
                    .href(
                        tilesetUri
                            .copy()
                            .setParameter("f", profile.getMediaType().parameter())
                            .setParameter("profile", profile.getId())
                            .toString())
                    // TODO rel is still unclear
                    .rel("http://www.opengis.net/def/rel/ogc/0.0/tileset-3dtiles")
                    .type(profile.getMediaType().type().toString())
                    .addProfiles(profile)
                    .title(
                        i18n.get("3dtilesVersionLink", language)
                            .replace("{{version}}", profile.getLabel()))
                    .build())
        .toList();
  }

  @Override
  public String getProfileSet() {
    return ProfileSet3dTiles.ID;
  }

  /** The media type of the tileset in this version. */
  public abstract ApiMediaType getMediaType();

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return Tiles3dConfiguration.class;
  }
}
