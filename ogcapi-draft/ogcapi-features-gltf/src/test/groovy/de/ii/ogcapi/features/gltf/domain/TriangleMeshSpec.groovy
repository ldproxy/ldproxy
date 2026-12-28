/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.domain

import de.ii.xtraplatform.geometries.domain.Axes
import de.ii.xtraplatform.geometries.domain.Polygon
import de.ii.xtraplatform.geometries.domain.PolyhedralSurface
import de.ii.xtraplatform.geometries.domain.PositionList
import spock.lang.Specification

class TriangleMeshSpec extends Specification {

    static final A = [0d, 0d, 0d]
    static final B = [10d, 0d, 0d]
    static final C = [10d, 10d, 0d]
    static final D = [0d, 10d, 0d]

    def "repeated points are removed: #ring"() {
        when:
        def mesh = mesh([ring])

        then:
        mesh.getVertices().collate(3) == expected
        mesh.getIndices().size() == (expected.size() - 3) * 3

        where:
        ring                     || expected
        [A, B, C, A]             || [A, B, C, A]
        [A, A, B, C, A]          || [A, B, C, A]
        [A, B, C, C, A]          || [A, B, C, A]
        [A, B, C, A, A]          || [A, B, C, A]
        [A, B, B, B, C, D, D, A] || [A, B, C, D, A]
    }

    def "the outline includes the edges of the holes"() {
        given:
        def shell = [A, B, C, D, A]
        def hole = [[2d, 2d, 0d], [2d, 4d, 0d], [4d, 4d, 0d], [4d, 2d, 0d], [2d, 2d, 0d]]

        when:
        def mesh = mesh([shell, hole])
        def points = mesh.getVertices().collate(3)
        def edges = mesh.getOutlineIndices().collate(2)
                .collect { edge -> edge.collect { points[it] } as Set }
                .findAll { it.size() == 2 } as Set

        then:
        edges == [shell, hole].collectMany { ring -> ring.collate(2, 1, false)*.toSet() } as Set
    }

    def "each vertex has the texture coordinates of its point"() {
        given: "a polygon that is skipped, a polygon with a repeated point and a hole that is skipped"
        def line = [A, B, A, A]
        def ring = [A, A, B, C, D, A]
        def hole = [[2d, 2d, 0d], [4d, 2d, 0d], [2d, 2d, 0d], [2d, 2d, 0d]]
        def polygons = [polygon(Axes.XYZ, [line]), polygon(Axes.XYZ, [ring, hole])]
        def textures = [[line], [ring, hole]].collect { rings ->
            polygon(Axes.XY, rings.collect { r -> r.collect { [it[0] / 10, 1 - it[1] / 10] } })
        }

        when:
        def mesh = TriangleMesh.of(PolyhedralSurface.of(polygons), textures, 0d, false, true, true, 0, Optional.empty(), "test")

        then:
        mesh.getVertices().collate(3) == [A, B, C, D, A]
        mesh.getTextureCoordinates().collate(2) == mesh.getVertices().collate(3).collect { [it[0] / 10, 1 - it[1] / 10] }
    }

    static Polygon polygon(Axes axes, List<List<List<Double>>> rings) {
        Polygon.of(rings.collect { PositionList.of(axes, it.flatten() as double[]) })
    }

    static TriangleMesh mesh(List<List<List<Double>>> rings) {
        TriangleMesh.of(PolyhedralSurface.of([polygon(Axes.XYZ, rings)]), [], 0d, false, true, true, 0, Optional.empty(), "test")
    }
}
