/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import de.ii.xtraplatform.geometries.domain.Polygon;
import de.ii.xtraplatform.geometries.domain.PolyhedralSurface;
import java.util.List;
import java.util.Optional;
import org.immutables.value.Value;

@Value.Immutable
@Value.Style(deepImmutablesDetection = true)
@JsonDeserialize(builder = ImmutableMeshSurface.Builder.class)
interface MeshSurface {

  PolyhedralSurface getGeometry();

  Optional<String> getSurfaceType();

  /** The image for the surface. */
  Optional<String> getTexture();

  /**
   * The positions in the image, empty or with the same polygons, rings and points as the geometry.
   */
  List<Polygon> getTextureCoordinates();

  static MeshSurface of(PolyhedralSurface geometry) {
    return ImmutableMeshSurface.builder().geometry(geometry).build();
  }

  static MeshSurface of(PolyhedralSurface geometry, String surfaceType) {
    return ImmutableMeshSurface.builder().geometry(geometry).surfaceType(surfaceType).build();
  }

  static MeshSurface of(PolyhedralSurface geometry, Optional<String> surfaceType) {
    return ImmutableMeshSurface.builder().geometry(geometry).surfaceType(surfaceType).build();
  }
}
