/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.projections.app

import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders
import de.ii.ogcapi.features.core.domain.SchemaInfo
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.ogcapi.foundation.domain.QueryParameterSet
import de.ii.ogcapi.foundation.domain.SchemaValidator
import de.ii.xtraplatform.features.domain.FeatureSchema
import de.ii.xtraplatform.features.domain.ImmutableFeatureQuery
import de.ii.xtraplatform.features.domain.ImmutableFeatureSchema
import de.ii.xtraplatform.features.domain.SchemaBase
import jakarta.ws.rs.core.MultivaluedHashMap
import spock.lang.Specification

/**
 * OGC API Features Part 6: an object name selects or excludes the whole object, a path only that
 * member; an empty value of "properties" selects no property.
 */
class SelectablePropertiesSpec extends Specification {

    static final String COLLECTION_ID = 'test'
    static final List<String> NAMES_WITH_OBJECTS = ['id', 'name', 'names', 'names.en', 'names.de', 'sources', 'sources.name', 'sources.year']
    static final List<String> LEAF_NAMES = ['id', 'name', 'names.en', 'names.de', 'sources.name', 'sources.year']

    SchemaInfo schemaInfo = Stub(SchemaInfo) {
        getPropertyNames(_ as OgcApiDataV2, COLLECTION_ID, true, false, true) >> NAMES_WITH_OBJECTS
        getPropertyNames(_ as OgcApiDataV2, COLLECTION_ID, true, false) >> LEAF_NAMES
    }

    FeaturesCoreProviders providers = Stub(FeaturesCoreProviders) {
        getFeatureSchema(_ as OgcApiDataV2, _ as FeatureTypeConfigurationOgcApi) >> Optional.of(featureSchema())
    }

    OgcApiDataV2 apiData = new ImmutableOgcApiDataV2.Builder()
            .id('api')
            .serviceType('OGC_API')
            .putCollections(COLLECTION_ID, new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                    .id(COLLECTION_ID)
                    .label(COLLECTION_ID)
                    .enabled(true)
                    .build())
            .build()

    static FeatureSchema featureSchema() {
        return new ImmutableFeatureSchema.Builder()
                .name(COLLECTION_ID)
                .type(SchemaBase.Type.OBJECT)
                .sourcePath('/test')
                .putProperties2('id', new ImmutableFeatureSchema.Builder()
                        .type(SchemaBase.Type.STRING)
                        .role(SchemaBase.Role.ID))
                .putProperties2('name', new ImmutableFeatureSchema.Builder()
                        .type(SchemaBase.Type.STRING))
                .build()
    }

    def 'object names, paths and the feature id are values of both parameters'() {
        expect:
        new QueryParameterProperties(schemaInfo, Stub(SchemaValidator), providers).getSchema(apiData, COLLECTION_ID).getItems().getEnum() == NAMES_WITH_OBJECTS
        new QueryParameterExcludeProperties(schemaInfo, Stub(SchemaValidator), providers).getSchema(apiData, COLLECTION_ID).getItems().getEnum() == NAMES_WITH_OBJECTS
    }

    def 'an excluded object removes all its members, an excluded path only that member'() {
        expect:
        SelectableProperties.remaining(LEAF_NAMES, excluded) == remaining

        where:
        excluded                  || remaining
        []                        || LEAF_NAMES
        ['names']                 || ['id', 'name', 'sources.name', 'sources.year']
        ['names.en']              || ['id', 'name', 'names.de', 'sources.name', 'sources.year']
        ['name']                  || ['id', 'names.en', 'names.de', 'sources.name', 'sources.year']
        ['name', 'names', 'sources'] || ['id']
    }

    def 'exclude-properties selects the properties that are not excluded'() {
        given:
        def parameter = new QueryParameterExcludeProperties(schemaInfo, Stub(SchemaValidator), providers)
        def query = ImmutableFeatureQuery.builder().type(COLLECTION_ID)

        when:
        parameter.applyTo(query, evaluate(parameter, 'exclude-properties', 'names,sources.year'), apiData, apiData.getCollections().get(COLLECTION_ID))

        then:
        query.build().getFields() == ['id', 'name', 'sources.name']
    }

    def 'excluding all properties selects only the feature id'() {
        given:
        def parameter = new QueryParameterExcludeProperties(schemaInfo, Stub(SchemaValidator), providers)
        def query = ImmutableFeatureQuery.builder().type(COLLECTION_ID)

        when:
        parameter.applyTo(query, evaluate(parameter, 'exclude-properties', 'id,name,names,sources'), apiData, apiData.getCollections().get(COLLECTION_ID))

        then:
        query.build().getFields() == ['id']
    }

    def 'an empty properties selects only the feature id'() {
        given:
        def parameter = new QueryParameterProperties(schemaInfo, Stub(SchemaValidator), providers)
        def query = ImmutableFeatureQuery.builder().type(COLLECTION_ID)

        when:
        parameter.applyTo(query, evaluate(parameter, 'properties', ''), apiData, apiData.getCollections().get(COLLECTION_ID))

        then:
        query.build().getFields() == ['id']
    }

    def 'properties selects the requested properties and objects'() {
        given:
        def parameter = new QueryParameterProperties(schemaInfo, Stub(SchemaValidator), providers)
        def query = ImmutableFeatureQuery.builder().type(COLLECTION_ID)

        when:
        parameter.applyTo(query, evaluate(parameter, 'properties', 'names,sources.name'), apiData, apiData.getCollections().get(COLLECTION_ID))

        then:
        query.build().getFields() == ['names', 'sources.name']
    }

    static QueryParameterSet evaluate(Object parameter, String name, String value) {
        def values = new MultivaluedHashMap<String, String>()
        values.add(name, value)
        return QueryParameterSet.of([parameter], values).evaluate(null, Optional.empty())
    }
}
