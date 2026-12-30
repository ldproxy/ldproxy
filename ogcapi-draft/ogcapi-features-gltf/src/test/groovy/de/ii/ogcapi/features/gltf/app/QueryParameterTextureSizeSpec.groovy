/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app

import de.ii.ogcapi.features.gltf.domain.ImmutableGltfConfiguration
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.HttpMethods
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.foundation.domain.QueryParameterSet
import de.ii.ogcapi.foundation.domain.SchemaValidator
import spock.lang.Specification

class QueryParameterTextureSizeSpec extends Specification {

    def parameter = new QueryParameterTextureSize(Stub(SchemaValidator))

    def "the parameter is available for requests to #path: #expected"() {
        given:
        def collection = new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                .id("building")
                .label("Building")
                .addExtensions(new ImmutableGltfConfiguration.Builder().enabled(true).build())
                .build()
        def apiData = new ImmutableOgcApiDataV2.Builder()
                .id("test")
                .collections(["building": collection as FeatureTypeConfigurationOgcApi])
                .build()

        expect:
        parameter.isApplicable(apiData, path, "building", HttpMethods.GET) == expected

        where:
        path                                            || expected
        "/collections/{collectionId}/items"             || true
        "/collections/{collectionId}/items/{featureId}" || false
    }

    def "the parameter cannot be set by clients"() {
        expect:
        parameter.isInternal()
    }

    def "the size is #expected, if the value is #value"() {
        given:
        def values = value == null ? [:] : [textureSize: value]

        when:
        def parameters = QueryParameterSet.of([parameter], values).evaluate(Stub(OgcApi), Optional.empty())

        then:
        parameters.getValue(parameter) == Optional.ofNullable(expected)

        where:
        value  || expected
        "1024" || 1024
        "0"    || 0
        null   || null
    }
}
