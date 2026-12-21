/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.app

import de.ii.ogcapi.foundation.domain.ApiOperation
import de.ii.ogcapi.foundation.domain.ApiSecurity.PolicyAttribute
import de.ii.ogcapi.foundation.domain.ImmutableApiMediaType
import de.ii.ogcapi.foundation.domain.ImmutableStaticRequestContext
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter
import de.ii.ogcapi.foundation.domain.QueryParameterSet
import de.ii.xtraplatform.base.domain.AppContext
import jakarta.ws.rs.core.MediaType
import spock.lang.Specification

class PolicyObligationFulfillerParametersSpec extends Specification {

    def fulfiller = new PolicyObligationFulfillerParameters()

    ImmutableStaticRequestContext internalRequest() {
        def appContext = Stub(AppContext)
        appContext.getPathPrefix() >> []
        def parameter = Stub(OgcApiQueryParameter)
        parameter.getId() >> 'status'
        parameter.getName() >> 'status'

        new ImmutableStaticRequestContext.Builder()
                .webContext(appContext)
                .api(Stub(OgcApi))
                .requestUri(URI.create('https://example.com/buildings/search/all'))
                .method('GET')
                .mediaType(new ImmutableApiMediaType.Builder().type(MediaType.APPLICATION_JSON_TYPE).build())
                .queryParameterSet(QueryParameterSet.of([parameter], [limit: '10']))
                .build()
    }

    Map<String, PolicyAttribute> obligations(String parameter) {
        def attribute = Stub(PolicyAttribute)
        attribute.getParameter() >> Optional.of(parameter)
        [visible: attribute]
    }

    def 'a policy adds its query parameter to an internal request'() {
        when:
        def result = fulfiller.fulfill(obligations('status'), Stub(ApiOperation), internalRequest(), [visible: 'public'])

        then:
        result.second() == ['visible'] as Set
        result.first().queryParameterSet.values.getFirst('status') == 'public'
        result.first().queryParameterSet.values.getFirst('limit') == '10'
        result.first().method == 'GET'
    }

    def 'a query parameter that the request cannot have is an error, the obligation is not skipped'() {
        when:
        fulfiller.fulfill(obligations('owner'), Stub(ApiOperation), internalRequest(), [visible: 'public'])

        then:
        thrown(IllegalStateException)
    }
}
