/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.tiles3d.app

import com.fasterxml.jackson.databind.ObjectMapper
import de.ii.ogcapi.collections.domain.ImmutableOgcApiCollection
import de.ii.ogcapi.common.domain.ImmutableLandingPage
import de.ii.ogcapi.features.core.domain.ImmutableFeaturesCoreConfiguration
import de.ii.ogcapi.foundation.domain.ApiMediaType
import de.ii.ogcapi.foundation.domain.ApiRequestContext
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration
import de.ii.ogcapi.foundation.domain.ExtensionRegistry
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.I18n
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.ImmutableQueryParameterSet
import de.ii.ogcapi.foundation.domain.Link
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.ogcapi.tiles3d.domain.Format3dTilesTileset
import de.ii.ogcapi.tiles3d.domain.ImmutableQueryInputTileset
import de.ii.ogcapi.tiles3d.domain.ImmutableTiles3dConfiguration
import de.ii.ogcapi.tiles3d.domain.QueriesHandler3dTiles
import de.ii.ogcapi.tiles3d.domain.Tile3dProviders
import de.ii.ogcapi.tiles3d.domain.Tiles3dConfiguration
import de.ii.xtraplatform.base.domain.resiliency.OptionalVolatileCapability
import de.ii.xtraplatform.tiles3d.domain.Tile3dAccess
import de.ii.xtraplatform.tiles3d.domain.Tile3dProvider
import de.ii.xtraplatform.tiles3d.domain.Tile3dProviderData
import de.ii.xtraplatform.tiles3d.domain.Tile3dSeeding
import de.ii.xtraplatform.tiles3d.domain.Tileset3dCommon
import de.ii.xtraplatform.web.domain.URICustomizer
import jakarta.ws.rs.NotAcceptableException
import jakarta.ws.rs.core.MultivaluedHashMap
import jakarta.ws.rs.core.Response
import org.glassfish.jersey.internal.MapPropertiesDelegate
import org.glassfish.jersey.server.ContainerRequest
import spock.lang.Specification

class Tiles3dVersionsSpec extends Specification {

    static final REGION = [0.1d, 0.9d, 0.2d, 1.0d, -5d, 150d]
    static final TILESET = "http://localhost/api/collections/building/3dtiles"
    static final V1 = "3dtiles-v1"
    static final V2 = "3dtiles-v2"
    static final JSON = "application/json"
    static final GLTF = "model/gltf+json"
    static final CESIUM = "application/json,*/*;q=0.01"

    def "the version is #expected for profile #profile, default #defaultVersion, f #f, accept #accept"() {
        when:
        def response = request(profile, defaultVersion, f, accept, true)

        then:
        response.getMediaType().toString() == expected

        and: "the content has the version"
        expected == JSON || new ObjectMapper().readTree(response.getEntity() as byte[]).at("/asset/version").asText() == "2.1"

        where:
        profile | defaultVersion | f     | accept || expected
        null    | null           | false | CESIUM || JSON
        null    | null           | true  | JSON   || JSON
        null    | null           | false | GLTF   || GLTF
        V1      | null           | false | CESIUM || JSON
        V2      | null           | false | CESIUM || GLTF
        V2      | null           | true  | JSON   || GLTF
        V2      | null           | false | JSON   || GLTF
        null    | V2             | false | CESIUM || GLTF
        null    | V2             | true  | JSON   || GLTF
        null    | V2             | false | JSON   || JSON
        V1      | V2             | false | CESIUM || JSON
    }

    def "version 1 is used, if the default version is not available"() {
        expect:
        request(null, V2, false, CESIUM, false).getMediaType().toString() == JSON
    }

    def "a tileset without version 2 cannot be requested with the media type"() {
        when:
        request(null, null, false, GLTF, false)

        then:
        thrown(NotAcceptableException)
    }

    def "the links of the response identify the versions"() {
        when:
        def links = request(V2, null, true, JSON, true).getLinks()
        def self = links.find { it.getRel() == "self" }
        def alternate = links.findAll { it.getRel() == "alternate" }

        then:
        parameters(self) == ["f=json", "profile=3dtiles-v2"] as Set
        self.getType() == GLTF
        self.getParams().get("profile") == "https://def.ldproxy.net/profile/${V2}"
        alternate.collect { parameters(it) } as Set == [["f=json", "profile=3dtiles-v1"] as Set, ["f=html", "profile=3dtiles-v2"] as Set] as Set
    }

