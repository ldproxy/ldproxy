/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.tiles3d.app

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import de.ii.xtraplatform.tiles3d.domain.spec.ImmutableAssetMetadata
import de.ii.xtraplatform.tiles3d.domain.spec.ImmutableBoundingVolume
import de.ii.xtraplatform.tiles3d.domain.spec.ImmutableImplicitTiling
import de.ii.xtraplatform.tiles3d.domain.spec.ImmutableTile3d
import de.ii.xtraplatform.tiles3d.domain.spec.ImmutableTileset3d
import de.ii.xtraplatform.tiles3d.domain.spec.ImmutableWithUri
import spock.lang.Shared
import spock.lang.Specification

import java.nio.ByteBuffer
import java.nio.ByteOrder

class Tiles3dVersion2Spec extends Specification {

    @Shared
    ObjectMapper mapper = new ObjectMapper()

    def "the tileset is a glTF 2.1 asset with a single implicit root tile"() {
        when:
        JsonNode gltf = mapper.readTree(Tiles3dVersion2.deriveTileset(tileset([0.1d, 0.9d, 0.2d, 1.0d, -5d, 150d]).withUris("http://localhost/3dtiles/")))
        JsonNode node = gltf.at("/nodes/0")

        then:
        gltf.at("/asset/version").asText() == "2.1"
        gltf.at("/asset/copyright").asText() == "someone"
        gltf.at("/scenes/0/nodes/0").asInt() == 0
        gltf.get("nodes").size() == 1
        gltf.at("/extensions/3DTILES_tileset/geometricError").asDouble() == 10000d

        and: "the coordinate reference system is geocentric"
        gltf.at("/extensions/EXT_geospatial_crs/extensions/EXT_geospatial_crs_wkid/wkid").asInt() == 4978

        and: "the bounding volume is the region of the tileset"
        def region = gltf.get("shapes").get(node.at("/boundingVolume/shape").asInt()).at("/extensions/3DTILES_shape_ellipsoid_region")
        region.get("minimumLongitude").asDouble() == 0.1d
        region.get("minimumLatitude").asDouble() == 0.9d
        region.get("maximumLongitude").asDouble() == 0.2d
        region.get("maximumLatitude").asDouble() == 1.0d
        region.get("minimumHeight").asDouble() == -5d
        region.get("maximumHeight").asDouble() == 150d

        and: "the tiling scheme is unchanged"
        node.at("/extensions/3DTILES_tileset/geometricError").asDouble() == 384d
        node.at("/extensions/3DTILES_tileset/refine").asText() == "REPLACE"
        def implicit = node.at("/extensions/3DTILES_implicit_tiling")
        implicit.get("subdivisionScheme").asText() == "QUADTREE"
        implicit.get("availableLevels").asInt() == 7
        implicit.get("subtreeLevels").asInt() == 3
        implicit.get("contentUri").asText() == "http://localhost/3dtiles/{level}_{longitude}_{latitude}.glb"
        implicit.get("subtreeUri").asText() == "http://localhost/3dtiles/{level}_{longitude}_{latitude}.subtree.glb"

        and: "every extension that is required is also declared as used"
        def used = gltf.get("extensionsUsed")*.asText()
        gltf.get("extensionsRequired")*.asText().every { used.contains(it) }
    }

    def "the root tile converts the content from y-up to z-up"() {
        when:
        JsonNode gltf = mapper.readTree(Tiles3dVersion2.deriveTileset(tileset([0.1d, 0.9d, 0.2d, 1.0d, -5d, 150d])))
        def (x, y, z, w) = gltf.at("/nodes/0/rotation")*.asDouble()

        then: "the y-axis is rotated to the z-axis, i.e. the second column of the matrix is 0/0/1"
        Math.abs(2 * (x * y - z * w)) < 1e-12
        Math.abs(1 - 2 * (x * x + z * z)) < 1e-12
        Math.abs(2 * (y * z + x * w) - 1) < 1e-12
    }

    def "only implicit tilesets with a region can be derived"() {
        expect:
        Tiles3dVersion2.canDerive(tileset([0.1d, 0.9d, 0.2d, 1.0d, -5d, 150d]))
        !Tiles3dVersion2.canDerive(tileset([]))
    }

