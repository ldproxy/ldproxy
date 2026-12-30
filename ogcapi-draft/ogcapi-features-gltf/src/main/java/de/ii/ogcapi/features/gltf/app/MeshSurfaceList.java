/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.google.common.collect.ImmutableList;
import de.ii.ogcapi.features.gltf.domain.GltfTextureProperties;
import de.ii.xtraplatform.features.domain.PropertyBase;
import de.ii.xtraplatform.geometries.domain.Geometry;
import de.ii.xtraplatform.geometries.domain.GeometryCollection;
import de.ii.xtraplatform.geometries.domain.MultiPolygon;
import de.ii.xtraplatform.geometries.domain.Polygon;
import de.ii.xtraplatform.geometries.domain.PolyhedralSurface;
import de.ii.xtraplatform.geometries.domain.transform.MinMaxDeriver;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import org.immutables.value.Value;

@Value.Immutable
@Value.Style(deepImmutablesDetection = true)
@JsonDeserialize(builder = ImmutableMeshSurfaceList.Builder.class)
interface MeshSurfaceList {

  String LOD_1_SOLID = "lod1Solid";
  String LOD_2_SOLID = "lod2Solid";
  String LOD_3_SOLID = "lod3Solid";
  String SURFACES = "surfaces";
  String SURFACE_TYPE = "surfaceType";
  String LOD_2_MULTI_SURFACE = "lod2MultiSurface";
  String LOD_3_MULTI_SURFACE = "lod3MultiSurface";
  String CONSISTS_OF_BUILDING_PART = "consistsOfBuildingPart";
  String OUTER_BUILDING_INSTALLATION = "outerBuildingInstallation";
  String NO_TEXTURE = "";

  // in order of preference, the first level of detail with a geometry is used
  List<String> SOLIDS = List.of(LOD_3_SOLID, LOD_2_SOLID, LOD_1_SOLID);
  List<String> MULTI_SURFACES = List.of(LOD_3_MULTI_SURFACE, LOD_2_MULTI_SURFACE);

  Map<String, String> TEXTURE_COORDINATES =
      Map.of(
          LOD_3_MULTI_SURFACE,
          GltfTextureProperties.LOD_3_TEXTURE_COORDINATES,
          LOD_2_MULTI_SURFACE,
          GltfTextureProperties.LOD_2_TEXTURE_COORDINATES);

  static MeshSurfaceList of() {
    return ImmutableMeshSurfaceList.builder().build();
  }

  static MeshSurfaceList of(FeatureGltf building) {
    return of(building, false);
  }

  static MeshSurfaceList of(FeatureGltf building, boolean withTextures) {
    ImmutableMeshSurfaceList.Builder meshSurfaceBuilder = ImmutableMeshSurfaceList.builder();

    building
        .findPropertyByPath(CONSISTS_OF_BUILDING_PART)
        .map(PropertyBase::getNestedProperties)
        .ifPresentOrElse(
            buildingParts ->
                buildingParts.forEach(
                    buildingPart ->
                        collectSurfaces(
                            meshSurfaceBuilder, buildingPart.getNestedProperties(), withTextures)),
            () -> collectSurfaces(meshSurfaceBuilder, building.getProperties(), withTextures));

    return meshSurfaceBuilder.build();
  }

  List<MeshSurface> getMeshSurfaces();

  @Value.Derived
  default boolean isEmpty() {
    return getMeshSurfaces().isEmpty();
  }

  @Value.Derived
  @Nullable
  default double[][] getMinMax() {
    // determine the bounding box; eventually we will translate vertices to the center of the
    // feature to have smaller values (glTF uses float)
    MinMaxDeriver visitor = new MinMaxDeriver();
    GeometryCollection geom =
        GeometryCollection.of(
            (List<Geometry<?>>)
                (List<?>) getMeshSurfaces().stream().map(MeshSurface::getGeometry).toList());
    return geom.accept(visitor);
  }

  private static void collectSurfaces(
      ImmutableMeshSurfaceList.Builder meshSurfaceBuilder,
      List<PropertyGltf> properties,
      boolean withTextures) {
    if (!addSurfaces(meshSurfaceBuilder, properties, withTextures)) {
      addSolid(meshSurfaceBuilder, properties);
    }

    // building installations are not part of the shell of the building
    findProperty(properties, OUTER_BUILDING_INSTALLATION)
        .map(PropertyBase::getNestedProperties)
        .ifPresent(
            installations ->
                installations.forEach(
                    installation ->
                        addSurfaces(
                            meshSurfaceBuilder, installation.getNestedProperties(), withTextures)));
  }

