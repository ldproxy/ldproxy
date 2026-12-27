/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.collections.queryables.app

import de.ii.ogcapi.collections.queryables.domain.ImmutableQueryablesConfiguration
import de.ii.ogcapi.collections.queryables.domain.QueryablesConfiguration
import de.ii.ogcapi.collections.queryables.domain.QueryablesConfiguration.PathSeparator
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders
import de.ii.ogcapi.features.core.domain.SchemaGeneratorOpenApi
import de.ii.ogcapi.foundation.domain.HttpMethods
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.ogcapi.foundation.domain.SchemaValidator
import de.ii.xtraplatform.features.domain.FeatureQueries
import de.ii.xtraplatform.features.domain.FeatureSchema
import de.ii.xtraplatform.features.domain.ImmutableFeatureSchema
import de.ii.xtraplatform.features.domain.SchemaBase
import de.ii.xtraplatform.features.domain.transform.OnlyQueryables
import io.swagger.v3.oas.models.media.StringSchema
import spock.lang.Specification

import java.util.function.Predicate

class QueryParametersQueryablesSpec extends Specification {

    static final String COLLECTION_ID = 'test'
    static final String ITEMS_PATH = '/collections/{collectionId}/items'

    def 'query parameters are only provided if QUERYABLES and asQueryParameters are enabled'() {
        given: 'a collection with a queryable'
        def apiData = createApiData(queryablesConfiguration(enabled, asQueryParameters))

        when: 'the query parameters of the features resource are determined'
        def parameters = createExtension()
                .getRuntimeParameters(apiData, Optional.of(COLLECTION_ID), ITEMS_PATH, HttpMethods.GET)

        then: 'the queryable is only a parameter if both options are enabled'
        parameters*.getName() == expected

        where:
        enabled | asQueryParameters || expected
        true    | true              || ['name']
        true    | false             || []
        false   | true              || []
        false   | false             || []
    }

    QueryParametersQueryables createExtension() {
        FeatureQueries featureQueries = Stub()
        featureQueries.getQueryablesSchema(_, _, _, _, _) >> {
            FeatureSchema schema, List<String> included, List<String> excluded, String pathSeparator, boolean cleanupKeys ->
                schema.accept(new OnlyQueryables(included, excluded, pathSeparator, { path -> false } as Predicate, cleanupKeys))
        }
        FeaturesCoreProviders providers = Stub()
        providers.getFeatureSchema(_, _) >> Optional.of(featureSchema())
        providers.getFeatureProviderOrThrow(_, _, _) >> featureQueries
        SchemaGeneratorOpenApi schemaGenerator = Stub()
        schemaGenerator.getProperty(_, _, _) >> Optional.of(new StringSchema())
        return new QueryParametersQueryables(schemaGenerator, providers, Stub(SchemaValidator))
    }

    static FeatureSchema featureSchema() {
        return new ImmutableFeatureSchema.Builder()
                .name(COLLECTION_ID)
                .type(SchemaBase.Type.OBJECT)
                .sourcePath('/test')
                .putProperties2('name', new ImmutableFeatureSchema.Builder()
                        .type(SchemaBase.Type.STRING)
                        .sourcePath('name'))
                .build()
    }

    static QueryablesConfiguration queryablesConfiguration(boolean enabled, boolean asQueryParameters) {
        return new ImmutableQueryablesConfiguration.Builder()
                .enabled(enabled)
                .asQueryParameters(asQueryParameters)
                .pathSeparator(PathSeparator.DOT)
                .addIncluded('*')
                .build()
    }

    static OgcApiDataV2 createApiData(QueryablesConfiguration configuration) {
        return new ImmutableOgcApiDataV2.Builder()
                .id('api')
                .serviceType('OGC_API')
                .putCollections(COLLECTION_ID, new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                        .id(COLLECTION_ID)
                        .label(COLLECTION_ID)
                        .enabled(true)
                        .addExtensions(configuration)
                        .build())
                .build()
    }
}
