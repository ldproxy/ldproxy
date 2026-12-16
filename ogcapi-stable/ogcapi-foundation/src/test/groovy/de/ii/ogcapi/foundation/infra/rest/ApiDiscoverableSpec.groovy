/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.infra.rest

import de.ii.ogcapi.foundation.domain.ApiSecurity
import de.ii.ogcapi.foundation.domain.ExtensionRegistry
import de.ii.ogcapi.foundation.domain.ImmutableApiSecurity
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.xtraplatform.auth.domain.PolicyDecider
import de.ii.xtraplatform.base.domain.auth.User
import spock.lang.Specification

class ApiDiscoverableSpec extends Specification {

    ApiRequestAuthorizerImpl authorizer = new ApiRequestAuthorizerImpl(
            Mock(ExtensionRegistry), Mock(PolicyDecider), { [] as Set }, { [] as Set })

    def "an API without access control is discoverable"() {
        expect:
        authorizer.isDiscoverable(apiData(null), Optional.empty())
    }

    def "an API is discoverable for anonymous users if public permissions cover discover"() {
        expect:
        authorizer.isDiscoverable(apiData(security(publicGroup)), Optional.empty()) == discoverable

        where:
        publicGroup                          || discoverable
        ["read"]                             || true
        ["discover"]                         || true
        ["discover:getApiCatalog"]           || true
        ["read::api"]                        || true
        ["discover:getApiCatalog::api"]      || true
        ["read::other"]                      || false
        ["data:read"]                        || false
        ["noaccess"]                         || false
    }

    def "a restricted API is discoverable for a user with a covering permission"() {
        given:
        User user = Mock(User) {
            getPermissions("api") >> (permissions as Set)
        }

        expect:
        authorizer.isDiscoverable(apiData(security(["noaccess"])), Optional.of(user)) == discoverable

        where:
        permissions                          || discoverable
        ["read"]                             || true
        ["read::api"]                        || true
        ["discover:getApiCatalog::api"]      || true
        ["read::other"]                      || false
        ["data:read"]                        || false
    }

    def "a disabled access control does not restrict discovery"() {
        given:
        ApiSecurity disabled = new ImmutableApiSecurity.Builder()
                .enabled(false)
                .putGroups("public", ["noaccess"] as Set)
                .build()

        expect:
        authorizer.isDiscoverable(apiData(disabled), Optional.empty())
    }

    static ApiSecurity security(List<String> publicGroup) {
        new ImmutableApiSecurity.Builder()
                .putGroups("public", publicGroup as Set)
                .build()
    }

    static OgcApiDataV2 apiData(ApiSecurity accessControl) {
        new ImmutableOgcApiDataV2.Builder()
                .id("api")
                .serviceType("OGC_API")
                .accessControl(Optional.ofNullable(accessControl))
                .build()
    }
}
