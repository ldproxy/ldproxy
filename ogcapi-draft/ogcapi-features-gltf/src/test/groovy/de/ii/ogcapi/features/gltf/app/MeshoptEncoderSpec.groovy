/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app

import com.google.common.hash.Hashing
import spock.lang.Specification

/** The expected values have been created with meshoptimizer 0.25. */
class MeshoptEncoderSpec extends Specification {

    static final List<Integer> GRID = (0..<16).collectMany {
        def a = it.intdiv(4) * 5 + it % 4
        [a, a + 1, a + 5, a + 1, a + 6, a + 5]
    }

    def "attributes are encoded like in the reference implementation"() {
        given:
        def data = (0..<320).collect { (it % 8) * (it >> 4) as byte } as byte[]

        expect:
        MeshoptEncoder.encodeAttributes(data, 8).encodeBase64().toString() == "oAAVCIiIiIiIiIiIiAAAKgBAQEBAQEBAQEBAQEBAQEBAQEBAAAAAACoAYGBgYGBgYGBgYGBgYGBgYGBgYAAAAAAqAICAgICAgICAgICAgICAgICAgIAAAAAAKgCgoKCgoKCgoKCgoKCgoKCgoKCgAAAAACoAwMDAwMDAwMDAwMDAwMDAwMDAwAAAAAAqAODg4ODg4ODg4ODg4ODg4ODg4OAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
    }

    def "attributes with several blocks and incompressible values are encoded like in the reference implementation"() {
        given:
        def data = (0..<1200).collect { ((it * 37) ^ (it >> 3)) as byte } as byte[]

        when:
        def encoded = MeshoptEncoder.encodeAttributes(data, 4)

        then:
        encoded.length == 1269
        Hashing.sha256().hashBytes(encoded).toString() == "dad7a74803a983f759eca34b2d56479e974dbc59715c4c3a5ddefdf679a3d342"
    }

    def "triangles are encoded like in the reference implementation"() {
        expect:
        MeshoptEncoder.encodeTriangles(indices as int[]).encodeBase64().toString() == expected

        where:
        indices                                            || expected
        GRID                                               || "4f4eEA4QDhAOzh4WDhUOFA7OHhQOFA4UDs4eFA4UDhQODwoAdodWZ3iphmWJaJgBaQAA"
        GRID + GRID.take(6) + [700, 3, 70000, 2, 2, 1]     || "4f4eEA4QDhAOzh4WDhUOFA7OHhQOFA4UDs4eFA4UDhQO/gD//w8K/y8C//YK8QraxQj128UIAAB2h1ZneKmGZYlomAFpAAA="
    }

    def "index sequences are encoded like in the reference implementation"() {
        expect:
        MeshoptEncoder.encodeIndices([0, 1, 1, 2, 2, 0, 100, 101, 3, 4, 70000, 5] as int[]).encodeBase64().toString() == "0QAEAAQABpEDBQwErYgRBAAAAAA="
    }

    def "invalid input is rejected"() {
        when:
        MeshoptEncoder.encodeAttributes(new byte[length], stride)

        then:
        thrown(IllegalArgumentException)

        where:
        length | stride
        6      | 6
        10     | 4
        260    | 260
    }
}
