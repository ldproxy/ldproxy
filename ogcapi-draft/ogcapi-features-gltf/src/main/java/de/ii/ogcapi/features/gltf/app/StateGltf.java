/*
 * Copyright 2023 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.immutables.value.Value;

@Value.Modifiable
public class StateGltf {

  @Value.Default
  Map<String, ByteArrayOutputStream> getBuffers() {
    return new HashMap<>();
  }

  @Value.Default
  int getNextFeatureId() {
    return 0;
  }

  @Value.Default
  List<Double> getVertices() {
    return new ArrayList<>();
  }

  @Value.Default
  List<Double> getNormals() {
    return new ArrayList<>();
  }

  @Value.Default
  List<Integer> getIndices() {
    return new ArrayList<>();
  }

  @Value.Default
  List<Integer> getFeatureIds() {
    return new ArrayList<>();
  }

  @Value.Default
  List<Integer> getOutline() {
    return new ArrayList<>();
  }

  /** The positions in the images, two coordinates for each vertex; empty without textures. */
  @Value.Default
  List<Double> getTextureCoordinates() {
    return new ArrayList<>();
  }

  /** The image for each vertex, an empty string without an image; empty without textures. */
  @Value.Default
  List<String> getTextureIds() {
    return new ArrayList<>();
  }

  /** For each surface, the id of the first surface of the same building. */
  @Value.Default
  List<Integer> getFirstSurfaces() {
    return new ArrayList<>();
  }

  /** The buildings with a texture, identified by the id of the first surface. */
  @Value.Default
  Set<Integer> getTexturedBuildings() {
    return new HashSet<>();
  }

  /** The encoded images by their id. */
  @Value.Default
  Map<String, byte[]> getTextures() {
    return new HashMap<>();
  }

  /** The combined images, in the order of the materials that use them. */
  @Value.Default
  List<TextureAtlas> getTextureAtlases() {
    return new ArrayList<>();
  }

  @Value.Default
  int getIndexCount() {
    return 0;
  }

  @Value.Default
  int getSurfaceCount() {
    return 0;
  }

  @Value.Default
  Map<String, Integer> getCurrentBufferViewOffsets() {
    return new HashMap<>();
  }

  /** The number of bytes of each index in the buffers with indices. */
  @Value.Default
  Map<String, Integer> getIndexStrides() {
    return new HashMap<>();
  }

  @Value.Default
  int getNextAccessorId() {
    return 0;
  }

  @Value.Default
  int getNextMeshId() {
    return 0;
  }

  @Value.Default
  int getNextNodeId() {
    return 0;
  }
}
