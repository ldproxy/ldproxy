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
import de.ii.xtraplatform.features.domain.PropertyBase;
import de.ii.xtraplatform.geometries.domain.Geometry;
import de.ii.xtraplatform.geometries.domain.GeometryCollection;
import de.ii.xtraplatform.geometries.domain.MultiPolygon;
import de.ii.xtraplatform.geometries.domain.Polygon;
import de.ii.xtraplatform.geometries.domain.PolyhedralSurface;
import de.ii.xtraplatform.geometries.domain.transform.MinMaxDeriver;
import java.util.ArrayList;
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

  // in order of preference, the first level of detail with a geometry is used
  List<String> SOLIDS = List.of(LOD_3_SOLID, LOD_2_SOLID, LOD_1_SOLID);
  List<String> MULTI_SURFACES = List.of(LOD_3_MULTI_SURFACE, LOD_2_MULTI_SURFACE);

  static MeshSurfaceList of() {
    return ImmutableMeshSurfaceList.builder().build();
  }

  static MeshSurfaceList of(FeatureGltf building) {
    ImmutableMeshSurfaceList.Builder meshSurfaceBuilder = ImmutableMeshSurfaceList.builder();

    building
        .findPropertyByPath(CONSISTS_OF_BUILDING_PART)
        .map(PropertyBase::getNestedProperties)
        .ifPresentOrElse(
            buildingParts ->
                buildingParts.forEach(
                    buildingPart ->
                        collectSolidSurfaces(
                            meshSurfaceBuilder, buildingPart.getNestedProperties())),
            () -> collectSolidSurfaces(meshSurfaceBuilder, building.getProperties()));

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

  private static void collectSolidSurfaces(
      ImmutableMeshSurfaceList.Builder meshSurfaceBuilder, List<PropertyGltf> properties) {
    if (!addSurfaces(meshSurfaceBuilder, properties)) {
      addSolid(meshSurfaceBuilder, properties);
    }

    // building installations are not part of the shell of the building
    findProperty(properties, OUTER_BUILDING_INSTALLATION)
        .map(PropertyBase::getNestedProperties)
        .ifPresent(
            installations ->
                installations.forEach(
                    installation ->
                        addSurfaces(meshSurfaceBuilder, installation.getNestedProperties())));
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
      ImmutableMeshSurfaceList.Builder meshSurfaceBuilder, List<PropertyGltf> properties) {
    List<PropertyGltf> surfaces =
        findProperty(properties, SURFACES)
            .map(PropertyBase::getNestedProperties)
            .orElse(ImmutableList.of());

    // never mix surfaces from different levels of detail
    for (String multiSurface : MULTI_SURFACES) {
      Map<String, List<Polygon>> polygonsByType = new LinkedHashMap<>();
      for (PropertyGltf surface : surfaces) {
        List<Polygon> polygons = getPolygons(surface, multiSurface);
        if (!polygons.isEmpty()) {
          polygonsByType
              .computeIfAbsent(getSurfaceType(surface), ignore -> new ArrayList<>())
              .addAll(polygons);
        }
      }

      if (!polygonsByType.isEmpty()) {
        polygonsByType.forEach(
            (surfaceType, polygons) ->
                meshSurfaceBuilder.addMeshSurfaces(
                    MeshSurface.of(
                        PolyhedralSurface.of(polygons),
                        SurfaceType.UNKNOWN.getLabel().equals(surfaceType)
                            ? Optional.empty()
                            : Optional.of(surfaceType))));
        return true;
      }
    }

    return false;
  }

  private static String getSurfaceType(PropertyGltf surface) {
    return findProperty(surface.getNestedProperties(), SURFACE_TYPE)
        .map(PropertyGltf::getFirstValue)
        .map(type -> type.toLowerCase(Locale.ROOT))
        .orElse(SurfaceType.UNKNOWN.getLabel());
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
