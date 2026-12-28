/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Merges vertices that have the same attributes and numbers the vertices in the order of their
 * first use. Vertices that are not used by a triangle or an outline are dropped.
 */
final class VertexWelder {

  private record Vertex(
      double x,
      double y,
      double z,
      double normalX,
      double normalY,
      double normalZ,
      int feature,
      double textureU,
      double textureV) {}

  private final List<Double> vertices;
  private final List<Double> normals;
  private final List<Integer> featureIds;
  private final List<Double> textureCoordinates;
  private final List<Double> weldedVertices = new ArrayList<>();
  private final List<Double> weldedNormals = new ArrayList<>();
  private final List<Integer> weldedFeatureIds = new ArrayList<>();
  private final List<Double> weldedTextureCoordinates = new ArrayList<>();
  private final Map<Vertex, Integer> known = new HashMap<>();
  private final int[] newIndices;

  /**
   * @param vertices three coordinates for each vertex, as they are written to the model
   * @param normals three coordinates for each vertex or empty
   * @param featureIds the feature of each vertex, all its textures are in the same image
   * @param textureCoordinates two coordinates for each vertex or empty
   */
  VertexWelder(
      List<Double> vertices,
      List<Double> normals,
      List<Integer> featureIds,
      List<Double> textureCoordinates) {
    this.vertices = vertices;
    this.normals = normals;
    this.featureIds = featureIds;
    this.textureCoordinates = textureCoordinates;
    this.newIndices = new int[vertices.size() / 3];
    Arrays.fill(newIndices, -1);
  }

  List<Integer> weld(List<Integer> indices) {
    List<Integer> welded = new ArrayList<>(indices.size());
    for (int index : indices) {
      if (newIndices[index] == -1) {
        newIndices[index] = add(index);
      }
      welded.add(newIndices[index]);
    }
    return welded;
  }

  List<Double> getVertices() {
    return weldedVertices;
  }

  List<Double> getNormals() {
    return weldedNormals;
  }

  List<Integer> getFeatureIds() {
    return weldedFeatureIds;
  }

  List<Double> getTextureCoordinates() {
    return weldedTextureCoordinates;
  }

  private int add(int index) {
    boolean withNormals = !normals.isEmpty();
    boolean withTextures = !textureCoordinates.isEmpty();
    Vertex vertex =
        new Vertex(
            vertices.get(index * 3),
            vertices.get(index * 3 + 1),
            vertices.get(index * 3 + 2),
            withNormals ? normals.get(index * 3) : 0d,
            withNormals ? normals.get(index * 3 + 1) : 0d,
            withNormals ? normals.get(index * 3 + 2) : 0d,
            featureIds.get(index),
            withTextures ? textureCoordinates.get(index * 2) : 0d,
            withTextures ? textureCoordinates.get(index * 2 + 1) : 0d);
    int next = weldedFeatureIds.size();
    Integer existing = known.putIfAbsent(vertex, next);
    if (existing != null) {
      return existing;
    }

    weldedVertices.addAll(vertices.subList(index * 3, index * 3 + 3));
    if (withNormals) {
      weldedNormals.addAll(normals.subList(index * 3, index * 3 + 3));
    }
    if (withTextures) {
      weldedTextureCoordinates.addAll(textureCoordinates.subList(index * 2, index * 2 + 2));
    }
    weldedFeatureIds.add(vertex.feature());
    return next;
  }
}
