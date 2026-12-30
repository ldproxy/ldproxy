/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app

import de.ii.xtraplatform.features.domain.PropertyBase
import de.ii.xtraplatform.geometries.domain.Axes
import de.ii.xtraplatform.geometries.domain.Geometry
import de.ii.xtraplatform.geometries.domain.MultiPolygon
import de.ii.xtraplatform.geometries.domain.Polygon
import de.ii.xtraplatform.geometries.domain.PolyhedralSurface
import de.ii.xtraplatform.geometries.domain.PositionList
import spock.lang.Specification

class MeshSurfaceListSpec extends Specification {

    def "the solid with the highest level of detail is used"() {
        given:
        def building = feature(solids.collect { name, z -> geometry([name], PolyhedralSurface.of([polygon(z)])) })

        when:
        def surfaces = MeshSurfaceList.of(building).getMeshSurfaces()

        then:
        surfaces.size() == 1
        z(surfaces[0]) == expected
        surfaces[0].getSurfaceType().isEmpty()

        where:
        solids                                         || expected
        [lod1Solid: 1d]                                || 1d
        [lod1Solid: 1d, lod2Solid: 2d]                 || 2d
        [lod1Solid: 1d, lod2Solid: 2d, lod3Solid: 3d]  || 3d
        [lod3Solid: 3d, lod1Solid: 1d]                 || 3d
    }

    def "surfaces take precedence over solids and are grouped by type"() {
        given:
        def building = feature([
                geometry(["lod3Solid"], PolyhedralSurface.of([polygon(9d)])),
                array(["surfaces"], [
                        surface(["surfaces"], "roof", [lod3MultiSurface: 3d]),
                        surface(["surfaces"], "Wall", [lod3MultiSurface: 4d]),
                        surface(["surfaces"], "wall", [lod3MultiSurface: 5d])])])

        when:
        def surfaces = MeshSurfaceList.of(building).getMeshSurfaces()

        then:
        surfaces*.getSurfaceType()*.get() == ["roof", "wall"]
        surfaces*.getGeometry()*.getValue()*.size() == [1, 2]
    }

    def "surfaces of different levels of detail are not mixed"() {
        given:
        def building = feature([
                array(["surfaces"], [
                        surface(["surfaces"], "roof", [lod2MultiSurface: 2d]),
                        surface(["surfaces"], "roof", [lod3MultiSurface: 3d]),
                        surface(["surfaces"], "wall", [lod2MultiSurface: 2d])])])

        when:
        def surfaces = MeshSurfaceList.of(building).getMeshSurfaces()

        then:
        surfaces.size() == 1
        z(surfaces[0]) == 3d
    }

    def "the solid is used, if the surfaces have no geometry"() {
        given:
        def building = feature([
                geometry(["lod2Solid"], PolyhedralSurface.of([polygon(2d)])),
                array(["surfaces"], [surface(["surfaces"], "roof", [:])])])

        when:
        def surfaces = MeshSurfaceList.of(building).getMeshSurfaces()

        then:
        surfaces.size() == 1
        z(surfaces[0]) == 2d
    }

    def "building installations are added to the building"() {
        given:
        def path = ["outerBuildingInstallation"]
        def installation = object(path, [
                array(path + "surfaces", [surface(path + "surfaces", "roof", [lod3MultiSurface: 7d])])])
        def building = feature([
                geometry(["lod3Solid"], PolyhedralSurface.of([polygon(3d)])),
                array(path, [installation])])

        when:
        def surfaces = MeshSurfaceList.of(building).getMeshSurfaces()

        then:
        surfaces.collect { z(it) } == [3d, 7d]
    }

    private static double z(MeshSurface surface) {
        surface.getGeometry().getValue()[0].getValue()[0].getValue().getCoordinates()[2]
    }

    private static Polygon polygon(double z) {
        Polygon.of([PositionList.of(Axes.XYZ, [0, 0, z, 1, 0, z, 1, 1, z, 0, 0, z] as double[])])
    }

    private static FeatureGltf feature(List<PropertyGltf> properties) {
        def feature = ModifiableFeatureGltf.create()
        properties.each { feature.addProperties(it) }
        feature
    }

    private static PropertyGltf surface(List<String> path, String type, Map<String, Double> geometries) {
        def value = property(PropertyBase.Type.VALUE, path + "surfaceType").value(type)
        object(path, [value] + geometries.collect { name, z ->
            geometry(path + name, MultiPolygon.of([polygon(z)]))
        })
    }

    private static PropertyGltf geometry(List<String> path, Geometry<?> geometry) {
        property(PropertyBase.Type.GEOMETRY, path).geometry(geometry)
    }

    private static PropertyGltf array(List<String> path, List<PropertyGltf> nested) {
        nest(property(PropertyBase.Type.ARRAY, path), nested)
    }

    private static PropertyGltf object(List<String> path, List<PropertyGltf> nested) {
        nest(property(PropertyBase.Type.OBJECT, path), nested)
    }

    private static PropertyGltf nest(PropertyGltf property, List<PropertyGltf> nested) {
        nested.each { property.addNestedProperties(it) }
        property
    }

    private static ModifiablePropertyGltf property(PropertyBase.Type type, List<String> path) {
        ModifiablePropertyGltf.create().type(type).propertyPath(path)
    }
}