    def "the bitstreams of a subtree are unchanged"() {
        given:
        byte[] bits = [0x07, 0x00, 0x10, 0x03, 0x00, 0x00, 0x01, 0x80, 0, 0, 0, 0, 0, 0] as byte[]
        def json = """{"buffers":[{"byteLength":14}],
            "bufferViews":[{"buffer":0,"byteOffset":0,"byteLength":3},{"buffer":0,"byteOffset":3,"byteLength":3},{"buffer":0,"byteOffset":6,"byteLength":8}],
            "tileAvailability":{"bitstream":0,"availabilityCount":4},
            "contentAvailability":[{"bitstream":1}],
            "childSubtreeAvailability":{"bitstream":2}}"""

        when:
        def glb = parse(Tiles3dVersion2.deriveSubtree(subtree(json, bits)))
        def extension = glb.json.at("/extensions/3DTILES_subtree")

        then:
        glb.json.at("/asset/version").asText() == "2.1"
        glb.json.at("/buffers/0/byteLength").asInt() == 14
        glb.json.get("bufferViews")*.get("byteOffset")*.asInt() == [0, 3, 6]
        Arrays.copyOf(glb.binary as byte[], 14) == bits
        glb.binary.length == 16

        and:
        extension.at("/tileAvailability/bitstream").asInt() == 0
        extension.at("/tileAvailability/availableCount").asInt() == 4
        extension.at("/contentAvailability/bitstream").asInt() == 1
        extension.at("/contentAvailability/availableCount").asInt() == 2
        extension.at("/childSubtreeAvailability/bitstream").asInt() == 2
        extension.at("/childSubtreeAvailability/availableCount").asInt() == 2
        extension.at("/tileAvailability/constant").isMissingNode()
    }

    def "constant availability does not need a binary chunk"() {
        given:
        def json = '{"tileAvailability":{"constant":1},"contentAvailability":[{"constant":1}],"childSubtreeAvailability":{"constant":0}}'

        when:
        def glb = parse(Tiles3dVersion2.deriveSubtree(subtree(json, new byte[0])))

        then:
        glb.binary == null
        !glb.json.has("buffers")
        !glb.json.has("bufferViews")
        glb.json.at("/extensions/3DTILES_subtree/tileAvailability/constant").asInt() == 1
        glb.json.at("/extensions/3DTILES_subtree/contentAvailability/constant").asInt() == 1
        glb.json.at("/extensions/3DTILES_subtree/childSubtreeAvailability/constant").asInt() == 0
    }

    def "a file that is not a subtree is rejected"() {
        when:
        Tiles3dVersion2.deriveSubtree(content)

        then:
        thrown(IOException)

        where:
        content << [new byte[0], new byte[30]]
    }

    def "file names of subtrees"() {
        expect:
        Tiles3dVersion2.isSubtree("3_0_5.subtree.glb")
        !Tiles3dVersion2.isSubtree("3_0_5.subtree")
        !Tiles3dVersion2.isSubtree("3_0_5.glb")
        Tiles3dVersion2.toVersion1Subtree("3_0_5.subtree.glb") == "3_0_5.subtree"
    }

    static tileset(List<Double> region) {
        new ImmutableTileset3d.Builder()
                .asset(new ImmutableAssetMetadata.Builder().version("1.1").generator("test").copyright("someone").build())
                .geometricError(10000f)
                .root(new ImmutableTile3d.Builder()
                        .boundingVolume(new ImmutableBoundingVolume.Builder().region(region).build())
                        .geometricError(384f)
                        .refine("REPLACE")
                        .content(new ImmutableWithUri.Builder().uri("{level}_{x}_{y}.glb").build())
                        .implicitTiling(new ImmutableImplicitTiling.Builder()
                                .availableLevels(7)
                                .subtreeLevels(3)
                                .subtrees(new ImmutableWithUri.Builder().uri("{level}_{x}_{y}.subtree").build())
                                .build())
                        .build())
                .build()
    }

    static byte[] subtree(String json, byte[] binary) {
        byte[] text = json.getBytes("UTF-8")
        int jsonLength = (text.length + 7).intdiv(8) * 8
        int binaryLength = (binary.length + 7).intdiv(8) * 8
        def out = ByteBuffer.allocate(24 + jsonLength + binaryLength).order(ByteOrder.LITTLE_ENDIAN)
        out.put("subt".getBytes("US-ASCII")).putInt(1).putLong(jsonLength).putLong(binaryLength).put(text)
        (text.length..<jsonLength).each { out.put(0x20 as byte) }
        out.put(binary)
        out.array()
    }

    def parse(byte[] glb) {
        def buffer = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN)
        assert buffer.getInt() == 0x46546C67
        assert buffer.getInt() == 2
        assert buffer.getInt() == glb.length
        int jsonLength = buffer.getInt()
        assert jsonLength % 4 == 0
        assert buffer.getInt() == 0x4E4F534A
        def json = mapper.readTree(glb, buffer.position(), jsonLength)
        buffer.position(buffer.position() + jsonLength)
        byte[] binary = null
        if (buffer.hasRemaining()) {
            binary = new byte[buffer.getInt()]
            assert buffer.getInt() == 0x004E4942
            buffer.get(binary)
        }
        [json: json, binary: binary]
    }
}
