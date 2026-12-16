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
import de.ii.ogcapi.foundation.domain.ApiOperation
import de.ii.ogcapi.foundation.domain.ApiRequestAuthorizer
import de.ii.ogcapi.foundation.domain.ApiRequestContext
import de.ii.ogcapi.foundation.domain.ExtensionRegistry
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.mcp.domain.ImmutableMcpConfiguration
import de.ii.ogcapi.mcp.domain.ImmutableMcpTool
import de.ii.ogcapi.mcp.domain.McpTool
import de.ii.ogcapi.processes.domain.ImmutableProcessesCoreConfiguration
import de.ii.ogcapi.processes.domain.ProcessesExecutor
import de.ii.ogcapi.processes.domain.model.ImmutableProcessData
import de.ii.ogcapi.processes.domain.model.ProcessRepository
import de.ii.xtraplatform.base.domain.AppContext
import de.ii.xtraplatform.base.domain.auth.ImmutableUser
import de.ii.xtraplatform.base.domain.auth.User
import de.ii.xtraplatform.cql.domain.Cql
import de.ii.xtraplatform.web.domain.URICustomizer
import io.swagger.v3.oas.models.media.ObjectSchema
import jakarta.ws.rs.NotAuthorizedException
import spock.lang.Specification

/** A tool call that is not authorized ends before data is read. */
class McpToolNotAuthorizedSpec extends Specification {

    User user = new ImmutableUser.Builder().name('alice').build()
    ApiOperation operation = Stub(ApiOperation)
    ApiRequestAuthorizer authorizer = Mock(ApiRequestAuthorizer)
    AppContext appContext = Stub(AppContext) {
        getPathPrefix() >> []
    }
    OgcApi api = Stub(OgcApi) {
        getId() >> 'buildings'
        getUri() >> URI.create('https://example.com/buildings')
        getData() >> new ImmutableOgcApiDataV2.Builder()
                .id('buildings')
                .serviceType('OGC_API')
                .label('Buildings')
                .addExtensions(new ImmutableMcpConfiguration.Builder().enabled(true).build(),
                        new ImmutableProcessesCoreConfiguration.Builder().enabled(true).build())
                .putCollections('building', new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                        .id('building')
                        .label('Building')
                        .addExtensions(new ImmutableFeaturesCoreConfiguration.Builder().enabled(true).build())
                        .build())
                .build()
    }
    ApiRequestContext mcpRequest = Stub(ApiRequestContext) {
        getUser() >> Optional.of(user)
        getBaseUriCustomizer() >> new URICustomizer('https://example.com')
        getBasePathSegments() >> []
    }

    McpTool tool(String id) {
        new ImmutableMcpTool.Builder()
                .id(id)
                .name(id)
                .description(id)
                .inputSchema(new ObjectSchema())
                .outputSchema(new ObjectSchema())
                .operation(operation)
                .build()
    }

    def 'a collection tool does not query the features'() {
        given:
        def featuresQuery = Mock(FeaturesQuery)
        def handler = Mock(FeaturesCoreQueriesHandler)
        def tools = new McpToolsCollections(appContext, Stub(ExtensionRegistry), Stub(FeaturesCoreProviders),
                featuresQuery, handler, authorizer, new ObjectMapper())
        def tool = tool('collection_building')

        when:
        tools.call(api, tool, [:], Optional.of(mcpRequest))

        then:
        1 * authorizer.checkAuthorization({ it.method == 'GET' && it.collectionId == Optional.of('building') },
                tool.operation.get(), Optional.of(user), Optional.empty()) >> { throw new NotAuthorizedException('Bearer') }
        0 * featuresQuery._
        0 * handler._
        thrown(NotAuthorizedException)
    }

    def 'a stored query tool does not execute the query'() {
        given:
        def repository = Mock(StoredQueryRepository)
        def handler = Mock(SearchQueriesHandler)
        def tools = new McpToolsStoredQueries(appContext, Stub(ExtensionRegistry), repository,
                Stub(FeaturesCoreProviders), handler, Stub(Cql), authorizer, new ObjectMapper())
        def tool = tool('query_all')

        when:
        tools.call(api, tool, [:], Optional.of(mcpRequest))

        then:
        1 * authorizer.checkAuthorization({ it.method == 'GET' && it.requestUri.path == '/buildings/search/all' },
                tool.operation.get(), Optional.of(user), Optional.empty()) >> { throw new NotAuthorizedException('Bearer') }
        0 * repository._
        0 * handler._
        thrown(NotAuthorizedException)
    }

    def 'a process tool does not execute the process'() {
        given:
        def process = new ImmutableProcessData.Builder().id('counts').version('1.0.0').build()
        def repository = Stub(ProcessRepository) {
            get('buildings', 'counts') >> Optional.of(process)
        }
        def executor = Mock(ProcessesExecutor)
        def tools = new McpToolsProcesses(appContext, Stub(ExtensionRegistry), repository, executor, authorizer,
                new ObjectMapper().findAndRegisterModules())
        def tool = tool('process_counts')

        when:
        tools.call(api, tool, [area: 'BU03070100'], Optional.of(mcpRequest))

        then:
        1 * authorizer.checkAuthorization({ it.method == 'POST' && it.requestUri.path == '/buildings/processes/counts/execution' },
                tool.operation.get(), Optional.of(user), { new String(it.get()).contains('BU03070100') }) >> { throw new NotAuthorizedException('Bearer') }
        0 * executor._
        thrown(NotAuthorizedException)
    }

    def 'the client is told that the call is not authorized'() {
        expect:
        McpServerImpl.toolError('query_all', new NotAuthorizedException('Bearer')) ==
                "Error executing tool 'query_all': HTTP 401 Unauthorized"
    }
}
