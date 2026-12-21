/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app

import com.fasterxml.jackson.databind.ObjectMapper
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders
import de.ii.ogcapi.features.core.domain.FeaturesCoreQueriesHandler
import de.ii.ogcapi.features.core.domain.FeaturesQuery
import de.ii.ogcapi.features.core.domain.ImmutableFeaturesCoreConfiguration
import de.ii.ogcapi.features.search.domain.SearchQueriesHandler
import de.ii.ogcapi.features.search.domain.StoredQueryRepository
import de.ii.ogcapi.foundation.domain.ApiRequestAuthorizer
import de.ii.ogcapi.foundation.domain.ExtensionRegistry
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter
import de.ii.ogcapi.mcp.domain.ImmutableMcpConfiguration
import de.ii.ogcapi.mcp.domain.ImmutableMcpTool
import de.ii.ogcapi.mcp.domain.McpConfiguration.CollectionTools
import de.ii.ogcapi.mcp.domain.McpTool
import de.ii.xtraplatform.base.domain.AppContext
import de.ii.xtraplatform.cql.domain.Cql
import io.swagger.v3.oas.models.media.IntegerSchema
import io.swagger.v3.oas.models.media.ObjectSchema
import io.swagger.v3.oas.models.media.Schema
import spock.lang.Specification

/** The link to all objects in one document uses a limit that the HTTP API accepts. */
class McpMaximumLimitSpec extends Specification {

    def collections = new McpToolsCollections(Stub(AppContext), Stub(ExtensionRegistry), Stub(FeaturesCoreProviders),
            Stub(FeaturesQuery), Stub(FeaturesCoreQueriesHandler), Stub(ApiRequestAuthorizer), new ObjectMapper())
    def storedQueries = new McpToolsStoredQueries(Stub(AppContext), Stub(ExtensionRegistry), Stub(StoredQueryRepository),
            Stub(FeaturesCoreProviders), Stub(SearchQueriesHandler), Stub(Cql), Stub(ApiRequestAuthorizer), new ObjectMapper())

    OgcApi api(CollectionTools collectionTools) {
        def collection = { String id, Integer maximum ->
            new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                    .id(id)
                    .label(id)
                    .addExtensions(new ImmutableFeaturesCoreConfiguration.Builder().enabled(true).maximumPageSize(maximum).build())
                    .build()
        }
        def data = new ImmutableOgcApiDataV2.Builder()
                .id('buildings')
                .serviceType('OGC_API')
                .label('Buildings')
                .addExtensions(
                        new ImmutableMcpConfiguration.Builder().enabled(true).collectionTools(collectionTools).build(),
                        new ImmutableFeaturesCoreConfiguration.Builder().enabled(true).maximumPageSize(10000).build())
                .putCollections('building', collection('building', 10000))
                .putCollections('parcel', collection('parcel', 500))
                .build()
        def api = Stub(OgcApi)
        api.getData() >> data
        return api
    }

    McpTool tool(String id, List<OgcApiQueryParameter> parameters = []) {
        new ImmutableMcpTool.Builder()
                .id(id)
                .name(id)
                .description(id)
                .inputSchema(new ObjectSchema())
                .outputSchema(new ObjectSchema())
                .queryParameters(parameters)
                .build()
    }

    OgcApiQueryParameter parameter(String name, Schema<?> schema) {
        def parameter = Stub(OgcApiQueryParameter)
        parameter.getName() >> name
        parameter.getSchema(_, _ as Optional) >> schema
        return parameter
    }

    def 'the limit of a collection is the maximum page size of the collection'() {
        expect:
        collections.getMaximumLimit(api(collectionTools), tool(id), arguments) == Optional.of(maximum)

        where:
        collectionTools                | id                    | arguments                || maximum
        CollectionTools.PER_COLLECTION | 'collection_building' | [:]                      || 10000
        CollectionTools.PER_COLLECTION | 'collection_parcel'   | [:]                      || 500
        CollectionTools.GENERIC        | 'collection_query'    | [collection: 'building'] || 10000
        CollectionTools.GENERIC        | 'collection_query'    | [collection: 'parcel']   || 500
    }

    def 'a stored query without the parameter limit has no limit'() {
        expect:
        storedQueries.getMaximumLimit(api(CollectionTools.PER_COLLECTION),
                tool('query_all', [parameter('offset', new IntegerSchema())]), [:]) == Optional.empty()
    }

    def 'the limit of a stored query is the maximum of its parameter limit, if it has one'() {
        expect:
        storedQueries.getMaximumLimit(api(CollectionTools.PER_COLLECTION),
                tool('query_all', [parameter('limit', schema)]), [:]) == Optional.of(maximum)

        where:
        schema                                             || maximum
        new IntegerSchema().maximum(BigDecimal.valueOf(5000)) || 5000
        new IntegerSchema()                                || 10000
    }
}
