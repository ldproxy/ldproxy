/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app

import com.fasterxml.jackson.databind.ObjectMapper
import de.ii.ogcapi.features.core.domain.FeaturesCoreConfiguration
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders
import de.ii.ogcapi.features.search.domain.ImmutableStoredQueryExpression
import de.ii.ogcapi.features.search.domain.ImmutableStringOrParameter
import de.ii.ogcapi.features.search.domain.SearchConfiguration
import de.ii.ogcapi.features.search.domain.StoredQueryRepository
import de.ii.ogcapi.foundation.domain.ApiEndpointDefinition
import de.ii.ogcapi.foundation.domain.ApiExtensionHealth
import de.ii.ogcapi.foundation.domain.ApiOperation
import de.ii.ogcapi.foundation.domain.Endpoint
import de.ii.ogcapi.foundation.domain.EndpointExtension
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration
import de.ii.ogcapi.foundation.domain.ExtensionRegistry
import de.ii.ogcapi.foundation.domain.FormatExtension
import de.ii.ogcapi.foundation.domain.ImmutableApiEndpointDefinition
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiResourceAuxiliary
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApiPathParameter
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter
import de.ii.ogcapi.mcp.domain.ImmutableMcpConfiguration
import de.ii.ogcapi.mcp.domain.ImmutableMcpIncludeExclude
import de.ii.ogcapi.mcp.domain.McpConfiguration
import de.ii.xtraplatform.base.domain.AppContext
import de.ii.xtraplatform.base.domain.Jackson
import de.ii.xtraplatform.base.domain.resiliency.Volatile2
import de.ii.xtraplatform.blobs.domain.ResourceStore
import io.swagger.v3.oas.models.media.IntegerSchema
import spock.lang.Specification

/**
 * The definition of an endpoint is empty while the endpoint is not available, for example while the
 * feature provider is starting.
 */
class McpToolsAvailabilitySpec extends Specification {

    boolean available = false
    McpConfiguration configuration = new ImmutableMcpConfiguration.Builder().enabled(true).build()
    OgcApi api = Stub()
    McpServerImpl server

    def setup() {
        OgcApiDataV2 apiData = Stub()
        apiData.getId() >> 'demo'
        apiData.getStableHash() >> 'hash'
        apiData.getDescription() >> Optional.empty()
        apiData.getExtension(McpConfiguration) >> { Optional.of(configuration) }
        apiData.getCollections() >> new ImmutableOgcApiDataV2.Builder()
                .id('demo')
                .serviceType('OGC_API')
                .putCollections('building', new ImmutableFeatureTypeConfigurationOgcApi.Builder().id('building').label('Buildings').build())
                .build()
                .getCollections()
        api.getId() >> 'demo'
        api.getData() >> apiData
        api.getUri() >> URI.create('http://localhost:7080/demo')

        StoredQueryRepository repository = Stub()
        repository.getAll(_) >> [new ImmutableStoredQueryExpression.Builder()
                                          .id('changes')
                                          .addCollections(new ImmutableStringOrParameter.Builder().value('building').build())
                                          .supportPaging(false)
                                          .build()]

        ExtensionRegistry registry = Stub()
        Volatile2 health = Stub()
        health.isAvailable() >> { available }
        registry.getExtensionsForType(EndpointExtension) >> [
                new TestEndpoint(registry, SearchConfiguration, storedQueryDefinition(), health),
                new TestEndpoint(registry, FeaturesCoreConfiguration, featuresDefinition(), health)]

        AppContext appContext = Stub()
        appContext.getName() >> 'ldproxy'
        appContext.getVersion() >> '1.0.0'
        Jackson jackson = Stub()
        jackson.getDefaultObjectMapper() >> new ObjectMapper()

        server = new McpServerImpl(appContext, jackson, registry, repository, Stub(FeaturesCoreProviders), null, null, null, null, null, null, null, Stub(ResourceStore))
    }

