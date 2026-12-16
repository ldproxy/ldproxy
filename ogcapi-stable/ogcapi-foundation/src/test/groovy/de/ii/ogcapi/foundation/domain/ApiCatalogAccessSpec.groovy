/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.domain

import de.ii.xtraplatform.base.domain.auth.User
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore
import de.ii.xtraplatform.services.domain.ServiceData
import de.ii.xtraplatform.web.domain.URICustomizer
import jakarta.ws.rs.NotAuthorizedException
import jakarta.ws.rs.WebApplicationException
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import spock.lang.Specification

import java.security.Principal

class ApiCatalogAccessSpec extends Specification {

    static final ApiMediaType HTML = new ImmutableApiMediaType.Builder()
            .type(MediaType.TEXT_HTML_TYPE)
            .label("HTML")
            .parameter("html")
            .build()

    LoginRedirectHandler loginHandler = Mock()
    ExtensionRegistry extensionRegistry = Mock() {
        getExtensionsForType(LoginRedirectHandler) >> [loginHandler]
        getExtensionsForType(_) >> []
    }
    ApiSecurityInfo apiSecurityInfo = Mock() {
        isDiscoverable(_, _) >> { OgcApiDataV2 apiData, Optional<User> user -> apiData.id in discoverableIds }
        getActiveScopes(_) >> [:]
    }
    I18n i18n = Mock() {
        get(_, _) >> "text"
    }

    Set<String> discoverableIds = []

    TestCatalogProvider provider = new TestCatalogProvider(
            i18n, Mock(EntityDataDefaultsStore), extensionRegistry, apiSecurityInfo)

    def "only discoverable APIs are listed"() {
        given:
        discoverableIds = ["a"]

        when:
        ApiCatalog catalog = catalog([api("a"), api("b")], [:], Optional.empty())

        then:
        catalog.apis*.id == ["a"]
        0 * loginHandler.redirect(_, _, _, _)
    }

    def "an anonymous user is redirected to the login if no API is discoverable"() {
        given:
        loginHandler.isEnabledFor(api("b"), HTML) >> true
        loginHandler.getLoginProvider(_) >> Optional.empty()
        loginHandler.redirect(_, _, _, _) >> { callRealMethod() }
        loginHandler.getLoginUri(_, _, _, _) >> { callRealMethod() }

        when:
        catalog([api("a"), api("b")], [name: "b"], Optional.empty())

        then:
        WebApplicationException e = thrown()
        e.response.status == 303
        e.response.location.path == "/geo/_login"

        and: "the forwarded prefix and the query parameters are kept"
        e.response.location.query.contains("https://example.com/geo?name=b")

        and: "the auth cookies are deleted with the secure flag on https"
        e.response.headers.get("Set-Cookie").size() == 2
        e.response.headers.get("Set-Cookie").every { it.toString().contains("Secure") }
    }

    def "an anonymous user is denied access if no API is discoverable and no login is enabled"() {
        given:
        loginHandler.isEnabledFor(_, _) >> false

        when:
        catalog([api("a")], [:], Optional.empty())

        then:
        thrown(NotAuthorizedException)
        0 * loginHandler.redirect(_, _, _, _)
    }

    def "an authenticated user is not redirected to the login"() {
        given:
        loginHandler.isEnabledFor(_, _) >> true

        when:
        ApiCatalog catalog = catalog([api("a")], [:], Optional.of(Mock(User)))

        then:
        catalog.apis.isEmpty()
        0 * loginHandler.redirect(_, _, _, _)
    }

    def "a filter without matches does not lead to a login"() {
        given:
        discoverableIds = ["a"]
        loginHandler.isEnabledFor(_, _) >> true

        when:
        ApiCatalog catalog = catalog([api("a"), api("b")], [name: "nomatch"], Optional.empty())

        then:
        catalog.apis.isEmpty()
        0 * loginHandler.redirect(_, _, _, _)
    }

    ApiCatalog catalog(List<ServiceData> apis, Map<String, String> queryParameters, Optional<Principal> user) {
        provider.getCatalog(
                apis,
                new URICustomizer("https://example.com/geo"),
                Optional.of(Locale.ENGLISH),
                queryParameters,
                user)
    }

    static OgcApiDataV2 api(String id) {
        new ImmutableOgcApiDataV2.Builder()
                .id(id)
                .label(id.toUpperCase())
                .serviceType("OGC_API")
                .build()
    }

    static class TestCatalogProvider extends ApiCatalogProvider {

        TestCatalogProvider(
                I18n i18n,
                EntityDataDefaultsStore defaultsStore,
                ExtensionRegistry extensionRegistry,
                ApiSecurityInfo apiSecurityInfo) {
            super(i18n, defaultsStore, extensionRegistry, apiSecurityInfo)
        }

        @Override
        Response getServiceListing(
                List<ServiceData> services,
                URICustomizer uriCustomizer,
                Map<String, String> queryParameters,
                Optional<Principal> user,
                Optional<Locale> language) {
            Response.ok(getCatalog(services, uriCustomizer, language, queryParameters, user)).build()
        }

        @Override
        ApiMediaType getApiMediaType() {
            HTML
        }

        @Override
        MediaType getMediaType() {
            HTML.type()
        }
    }
}
