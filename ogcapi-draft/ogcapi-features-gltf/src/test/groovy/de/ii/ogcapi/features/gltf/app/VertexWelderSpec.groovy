/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app

import spock.lang.Specification

class VertexWelderSpec extends Specification {

    static final List<Double> A = [0d, 0d, 0d]
    static final List<Double> B = [1d, 0d, 0d]
    static final List<Double> C = [0d, 1d, 0d]
    static final List<Double> UP = [0d, 0d, 1d]
    static final List<Double> SIDE = [1d, 0d, 0d]

    def "vertices with the same attributes are merged"() {
        given:
        def welder = new VertexWelder(C + B + A + C + B + A, UP * 6, [0] * 6, [])

        expect:
        welder.weld([2, 1, 0, 5, 4, 3]) == [0, 1, 2, 0, 1, 2]
        welder.getVertices() == A + B + C
        welder.getNormals() == UP * 3
        welder.getFeatureIds() == [0, 0, 0]
    }

    def "vertices with different normals or features are kept"() {
        given:
        def welder = new VertexWelder(A * 3, UP + SIDE + UP, [0, 0, 1], [])

        expect:
        welder.weld([0, 1, 2]) == [0, 1, 2]
        welder.getFeatureIds() == [0, 0, 1]
    }

    def "vertices with different texture coordinates are kept"() {
        given:
        def welder = new VertexWelder(A * 3, UP * 3, [0] * 3, [1d, 2d, 1d, 3d, 1d, 2d])

        expect:
        welder.weld([0, 1, 2]) == [0, 1, 0]
        welder.getTextureCoordinates() == [1d, 2d, 1d, 3d]
    }

    def "vertices that are only used by the outline are kept, unused vertices are dropped"() {
        given:
        def welder = new VertexWelder(A + B + C, [], [0] * 3, [])

        expect:
        welder.weld([0, 0, 0]) == [0, 0, 0]
        welder.weld([0, 2]) == [0, 1]
        welder.getVertices() == A + C
        welder.getNormals().isEmpty()
    }
}
