/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.tiles3d.app

import de.ii.ogcapi.foundation.domain.ApiRequestContext
import de.ii.ogcapi.foundation.domain.ExtensionRegistry
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.I18n
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.ogcapi.foundation.domain.QueryParameterSet
import de.ii.ogcapi.tiles3d.domain.Format3dTilesTileset
import de.ii.ogcapi.tiles3d.domain.ImmutableQueryInputTileset
import de.ii.ogcapi.tiles3d.domain.QueriesHandler3dTiles
import de.ii.ogcapi.tiles3d.domain.Tile3dProviders
import de.ii.xtraplatform.tiles3d.domain.Tile3dSeeding
import de.ii.xtraplatform.tiles3d.domain.spec.ImmutableAssetMetadata
import de.ii.xtraplatform.tiles3d.domain.spec.ImmutableBoundingVolume
import de.ii.xtraplatform.tiles3d.domain.spec.ImmutableTile3d
import de.ii.xtraplatform.tiles3d.domain.spec.ImmutableTileset3d
import de.ii.xtraplatform.tiles3d.domain.spec.Tileset3d
import de.ii.xtraplatform.web.domain.URICustomizer
import spock.lang.Specification

import java.util.function.Function

class TilesetSchemaUriSpec extends Specification {

    def "the tileset of a collection references the glTF schema of the collection"() {
        when:
        Tileset3d tileset = request("http://localhost/api/collections/building/3dtiles?f=json", "building")

        then:
        tileset.schemaUri == Optional.of("http://localhost/api/collections/building/gltf/schema")
    }

    def "the tileset of the dataset does not reference a glTF schema"() {
        when:
        Tileset3d tileset = request("http://localhost/api/3dtiles?f=json", null)

        then:
        tileset.schemaUri.isEmpty()
    }

    private Tileset3d request(String uri, String collectionId) {
        OgcApiDataV2 apiData = Stub(OgcApiDataV2)
        apiData.isCollectionEnabled(_) >> true
        apiData.getCollectionData(_ as String) >> Optional.of(Stub(FeatureTypeConfigurationOgcApi))
        apiData.getMetadata() >> Optional.empty()

        Format3dTilesTileset format = Stub(Format3dTilesTileset)
        format.getMediaType() >> Format3dTilesTilesetJson.MEDIA_TYPE
        format.getEntity(*_) >> { args -> args[0] }

        OgcApi api = Stub(OgcApi)
        api.getData() >> apiData
        api.getOutputFormat(*_) >> Optional.of(format)

        ApiRequestContext requestContext = Stub(ApiRequestContext)
        requestContext.getApi() >> api
        requestContext.getUriCustomizer() >> new URICustomizer(uri)
        requestContext.getMediaType() >> Format3dTilesTilesetJson.MEDIA_TYPE
        requestContext.getAlternateMediaTypes() >> []
        requestContext.getLanguage() >> Optional.empty()
        requestContext.getRequest() >> Optional.empty()
        requestContext.getQueryParameterSet() >> QueryParameterSet.of()

        Tile3dProviders providers = Stub(Tile3dProviders)
        providers.getTileset3dMetadataOrThrow(_, _ as Optional) >> tileset()
        providers.getTile3dProvider(_, _ as Function) >> Optional.of(Stub(Tile3dSeeding))

        I18n i18n = Stub(I18n)
        i18n.getLanguages() >> [Locale.ENGLISH].toSet()

        def queryInput = new ImmutableQueryInputTileset.Builder()
                .collectionId(Optional.ofNullable(collectionId))
                .includeLinkHeader(false)
                .build()

        ExtensionRegistry extensionRegistry = Stub(ExtensionRegistry)
        extensionRegistry.getExtensionsForType(Profile3dTiles) >> [version1(extensionRegistry)]

        return new QueriesHandler3dTilesImpl(extensionRegistry, i18n, providers)
                .handle(QueriesHandler3dTiles.Query.TILESET, queryInput, requestContext)
                .entity as Tileset3d
    }

    private static Profile3dTiles version1(ExtensionRegistry extensionRegistry) {
        return new Profile3dTilesV1(extensionRegistry) {
            @Override
            boolean isEnabledForApi(OgcApiDataV2 apiData) { true }

            @Override
            boolean isEnabledForApi(OgcApiDataV2 apiData, String collectionId) { true }
        }
    }

    private static Tileset3d tileset() {
        return new ImmutableTileset3d.Builder()
                .asset(new ImmutableAssetMetadata.Builder().version("1.1").build())
                .root(new ImmutableTile3d.Builder()
                        .boundingVolume(new ImmutableBoundingVolume.Builder().region([0.1d, 0.9d, 0.2d, 1.0d, 0d, 100d]).build())
                        .geometricError(100f)
                        .build())
                .build()
    }
}