    def 'tools that are missing while the API is starting are added once it is available'() {
        when: 'the first request is received during the start'
        def starting = server.getServlet(api)

        then:
        toolIds() == []

        when:
        available = true
        def started = server.getServlet(api)

        then:
        toolIds() == ['query_changes']
        !started.is(starting)
    }

    def 'collection tools that are missing while the API is starting are added once it is available: #collectionTools'() {
        given:
        configuration = new ImmutableMcpConfiguration.Builder()
                .enabled(true)
                .collectionTools(collectionTools)
                .included(new ImmutableMcpIncludeExclude.Builder().addCollections('*').build())
                .build()

        when: 'the first request is received during the start'
        server.getServlet(api)

        then:
        toolIds() == []

        when:
        available = true

        then:
        toolIds() == expected

        when:
        available = false

        then:
        toolIds() == expected

        where:
        collectionTools                                 || expected
        McpConfiguration.CollectionTools.PER_COLLECTION || ['collection_building']
        McpConfiguration.CollectionTools.GENERIC        || ['collection_query', 'collection_describe']
    }

    def 'the server is reused while the availability does not change'() {
        expect:
        server.getServlet(api).is(server.getServlet(api))

        when:
        available = true

        then:
        server.getServlet(api).is(server.getServlet(api))
    }

    def 'the tools are kept when the API becomes unavailable later'() {
        given:
        available = true
        def started = server.getServlet(api)

        when:
        available = false

        then:
        toolIds() == ['query_changes']
        server.getServlet(api).is(started)
    }

    private List<String> toolIds() {
        return server.getSchema(api).getTools().collect { it.getId() }
    }

    private ApiEndpointDefinition storedQueryDefinition() {
        return definition('/search/changes', 'changes.executeStoredQuery', 'offset', [])
    }

    private ApiEndpointDefinition featuresDefinition() {
        OgcApiPathParameter collectionId = Stub()
        collectionId.getName() >> 'collectionId'
        collectionId.isExplodeInOpenApi(_) >> true

        return definition('/collections/building/items', 'building.getItems', 'limit', [collectionId])
    }

    private ApiEndpointDefinition definition(String path, String operationId, String parameterName, List<OgcApiPathParameter> pathParameters) {
        OgcApiQueryParameter parameter = Stub()
        parameter.getName() >> parameterName
        parameter.getSchema(_, _) >> new IntegerSchema()
        ApiOperation operation = Stub()
        operation.getOperationId() >> operationId
        operation.getQueryParameters() >> [parameter]

        return new ImmutableApiEndpointDefinition.Builder()
                .apiEntrypoint(path.split('/')[1])
                .sortPriority(1)
                .putResources(path, new ImmutableOgcApiResourceAuxiliary.Builder()
                        .path(path)
                        .pathParameters(pathParameters)
                        .putOperations('GET', operation)
                        .build())
                .build()
    }

    static class TestEndpoint extends Endpoint implements ApiExtensionHealth {

        private final Class<? extends ExtensionConfiguration> buildingBlock
        private final ApiEndpointDefinition definition
        private final Volatile2 health

        TestEndpoint(ExtensionRegistry registry, Class<? extends ExtensionConfiguration> buildingBlock, ApiEndpointDefinition definition, Volatile2 health) {
            super(registry)
            this.buildingBlock = buildingBlock
            this.definition = definition
            this.health = health
        }

        @Override
        boolean isEnabledForApi(OgcApiDataV2 apiData) {
            return true
        }

        @Override
        Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
            return buildingBlock
        }

        @Override
        protected ApiEndpointDefinition computeDefinition(OgcApiDataV2 apiData) {
            return definition
        }

        @Override
        List<? extends FormatExtension> getResourceFormats() {
            return []
        }

        @Override
        Volatile2 getComposedVolatile(OgcApiDataV2 apiData) {
            return health
        }

        @Override
        Set<Volatile2> getVolatiles(OgcApiDataV2 apiData) {
            return Set.of(health)
        }
    }
}