  private static void addSolid(
      ImmutableMeshSurfaceList.Builder meshSurfaceBuilder, List<PropertyGltf> properties) {
    SOLIDS.stream()
        .map(solid -> findProperty(properties, solid))
        .flatMap(Optional::stream)
        .map(PropertyGltf::getGeometry)
        .filter(PolyhedralSurface.class::isInstance)
        .map(PolyhedralSurface.class::cast)
        .findFirst()
        .ifPresent(solid -> meshSurfaceBuilder.addMeshSurfaces(MeshSurface.of(solid)));
  }

  private static boolean addSurfaces(
      ImmutableMeshSurfaceList.Builder meshSurfaceBuilder,
      List<PropertyGltf> properties,
      boolean withTextures) {
    List<PropertyGltf> surfaces =
        findProperty(properties, SURFACES)
            .map(PropertyBase::getNestedProperties)
            .orElse(ImmutableList.of());

    // never mix surfaces from different levels of detail
    for (String multiSurface : MULTI_SURFACES) {
      // surfaces with the same type and the same texture are combined
      Map<List<String>, List<Polygon>> polygons = new LinkedHashMap<>();
      Map<List<String>, List<Polygon>> textureCoordinates = new HashMap<>();
      for (PropertyGltf surface : surfaces) {
        List<Polygon> surfacePolygons = getPolygons(surface, multiSurface);
        if (surfacePolygons.isEmpty()) {
          continue;
        }

        List<Polygon> surfaceCoordinates =
            withTextures ? getPolygons(surface, TEXTURE_COORDINATES.get(multiSurface)) : List.of();
        String texture =
            haveSamePoints(surfacePolygons, surfaceCoordinates)
                ? getValue(surface, GltfTextureProperties.TEXTURE_ID).orElse(NO_TEXTURE)
                : NO_TEXTURE;
        List<String> key = List.of(getSurfaceType(surface), texture);

        polygons.computeIfAbsent(key, ignore -> new ArrayList<>()).addAll(surfacePolygons);
        if (!NO_TEXTURE.equals(texture)) {
          textureCoordinates
              .computeIfAbsent(key, ignore -> new ArrayList<>())
              .addAll(surfaceCoordinates);
        }
      }

      if (!polygons.isEmpty()) {
        polygons.forEach(
            (key, value) ->
                meshSurfaceBuilder.addMeshSurfaces(
                    ImmutableMeshSurface.builder()
                        .geometry(PolyhedralSurface.of(value))
                        .surfaceType(
                            Optional.of(key.get(0))
                                .filter(type -> !SurfaceType.UNKNOWN.getLabel().equals(type)))
                        .texture(Optional.of(key.get(1)).filter(id -> !NO_TEXTURE.equals(id)))
                        .textureCoordinates(textureCoordinates.getOrDefault(key, List.of()))
                        .build()));
        return true;
      }
    }

    return false;
  }

  private static String getSurfaceType(PropertyGltf surface) {
    return getValue(surface, SURFACE_TYPE)
        .map(type -> type.toLowerCase(Locale.ROOT))
        .orElse(SurfaceType.UNKNOWN.getLabel());
  }

  private static Optional<String> getValue(PropertyGltf object, String name) {
    return findProperty(object.getNestedProperties(), name).map(PropertyGltf::getFirstValue);
  }

  private static boolean haveSamePoints(List<Polygon> polygons, List<Polygon> others) {
    return getNumberOfPoints(polygons).equals(getNumberOfPoints(others));
  }

  private static List<List<Integer>> getNumberOfPoints(List<Polygon> polygons) {
    return polygons.stream()
        .map(
            polygon ->
                polygon.getValue().stream().map(ring -> ring.getValue().getNumPositions()).toList())
        .toList();
  }

  /** The encoded images by their id. */
  static Map<String, byte[]> getTextures(FeatureGltf building) {
    Map<String, byte[]> textures = new LinkedHashMap<>();

    findProperty(building.getProperties(), GltfTextureProperties.TEXTURES)
        .map(PropertyBase::getNestedProperties)
        .orElse(ImmutableList.of())
        .forEach(
            texture -> {
              Optional<String> id = getValue(texture, GltfTextureProperties.ID);
              Optional<String> image = getValue(texture, GltfTextureProperties.IMAGE);
              if (id.isPresent() && image.isPresent()) {
                // databases may add line breaks
                textures.put(id.get(), Base64.getMimeDecoder().decode(image.get()));
              }
            });

    return textures;
  }

  private static List<Polygon> getPolygons(PropertyGltf surface, String multiSurface) {
    return surface.getNestedProperties().stream()
        .filter(p -> multiSurface.equals(p.getLastPathSegment()))
        .map(PropertyGltf::getGeometry)
        .filter(MultiPolygon.class::isInstance)
        .map(MultiPolygon.class::cast)
        .map(MultiPolygon::getValue)
        .flatMap(List::stream)
        .toList();
  }

  private static Optional<PropertyGltf> findProperty(List<PropertyGltf> properties, String name) {
    return properties.stream().filter(p -> name.equals(p.getLastPathSegment())).findFirst();
  }
}