    def "both JSON formats have the same format parameter value"() {
        given:
        def parameter = new QueryParameterFTileset(Stub(ExtensionRegistry), null)

        expect:
        Format3dTilesTilesetGltf.MEDIA_TYPE.parameter() == Format3dTilesTilesetJson.MEDIA_TYPE.parameter()
        !parameter.includeFormat(new Format3dTilesTilesetGltf(null))
    }

    def "the collection has links to the available versions: #expected"() {
        given:
        def api = api(null)
        def providers = providers(generated)
        def builder = new ImmutableOgcApiCollection.Builder().id("building")

        when:
        new Tileset3dTilesOnCollection(providers, i18n(), registry(providers)).process(
                builder, api.getData().getCollections().get("building"), api,
                new URICustomizer(uri), isNested, Stub(ApiMediaType), [], Optional.empty())

        then:
        versions(builder.build().getLinks()) == expected.collectEntries { v, type -> ["${TILESET}?f=json&profile=${v}".toString(), type] }

        and: "the link to the HTML representation does not have the format of the request"
        builder.build().getLinks().findAll { it.getType() == "text/html" }*.getHref() == [TILESET]

        where:
        uri                                                | isNested | generated || expected
        "http://localhost/api/collections/building?f=json" | false    | true      || [(V1): JSON, (V2): GLTF]
        "http://localhost/api/collections?f=json"          | true     | true      || [(V1): JSON, (V2): GLTF]
        "http://localhost/api/collections/building?f=json" | false    | false     || [(V1): JSON]
    }

    def "the landing page has links to the versions of the tileset of the dataset"() {
        given:
        def providers = providers(true)
        def builder = new ImmutableLandingPage.Builder()

        when:
        new Tileset3dTilesOnLandingPage(providers, i18n(), registry(providers)).process(
                builder, api(null), new URICustomizer("http://localhost/api?f=json"),
                Stub(ApiMediaType), [], Optional.empty())

        then:
        versions(builder.build().getLinks()) == [
                "http://localhost/api/3dtiles?f=json&profile=3dtiles-v1": JSON,
                "http://localhost/api/3dtiles?f=json&profile=3dtiles-v2": GLTF]
    }

    def "the default version of the collection has precedence over the one of the API"() {
        given:
        def api = new ImmutableTiles3dConfiguration.Builder().defaultProfiles(["3dtiles": V2]).build()
        def collection = new ImmutableTiles3dConfiguration.Builder().defaultProfiles(collectionDefault).build()

        expect:
        (collection.mergeInto(api as ExtensionConfiguration) as Tiles3dConfiguration).getDefaultProfiles() == ["3dtiles": expected]

        where:
        collectionDefault  || expected
        ["3dtiles": "3dtiles-v1"] || V1
        [:]                || V2
    }

    static Set<String> parameters(jakarta.ws.rs.core.Link link) {
        assert link.getUri().toString().startsWith(TILESET + "?")
        link.getUri().getQuery().split("&") as Set
    }

    static Map<String, String> versions(List<Link> links) {
        links.findAll { it.getRel().endsWith("tileset-3dtiles") && it.getType() != "text/html" }
                .collectEntries { [it.getHref(), it.getType()] }
    }

    Response request(String profile, String defaultVersion, boolean f, String accept, boolean generated) {
        def providers = providers(generated)
        def registry = registry(providers)
        def api = api(defaultVersion)
        def query = [f ? "f=json" : null, profile ? "profile=${profile}" : null].findAll().join("&")
        def uri = URI.create(TILESET + (query ? "?" + query : ""))
        def request = new ContainerRequest(URI.create("http://localhost/"), uri, "GET", null, new MapPropertiesDelegate([:]), null)
        request.header("Accept", accept)

        Map<String, Object> parameters = [:]
        if (f) parameters.put("f", Format3dTilesTilesetJson.MEDIA_TYPE)
        if (profile) parameters.put("profile", registry.getExtensionsForType(Profile3dTiles).findAll { it.getId() == profile })

        ApiRequestContext context = Stub(ApiRequestContext)
        context.getApi() >> api
        context.getUriCustomizer() >> new URICustomizer(uri)
        context.getMediaType() >> (accept == GLTF ? Format3dTilesTilesetGltf.MEDIA_TYPE : Format3dTilesTilesetJson.MEDIA_TYPE)
        context.getAlternateMediaTypes() >> [Format3DTilesTilesetHtml.MEDIA_TYPE, accept == GLTF ? Format3dTilesTilesetJson.MEDIA_TYPE : Format3dTilesTilesetGltf.MEDIA_TYPE]
        context.getLanguage() >> Optional.empty()
        context.getRequest() >> Optional.of(request)
        context.getMaxResponseLinkHeaderSize() >> 8192
        context.getQueryParameterSet() >> new ImmutableQueryParameterSet.Builder().values(new MultivaluedHashMap<>()).typedValues(parameters).build()

        def queryInput = new ImmutableQueryInputTileset.Builder()
                .collectionId("building")
                .profiles(QueryParameterProfile3dTiles.getRequestedProfiles(context))
                .includeLinkHeader(true)
                .build()

        return new QueriesHandler3dTilesImpl(registry, i18n(), providers)
                .handle(QueriesHandler3dTiles.Query.TILESET, queryInput, context)
    }

