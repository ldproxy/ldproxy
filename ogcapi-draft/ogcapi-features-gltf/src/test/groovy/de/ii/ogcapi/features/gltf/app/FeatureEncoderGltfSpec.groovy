/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import de.ii.ogcapi.features.gltf.domain.FeatureTransformationContextGltf
import de.ii.ogcapi.features.gltf.domain.GltfConfiguration.MeshCompression
import de.ii.ogcapi.features.gltf.domain.ImmutableGltfConfiguration
import de.ii.ogcapi.features.gltf.domain.ImmutableGltfSchema
import de.ii.ogcapi.features.gltf.domain.ImmutableSchemaClass
import de.ii.ogcapi.features.gltf.domain.ImmutableSchemaProperty
import de.ii.ogcapi.features.gltf.domain.SchemaProperty.ComponentType
import de.ii.ogcapi.features.gltf.domain.SchemaProperty.Type
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.xtraplatform.crs.domain.CrsTransformer
import de.ii.xtraplatform.features.domain.PropertyBase
import de.ii.xtraplatform.geometries.domain.Axes
import de.ii.xtraplatform.geometries.domain.Polygon
import de.ii.xtraplatform.geometries.domain.PolyhedralSurface
import de.ii.xtraplatform.geometries.domain.PositionList
import spock.lang.Shared
import spock.lang.Specification

import java.nio.ByteBuffer
import java.nio.ByteOrder

class FeatureEncoderGltfSpec extends Specification {

    @Shared
    ObjectMapper mapper = new ObjectMapper()

    def "identical vertices of a surface are written only once"() {
        when:
        def gltf = encode([:], origin)

        then: "two adjacent coplanar squares have six different points"
        accessor(gltf.json, "POSITION").get("count").asInt() == 6
        gltf.json.at("/accessors/0/count").asInt() == 12
        gltf.json.at("/accessors/0/max/0").asInt() == 5

        and: "the origin is the center of the model"
        def matrix = gltf.json.at("/nodes/0/matrix")
        closeTo(matrix.get(12).asDouble(), origin[0] + 10d)
        closeTo(matrix.get(13).asDouble(), origin[1] + 5d)
        closeTo(matrix.get(14).asDouble(), origin[2])

        where:
        origin << [[4000000d, 500000d, 4900000d], [-4000000d, -500000d, -4900000d]]
    }

    def "the mesh is not compressed by default"() {
        when:
        def gltf = encode([:], [0d, 0d, 0d])

        then:
        gltf.json.get("buffers").size() == 1
        gltf.json.get("buffers").get(0).get("byteLength").asInt() == gltf.bin.length
        gltf.json.findValue("EXT_meshopt_compression") == null
        gltf.json.get("bufferViews").every { it.get("byteOffset").asInt() % 8 == 0 }
    }

    def "the mesh is compressed with meshopt"() {
        when:
        def gltf = encode([meshCompression: MeshCompression.MESHOPT, meshQuantization: quantization], [0d, 0d, 0d])
        def buffers = gltf.json.get("buffers")
        def views = gltf.json.get("bufferViews").collect()
        def compressed = views.findAll { it.has("extensions") }
        def extensions = compressed.collect { it.at("/extensions/EXT_meshopt_compression") }

        then: "the extension is required, because there is no uncompressed data"
        gltf.json.get("extensionsRequired")*.asText().contains("EXT_meshopt_compression")
        gltf.json.get("extensionsUsed")*.asText().contains("EXT_meshopt_compression")
        buffers.size() == 2
        buffers.get(0).get("byteLength").asInt() == gltf.bin.length
        buffers.get(1).at("/extensions/EXT_meshopt_compression/fallback").asBoolean()

        and: "indices, positions, normals, feature ids and outline are compressed, properties are not"
        views.size() == 6
        extensions*.get("mode")*.asText() == ["TRIANGLES", "ATTRIBUTES", "ATTRIBUTES", "ATTRIBUTES", "INDICES"]
        extensions*.get("byteStride")*.asInt() == strides
        compressed*.get("buffer")*.asInt().unique() == [1]
        extensions*.get("buffer")*.asInt().unique() == [0]
        views[5].get("buffer").asInt() == 0

        and: "the uncompressed layout is consistent"
        compressed.every { it.get("byteLength").asInt() == it.at("/extensions/EXT_meshopt_compression/count").asInt() * it.at("/extensions/EXT_meshopt_compression/byteStride").asInt() }
        compressed.every { it.get("byteOffset").asInt() + it.get("byteLength").asInt() <= buffers.get(1).get("byteLength").asInt() }

        and: "the data starts with the header of the respective encoding"
        extensions.collect { gltf.bin[it.get("byteOffset").asInt()] & 0xff } == [0xe1, 0xa0, 0xa0, 0xa0, 0xd1]

        where:
        quantization || strides
        true         || [2, 8, 4, 4, 2]
        false        || [2, 12, 12, 4, 2]
    }

