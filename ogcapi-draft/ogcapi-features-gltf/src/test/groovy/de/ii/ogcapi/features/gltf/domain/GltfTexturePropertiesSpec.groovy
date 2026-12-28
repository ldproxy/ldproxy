/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.domain

import de.ii.xtraplatform.features.domain.FeatureSchema
import de.ii.xtraplatform.features.domain.ImmutableFeatureSchema
import de.ii.xtraplatform.features.domain.SchemaBase.Type
import spock.lang.Specification

class GltfTexturePropertiesSpec extends Specification {

    def "the properties for the textures are not selected"() {
        expect:
        GltfTextureProperties.getOtherProperties(building(true)) as Set == ["name", "surfaces.surfaceType", "surfaces.lod3MultiSurface"] as Set
        GltfTextureProperties.validate(building(true)).isEmpty()
    }

    def "all properties are selected, if there are no properties for textures"() {
        expect:
        GltfTextureProperties.getOtherProperties(building(false)).isEmpty()
        GltfTextureProperties.validate(building(false)).isPresent()
    }

    static FeatureSchema building(boolean withTextures) {
        def surfaces = [value("surfaceType", Type.STRING), value("lod3MultiSurface", Type.GEOMETRY)]
        def properties = [value("name", Type.STRING)]
        if (withTextures) {
            surfaces += [value("textureId", Type.STRING), value("lod3TextureCoordinates", Type.GEOMETRY)]
            properties << object("textures", Type.OBJECT_ARRAY, [value("id", Type.STRING), value("image", Type.STRING)])
        }
        properties << object("surfaces", Type.OBJECT_ARRAY, surfaces)
        object("building", Type.OBJECT, properties).build()
    }

    static ImmutableFeatureSchema.Builder value(String name, Type type) {
        new ImmutableFeatureSchema.Builder().name(name).type(type).sourcePath(name)
    }

    static ImmutableFeatureSchema.Builder object(String name, Type type, List<ImmutableFeatureSchema.Builder> properties) {
        def builder = new ImmutableFeatureSchema.Builder().name(name).type(type).sourcePath("[id=id]" + name)
        if (type == Type.OBJECT) {
            builder.sourcePath("/" + name)
        }
        properties.each { builder.putProperties2(it.build().getName(), it) }
        builder
    }
}
