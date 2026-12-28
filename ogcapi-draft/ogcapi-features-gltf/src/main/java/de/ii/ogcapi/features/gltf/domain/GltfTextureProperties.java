/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.domain;

import de.ii.xtraplatform.features.domain.FeatureSchema;
import de.ii.xtraplatform.features.domain.SchemaBase;
import de.ii.xtraplatform.features.domain.SchemaBase.Type;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** The feature properties with the images and the texture coordinates. */
public final class GltfTextureProperties {

  public static final String TEXTURES = "textures";
  public static final String ID = "id";
  public static final String IMAGE = "image";
  public static final String TEXTURE_ID = "textureId";
  public static final String LOD_2_TEXTURE_COORDINATES = "lod2TextureCoordinates";
  public static final String LOD_3_TEXTURE_COORDINATES = "lod3TextureCoordinates";

  private static final Set<String> NAMES =
      Set.of(TEXTURES, TEXTURE_ID, LOD_2_TEXTURE_COORDINATES, LOD_3_TEXTURE_COORDINATES);

  private GltfTextureProperties() {}

  /**
   * @param featureType a feature type
   * @return the reason why the feature type cannot have textures, empty if it is valid
   */
  public static Optional<String> validate(FeatureSchema featureType) {
    FeatureSchema textures = featureType.getPropertyMap().get(TEXTURES);

    if (Objects.isNull(textures)
        || textures.getType() != Type.OBJECT_ARRAY
        || !textures.getPropertyMap().containsKey(ID)
        || !textures.getPropertyMap().containsKey(IMAGE)) {
      return Optional.of(
          "The feature property 'textures' must be an array of objects with the properties 'id' and 'image'.");
    }
    if (featureType.getAllNestedProperties().stream()
        .noneMatch(property -> TEXTURE_ID.equals(property.getName()))) {
      return Optional.of("The objects in 'surfaces' must have the property 'textureId'.");
    }

    return Optional.empty();
  }

  /**
   * The values of the properties can be large, so they should not be read if they are not used.
   *
   * @param featureType a feature type
   * @return the paths of all other properties; empty, if there are no properties for textures
   */
  public static List<String> getOtherProperties(FeatureSchema featureType) {
    List<String> others =
        featureType.getAllNestedProperties().stream()
            .filter(property -> property.getProperties().isEmpty())
            .map(SchemaBase::getFullPath)
            .filter(path -> path.stream().noneMatch(NAMES::contains))
            .map(path -> String.join(".", path))
            .distinct()
            .toList();
    boolean hasTextures =
        featureType.getAllNestedProperties().stream()
            .anyMatch(property -> NAMES.contains(property.getName()));

    return hasTextures ? others : List.of();
  }
}
