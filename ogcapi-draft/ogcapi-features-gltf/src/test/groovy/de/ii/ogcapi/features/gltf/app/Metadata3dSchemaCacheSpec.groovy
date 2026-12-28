/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app

import de.ii.ogcapi.features.gltf.domain.ImmutableGltfConfiguration
import de.ii.ogcapi.features.gltf.domain.SchemaProperty.Type
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.xtraplatform.features.domain.ImmutableFeatureSchema
import de.ii.xtraplatform.features.domain.SchemaBase
import spock.lang.Specification

class Metadata3dSchemaCacheSpec extends Specification {

    static final def FEATURE_SCHEMA = new ImmutableFeatureSchema.Builder()
            .name("building")
            .type(SchemaBase.Type.OBJECT)
            .putProperties2("surfaces", new ImmutableFeatureSchema.Builder()
                    .type(SchemaBase.Type.OBJECT_ARRAY)
                    .putProperties2("surfaceType", new ImmutableFeatureSchema.Builder()
                            .type(SchemaBase.Type.STRING)))
            .build()

    def "surfaces have the properties #expected (surface type: #withSurfaceType, textures: #withTextures)"() {
        given:
        def configuration = new ImmutableGltfConfiguration.Builder()
                .enabled(true)
                .withSurfaceType(withSurfaceType)
                .withTextures(withTextures)
                .build()
        def collection = new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                .id("building")
                .label("Building")
                .addExtensions(configuration)
                .build()
        def apiData = new ImmutableOgcApiDataV2.Builder()
                .id("test")
                .collections(["building": collection as FeatureTypeConfigurationOgcApi])
                .build()

        when:
        def schema = new Metadata3dSchemaCacheImpl().getSchema(FEATURE_SCHEMA, apiData, "building", [:])
        def properties = schema?.getClasses()?.get("building")?.getProperties() ?: [:]

        then:
        properties.collectEntries { name, property -> [name, property.getType()] } == expected

        where:
        withSurfaceType | withTextures || expected
        false           | false        || [:]
        false           | true         || [:]
        true            | false        || [surfaceType: Type.ENUM]
        true            | true         || [surfaceType: Type.ENUM, hasTexture: Type.BOOLEAN]
    }
}