    def "large meshes use indices with 4 bytes"() {
        when:
        def gltf = encode([meshCompression: compression], [0d, 0d, 0d], 17000)

        then:
        accessor(gltf.json, "POSITION").get("count").asInt() == 68000
        gltf.json.at("/accessors/0/componentType").asInt() == 5125
        gltf.json.at("/accessors/0/count").asInt() == 102000
        gltf.json.at("/bufferViews/0/byteLength").asInt() == 408000
        gltf.json.at("/bufferViews/0/extensions/EXT_meshopt_compression/byteStride").asInt() == stride

        where:
        compression             || stride
        MeshCompression.NONE    || 0
        MeshCompression.MESHOPT || 4
    }

    def "a model without features has no buffers"() {
        when:
        def gltf = encode([meshCompression: compression], [0d, 0d, 0d], 0)

        then: "empty buffer views would be invalid"
        !gltf.json.has("bufferViews")
        !gltf.json.has("buffers")
        !gltf.json.has("meshes")
        gltf.json.findValue("EXT_meshopt_compression") == null
        gltf.bin.length == 0

        where:
        compression << [MeshCompression.NONE, MeshCompression.MESHOPT]
    }

    static JsonNode accessor(JsonNode json, String attribute) {
        json.get("accessors").get(json.at("/meshes/0/primitives/0/attributes/" + attribute).asInt())
    }

    static boolean closeTo(double actual, double expected) {
        Math.abs(actual - expected) < 0.001d
    }

    Map<String, Object> encode(Map<String, Object> options, List<Double> origin, Integer features = null) {
        def configuration = new ImmutableGltfConfiguration.Builder()
                .enabled(true)
                .meshQuantization(options.getOrDefault("meshQuantization", true) as Boolean)
                .meshCompression(options.getOrDefault("meshCompression", MeshCompression.NONE) as MeshCompression)
                .withNormals(true)
                .withOutline(true)
                .build()
        def schema = ImmutableGltfSchema.builder()
                .id("schema")
                .putClasses("building", ImmutableSchemaClass.builder()
                        .putProperties("height", ImmutableSchemaProperty.builder()
                                .type(Type.SCALAR)
                                .componentType(ComponentType.FLOAT32)
                                .build())
                        .build())
                .build()
        CrsTransformer transformer = Stub() {
            transform(*_) >> { double[] coordinates, int count, int dimension -> coordinates }
        }
        FeatureTransformationContextGltf context = Stub() {
            getGltfConfiguration() >> configuration
            getGltfSchema() >> schema
            getProperties() >> schema.getClasses().get("building").getProperties()
            getEnums() >> [:]
            getStringOffsetTypes() >> [:]
            getSchemaUri() >> Optional.empty()
            getClampToEllipsoid() >> false
            getCollectionId() >> "building"
            isFeatureCollection() >> false
            getCrsTransformerCrs84hToEcef() >> transformer
            getApiData() >> new ImmutableOgcApiDataV2.Builder().id("test").build()
        }
        def out = new ByteArrayOutputStream()
        def encoder = new FeatureEncoderGltf(context)
        encoder.init({ bytes -> out.writeBytes(bytes) })

        encoder.onStart(null)
        if (features == null) {
            encoder.onFeature(building([square(origin, 0d), square(origin, 10d)]))
        } else {
            features.times { encoder.onFeature(building([square(origin, 20d * it)])) }
        }
        encoder.onEnd(null)

        def glb = ByteBuffer.wrap(out.toByteArray()).order(ByteOrder.LITTLE_ENDIAN)
        def jsonLength = glb.getInt(12)
        def bin = Arrays.copyOfRange(glb.array(), 28 + jsonLength, glb.array().length)
        assert glb.getInt(8) == glb.array().length
        assert glb.getInt(20 + jsonLength) == bin.length
        [json: mapper.readTree(glb.array(), 20, jsonLength), bin: bin]
    }

    static FeatureGltf building(List<Polygon> polygons) {
        def solid = ModifiablePropertyGltf.create()
                .type(PropertyBase.Type.VALUE)
                .propertyPath(["lod1Solid"])
                .geometry(PolyhedralSurface.of(polygons))
        def feature = ModifiableFeatureGltf.create()
        feature.addProperties(solid)
        feature
    }

    /** a square in a horizontal plane */
    static Polygon square(List<Double> origin, double dx) {
        def coordinates = [[0d, 0d], [10d, 0d], [10d, 10d], [0d, 10d], [0d, 0d]].collectMany { x, y ->
            [origin[0] + dx + x, origin[1] + y, origin[2]]
        }
        Polygon.of([PositionList.of(Axes.XYZ, coordinates as double[])])
    }
}
