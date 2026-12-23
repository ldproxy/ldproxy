/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.search.app

import de.ii.ogcapi.features.core.domain.FeaturesCoreConfiguration
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders
import de.ii.ogcapi.features.search.domain.QueryExpression
import de.ii.ogcapi.features.search.domain.StoredQueryExpression
import de.ii.ogcapi.features.search.domain.StoredQueryRepository
import de.ii.ogcapi.features.search.domain.StoredQueryValidator
import de.ii.ogcapi.features.search.domain.StoredQueryValue
import de.ii.ogcapi.foundation.domain.ExtensionRegistry
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.ogcapi.foundation.domain.SchemaValidator
import de.ii.xtraplatform.base.domain.resiliency.OptionalVolatileCapability
import de.ii.xtraplatform.base.domain.resiliency.VolatileRegistry
import de.ii.xtraplatform.cql.app.CqlImpl
import de.ii.xtraplatform.cql.domain.Cql
import de.ii.xtraplatform.cql.domain.CustomFunction
import de.ii.xtraplatform.cql.domain.ImmutableCql2FunctionArgument
import de.ii.xtraplatform.crs.domain.CrsInfo
import de.ii.xtraplatform.crs.domain.CrsTransformerFactory
import de.ii.xtraplatform.crs.domain.OgcCrs
import de.ii.xtraplatform.features.domain.FeatureProvider
import de.ii.xtraplatform.features.domain.FeatureQueries
import de.ii.xtraplatform.values.domain.ValueStore
import jakarta.ws.rs.BadRequestException
import spock.lang.Specification

/**
 * The feature provider passes unknown functions on to the database, so they have to be rejected for
 * every collection, also for those without queryables.
 */
class FilterFunctionValidationSpec extends Specification {

    static final Cql CQL = new CqlImpl()

    static final String PROPERTY = '{"op": "=", "args": [{"property": "name"}, "a"]}'
    static final String BUILT_IN = '{"op": "=", "args": [{"function": {"name": "upper", "args": [{"property": "name"}]}}, "A"]}'
    static final String CUSTOM = '{"op": "=", "args": [{"function": {"name": "my_match", "args": [{"property": "name"}, "a"]}}, true]}'
    static final String UNKNOWN = '{"op": "=", "args": [{"function": {"name": "pg_sleep", "args": [1]}}, "a"]}'
    static final String UNKNOWN_IN_LIST = '{"op": "in", "args": [{"property": "name"}, ["a", {"function": {"name": "pg_sleep", "args": [1]}}]]}'

    OgcApiDataV2 apiData = Stub()
    OgcApi api = Stub()
    FeaturesCoreProviders providers = Stub()
    SearchQueriesHandlerImpl handler

    def setup() {
        FeaturesCoreConfiguration featuresCore = Stub()
        featuresCore.getDefaultPageSize() >> 10
        featuresCore.getFeatureType() >> Optional.empty()
        featuresCore.getCoordinatePrecision() >> [:]

        FeatureTypeConfigurationOgcApi withoutQueryables = Stub()
        withoutQueryables.getExtension(_) >> Optional.empty()

        apiData.isCollectionEnabled('places') >> true
        apiData.getCollectionData('places') >> Optional.of(withoutQueryables)
        apiData.getExtension(FeaturesCoreConfiguration) >> Optional.of(featuresCore)
        apiData.getExtension(_) >> Optional.empty()
        apiData.getExtension(_, _) >> Optional.empty()
        api.getData() >> apiData

        providers.getFeatureProvider(_, _) >> Optional.of(providerWith(customFunction()))

        handler = new SearchQueriesHandlerImpl(
                null, Stub(CrsTransformerFactory), Stub(ExtensionRegistry), Stub(ValueStore), Stub(CrsInfo),
                CQL, providers, Stub(StoredQueryRepository), Stub(SchemaValidator), Stub(VolatileRegistry))
    }

    def 'an unknown function is rejected with a 400: #position'() {
        when:
        handler.getMultiFeatureQuery(api, QueryExpression.of(body(json)), OgcCrs.CRS84)

        then:
        BadRequestException e = thrown()
        e.response.status == 400
        e.message.contains('pg_sleep')

        where:
        position                               | json
        'filter for a single collection'       | singleCollection(UNKNOWN)
        'top-level filter of several queries'  | queries(UNKNOWN, PROPERTY)
        'filter of a single query'             | queries(PROPERTY, UNKNOWN)
        'element of an IN list'                | singleCollection(UNKNOWN_IN_LIST)
        'element of an IN list in a query'     | queries(PROPERTY, UNKNOWN_IN_LIST)
    }

    def 'a filter with #content is accepted'() {
        when:
        def query = handler.getMultiFeatureQuery(api, QueryExpression.of(body(singleCollection(filter))), OgcCrs.CRS84)

        then:
        query.getQueries().get(0).getFilters().size() == 1

        and:
        storedQueryErrors(singleCollection(filter)).isEmpty()

        where:
        content                | filter
        'a property'           | PROPERTY
        'a built-in function'  | BUILT_IN
        'a custom function'    | CUSTOM
    }

    def 'an unknown function in a stored query is reported: #position'() {
        when:
        List<String> errors = storedQueryErrors(json)

        then:
        errors.size() == 1
        errors.get(0).contains('pg_sleep')

        where:
        position                               | json
        'filter for a single collection'       | singleCollection(UNKNOWN)
        'top-level filter of several queries'  | queries(UNKNOWN, PROPERTY)
        'filter of a single query'             | queries(PROPERTY, UNKNOWN)
        'element of an IN list'                | singleCollection(UNKNOWN_IN_LIST)
    }

    private List<String> storedQueryErrors(String json) {
        StoredQueryValue value = QueryExpression.MAPPER.readValue(body(json.replaceFirst(/\{/, '{"id": "q1", ')), StoredQueryValue)
        StoredQueryExpression query = StoredQueryExpression.from(value, CQL)
        return query.accept(new StoredQueryValidator(query.getParameters(), null, CQL, apiData, providers))
    }

    private FeatureProvider providerWith(CustomFunction function) {
        FeatureQueries featureQueries = Stub()
        featureQueries.getCql2Functions() >> [function]
        OptionalVolatileCapability<FeatureQueries> queries = Stub()
        queries.isSupported() >> true
        queries.get() >> featureQueries
        FeatureProvider provider = Stub()
        provider.queries() >> queries
        return provider
    }

    private static CustomFunction customFunction() {
        return CustomFunction.of(
                'my_match', 'Matches a pattern.', [argument('value'), argument('pattern')], ['BOOLEAN'],
                [SQL: 'upper($value) LIKE $pattern'])
    }

    private static argument(String name) {
        return new ImmutableCql2FunctionArgument.Builder().name(name).addType('STRING').build()
    }

    private static String singleCollection(String filter) {
        return """{"collections": ["places"], "filter": ${filter}}"""
    }

    private static String queries(String topLevelFilter, String queryFilter) {
        return """{"filter": ${topLevelFilter}, "queries": [{"collections": ["places"], "filter": ${queryFilter}}]}"""
    }

    private static InputStream body(String json) {
        return new ByteArrayInputStream(json.getBytes('UTF-8'))
    }
}
