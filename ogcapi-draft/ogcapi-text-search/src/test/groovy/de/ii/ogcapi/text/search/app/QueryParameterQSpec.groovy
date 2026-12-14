/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.text.search.app

import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.ogcapi.foundation.infra.json.SchemaValidatorImpl
import de.ii.ogcapi.text.search.domain.ImmutableTextSearchConfiguration
import de.ii.ogcapi.text.search.domain.TextSearchConfiguration
import de.ii.xtraplatform.cql.domain.Like
import de.ii.xtraplatform.cql.domain.ScalarLiteral
import spock.lang.Specification

class QueryParameterQSpec extends Specification {

    static final String COLLECTION_ID = 'test'

    def 'a search term is matched literally'() {
        given: 'text search in a single property'
        def parameter = createParameter()
        def apiData = createApiData(textSearchConfiguration(['name']))

        when: 'the search term contains characters that are special in a LIKE pattern'
        def expression = parse(parameter, apiData, term)

        then: 'they are escaped, only the enclosing wildcards remain pattern characters'
        pattern(expression) == expected

        where:
        term       || expected
        'kupp'     || '%kupp%'
        'k_pp'     || '%k\\_pp%'
        '50%'      || '%50\\%%'
        'a\\b'     || '%a\\\\b%'
        'Kupp'     || '%kupp%'
    }

    def 'white space in a search term is collapsed'() {
        given: 'text search in a single property'
        def parameter = createParameter()
        def apiData = createApiData(textSearchConfiguration(['name']))

        when: 'the words of a search term are separated by several white space characters'
        def expression = parse(parameter, apiData, ' Abtei  \t Rupertsberg ')

        then: 'they are separated by a single space'
        pattern(expression) == '%abtei rupertsberg%'
    }

    def 'an empty search is rejected'() {
        given: 'text search in a single property'
        def parameter = createParameter()
        def apiData = createApiData(textSearchConfiguration(['name']))

        expect: 'a search term is valid'
        parameter.validate(apiData, Optional.of(COLLECTION_ID), ['kupp']).isEmpty()

        and: 'an empty value or a value with white space only is invalid'
        parameter.validate(apiData, Optional.of(COLLECTION_ID), ['']).isPresent()
        parameter.validate(apiData, Optional.of(COLLECTION_ID), ['  ']).isPresent()
    }

    def 'the conformance classes are declared only if a collection supports text search'() {
        given: 'the parameter'
        def parameter = createParameter()

        expect: 'text search is not supported without text search properties'
        !parameter.isEnabledForApi(createApiData(textSearchConfiguration([])))

        and: 'text search is supported with text search properties'
        parameter.isEnabledForApi(createApiData(textSearchConfiguration(['name'])))
    }

    static QueryParameterQ createParameter() {
        return new QueryParameterQ(new SchemaValidatorImpl(), null)
    }

    Object parse(QueryParameterQ parameter, OgcApiDataV2 apiData, String value) {
        OgcApi api = Stub(OgcApi)
        api.getData() >> apiData
        return parameter.parse(value, [:], api, Optional.of(apiData.getCollections().get(COLLECTION_ID)))
    }

    static String pattern(Object expression) {
        assert expression instanceof Like
        return ((ScalarLiteral) ((Like) expression).getArgs().get(1)).getValue()
    }

    static OgcApiDataV2 createApiData(TextSearchConfiguration textSearchConfiguration) {
        return new ImmutableOgcApiDataV2.Builder()
                .id('api')
                .serviceType('OGC_API')
                .addExtensions(textSearchConfiguration)
                .putCollections(COLLECTION_ID, new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                        .id(COLLECTION_ID)
                        .label(COLLECTION_ID)
                        .enabled(true)
                        .addExtensions(textSearchConfiguration)
                        .build())
                .build()
    }

    static TextSearchConfiguration textSearchConfiguration(List<String> properties) {
        return new ImmutableTextSearchConfiguration.Builder()
                .enabled(true)
                .properties(properties)
                .build()
    }
}