    I18n i18n() {
        I18n i18n = Stub(I18n)
        i18n.getLanguages() >> [Locale.ENGLISH].toSet()
        i18n.get(*_) >> "{{version}}"
        i18n
    }

    ExtensionRegistry registry(Tile3dProviders providers) {
        ExtensionRegistry registry = Stub(ExtensionRegistry)
        // not in the order of the versions
        registry.getExtensionsForType(Profile3dTiles) >> [new Profile3dTilesV2(registry, providers), new Profile3dTilesV1(registry)]
        registry
    }

    OgcApi api(String defaultVersion) {
        def tiles3d = new ImmutableTiles3dConfiguration.Builder()
                .enabled(true)
                .defaultProfiles(defaultVersion ? ["3dtiles": defaultVersion] : [:])
                .build()
        def collection = new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                .id("building")
                .label("Building")
                .addExtensions(tiles3d)
                .addExtensions(new ImmutableFeaturesCoreConfiguration.Builder().enabled(true).build())
                .build()
        def apiData = new ImmutableOgcApiDataV2.Builder()
                .id("api")
                .addExtensions(tiles3d)
                .collections(["building": collection as FeatureTypeConfigurationOgcApi])
                .build()
        def html = Stub(Format3dTilesTileset)
        html.getMediaType() >> Format3DTilesTilesetHtml.MEDIA_TYPE
        def json = Stub(Format3dTilesTileset)
        json.getMediaType() >> Format3dTilesTilesetJson.MEDIA_TYPE
        json.getEntity(*_) >> "v1"
        def formats = [html, json, new Format3dTilesTilesetGltf(null)]

        OgcApi api = Stub(OgcApi)
        api.getData() >> apiData
        api.getOutputFormat(*_) >> { args -> formats.stream().filter { it.getMediaType().type() == args[1].type() }.findFirst() }
        api
    }

    Tile3dProviders providers(boolean generated) {
        Tile3dAccess access = Stub(Tile3dAccess)
        access.getMetadata(_ as String) >> Optional.of(Tiles3dVersion2Spec.tileset(REGION))

        Tile3dProviderData data = Stub(Tile3dProviderData)
        data.getTilesets() >> [(Tiles3dBuildingBlock.DATASET_TILES): Stub(Tileset3dCommon)]

        Tile3dProvider provider = Stub(Tile3dProvider)
        provider.getData() >> data
        provider.access() >> capability(access, true)
        provider.seeding() >> capability(Stub(Tile3dSeeding), generated)

        // the default methods of the interface are used
        new Tile3dProviders() {
            boolean hasTile3dProvider(OgcApiDataV2 apiData) { true }

            Optional<Tile3dProvider> getTile3dProvider(OgcApiDataV2 apiData) { Optional.of(provider) }

            boolean hasTile3dProvider(OgcApiDataV2 apiData, FeatureTypeConfigurationOgcApi collectionData) { true }

            Optional<Tile3dProvider> getTile3dProvider(OgcApiDataV2 apiData, FeatureTypeConfigurationOgcApi collectionData) { Optional.of(provider) }

            Tile3dProvider getTile3dProviderOrThrow(OgcApiDataV2 apiData, FeatureTypeConfigurationOgcApi collectionData) { provider }
        }
    }

    OptionalVolatileCapability<?> capability(Object value, boolean available) {
        OptionalVolatileCapability<?> capability = Stub(OptionalVolatileCapability)
        capability.isSupported() >> available
        capability.isAvailable() >> available
        capability.get() >> value
        capability
    }
}
