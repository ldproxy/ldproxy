/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.core.app

import de.ii.ogcapi.collections.domain.ImmutableOgcApiCollection
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders
import de.ii.ogcapi.features.core.domain.ImmutableFeaturesCoreConfiguration
import de.ii.ogcapi.foundation.domain.ExtensionRegistry
import de.ii.ogcapi.foundation.domain.I18n
import de.ii.ogcapi.foundation.domain.ImmutableApiMediaType
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.xtraplatform.base.domain.resiliency.OptionalVolatileCapability
import de.ii.xtraplatform.crs.domain.BoundingBox
import de.ii.xtraplatform.crs.domain.CrsInfo
import de.ii.xtraplatform.crs.domain.CrsTransformer
import de.ii.xtraplatform.crs.domain.CrsTransformerFactory
import de.ii.xtraplatform.crs.domain.EpsgCrs
import de.ii.xtraplatform.crs.domain.OgcCrs
import de.ii.xtraplatform.features.domain.DatasetChange
import de.ii.xtraplatform.features.domain.Extent
import de.ii.xtraplatform.features.domain.FeatureChange
import de.ii.xtraplatform.features.domain.FeatureCrs
import de.ii.xtraplatform.features.domain.FeatureExtents
import de.ii.xtraplatform.features.domain.FeatureProvider
import de.ii.xtraplatform.features.domain.FeatureSchema
import de.ii.xtraplatform.features.domain.ImmutableExtent
import de.ii.xtraplatform.features.domain.ImmutableSpatialExtent
import de.ii.xtraplatform.web.domain.URICustomizer
import jakarta.ws.rs.core.MediaType
import spock.lang.Specification

import java.time.Instant

class SpatialExtentClustersSpec extends Specification {

    static final EpsgCrs NATIVE_CRS = EpsgCrs.of(25832)
    static final BoundingBox OVERALL = BoundingBox.of(5, 49, 10, 52, OgcCrs.CRS84)
    static final BoundingBox WEST = BoundingBox.of(5, 49, 6, 50, OgcCrs.CRS84)
    static final BoundingBox EAST = BoundingBox.of(9, 51, 10, 52, OgcCrs.CRS84)
    static final Extent FIXED = ImmutableExtent.builder()
            .spatial(ImmutableSpatialExtent.builder().xmin(6.0d).ymin(49.0d).xmax(8.0d).ymax(51.0d).build())
            .build()

    OgcApi api = Mock()
    FeatureExtents extents = Mock()
    FeaturesCoreProviders providers = Stub()
    CrsTransformerFactory transformers = Stub()

    // initialization of the metadata, on startup and after a change of the dataset

    def "the clusters of the provider are set in CRS84"() {
        given:
        withApi(10, null)
        withExtents()
        BoundingBox nativeWest = BoundingBox.of(1, 2, 3, 4, NATIVE_CRS)
        CrsTransformer transformer = Stub() {
            transformBoundingBox(nativeWest) >> WEST
        }
        transformers.getTransformer(NATIVE_CRS, OgcCrs.CRS84) >> Optional.of(transformer)

        when:
        init()

        then:
        1 * extents.getSpatialExtent("foo") >> Optional.of(OVERALL)
        1 * extents.getSpatialExtentClusters("foo", 10) >> [nativeWest, EAST]
        1 * api.setSpatialExtentClusters("foo", [WEST, EAST], 10)
        0 * api.removeSpatialExtentClusters(_)
    }

    def "without the option no clusters are computed and existing clusters are removed"() {
        given:
        withApi(maxClusters, null)
        withExtents()

        when:
        init()

        then:
        1 * extents.getSpatialExtent("foo") >> Optional.of(OVERALL)
        0 * extents.getSpatialExtentClusters(*_)
        0 * api.setSpatialExtentClusters(*_)
        1 * api.removeSpatialExtentClusters("foo")

        where:
        maxClusters << [null, 0, 1]
    }

    def "a fixed extent has no clusters"() {
        given:
        withApi(10, FIXED)
        withExtents()

        when:
        init()

        then:
        0 * extents.getSpatialExtentClusters(*_)
        1 * api.removeSpatialExtentClusters("foo")
    }

    def "a provider that does not support clusters has none, a collection without data can get them later"() {
        given:
        withApi(10, null, extent)
        withExtents()

        when:
        init()

        then:
        1 * extents.getSpatialExtent("foo") >> Optional.ofNullable(extent)
        1 * extents.getSpatialExtentClusters("foo", 10) >> []
        set * api.setSpatialExtentClusters("foo", [], 10)
        removed * api.removeSpatialExtentClusters("foo")

        where:
        extent  | set | removed
        OVERALL | 0   | 1
        null    | 1   | 0
    }

    def "clusters are not used if one of them cannot be determined in CRS84"() {
        given: "a cluster that crosses the antimeridian"
        withApi(10, null)
        withExtents()

        when:
        init()

        then:
        1 * extents.getSpatialExtent("foo") >> Optional.of(OVERALL)
        1 * extents.getSpatialExtentClusters("foo", 10) >> [WEST, BoundingBox.of(179, 0, -179, 1, OgcCrs.CRS84)]
        0 * api.setSpatialExtentClusters(*_)
        1 * api.removeSpatialExtentClusters("foo")
    }

    // changes of features

    def "the clusters are updated with the changed features"() {
        given:
        withApi(10, null)
        FeatureChange change = Stub() {
            getAction() >> FeatureChange.Action.CREATE
            getFeatureType() >> "foo"
            getFeatureIds() >> ["1"]
            getNewBoundingBox() >> Optional.of(EAST)
            getNewInterval() >> Optional.empty()
            getModified() >> Instant.now()
        }

        when:
        buildingBlock().onFeatureChange(api).onFeatureChange(change)

        then:
        1 * api.updateSpatialExtentClusters("foo", EAST)
    }

    // the collection resource

    def "the overall bounding box is followed by the clusters, in both CRS"() {
        given:
        withApi(10, null)
        withStorageCrs { x, y -> [x * 10, y * 10] }

        when:
        def extent = collectionExtent([WEST, EAST])

        then:
        extent.bbox as List == [[5d, 49d, 10d, 52d], [5d, 49d, 6d, 50d], [9d, 51d, 10d, 52d]]
        extent.storageCrsBbox.get() as List == [[50d, 490d, 100d, 520d], [50d, 490d, 60d, 500d], [90d, 510d, 100d, 520d]]
    }

    def "without several clusters there is only the overall bounding box"() {
        given:
        withApi(10, null)
        withStorageCrs { x, y -> [x * 10, y * 10] }

        when:
        def extent = collectionExtent(clusters)

        then:
        extent.bbox as List == [[5d, 49d, 10d, 52d]]
        extent.storageCrsBbox.get() as List == [[50d, 490d, 100d, 520d]]

        where:
        clusters << [[], [WEST]]
    }

    def "the storage CRS has no clusters if one of them cannot be transformed"() {
        given: "a transformation that fails for a corner of the second cluster"
        withApi(10, null)
        withStorageCrs { x, y -> [x == 9d && y == 51d ? Double.NaN : x, y] }

        when:
        def extent = collectionExtent([WEST, EAST])

        then:
        extent.bbox.length == 3
        extent.storageCrsBbox.get() as List == [[5d, 49d, 10d, 52d]]
    }

    def buildingBlock() {
        new FeaturesCoreBuildingBlock(providers, transformers, null)
    }

    void init() {
        DatasetChange change = Stub() {
            getFeatureTypes() >> ["foo"]
            getModified() >> Instant.now()
        }
        buildingBlock().onDatasetChange(api).onDatasetChange(change)
    }

    def collectionExtent(List<BoundingBox> clusters) {
        api.getSpatialExtentClusters("foo") >> clusters
        api.getTemporalExtent(_) >> Optional.empty()
        api.getItemCount(_) >> Optional.empty()
        ExtensionRegistry registry = Stub() {
            getExtensionsForType(_) >> []
        }
        I18n i18n = Stub() {
            get(*_) >> ""
        }
        CrsInfo crsInfo = Stub() {
            isSupported(_) >> true
            is3d(_) >> false
        }

        def collection = new ImmutableOgcApiCollection.Builder().id("foo")
        new CollectionExtensionFeatures(registry, i18n, providers, transformers, crsInfo).process(
                collection, api.getData().getCollections().get("foo"), api, new URICustomizer("http://localhost/collections/foo"), false,
                new ImmutableApiMediaType.Builder().type(MediaType.APPLICATION_JSON_TYPE).build(), [], Optional.empty())
        collection.build().extent.get().spatial.get()
    }

    void withApi(Integer maxClusters, Extent extent, BoundingBox overall = OVERALL) {
        OgcApiDataV2 apiData = new ImmutableOgcApiDataV2.Builder()
                .id("api")
                .serviceType("OGC_API")
                .putCollections("foo", new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                        .id("foo")
                        .label("foo")
                        .addExtensions(new ImmutableFeaturesCoreConfiguration.Builder()
                                .enabled(true)
                                .extentClusters(maxClusters)
                                .extent(Optional.ofNullable(extent))
                                .build())
                        .build())
                .build()
        api.getData() >> apiData
        api.getSpatialExtent("foo") >> Optional.ofNullable(overall)
    }

    void withExtents() {
        extents.getTemporalExtent(_) >> Optional.empty()
        def extentsCapability = Stub(OptionalVolatileCapability)
        FeatureProvider provider = Stub() {
            extents() >> extentsCapability
        }
        providers.getFeatureProvider(_, _, _) >> { args ->
            args[2].apply(provider).is(extentsCapability) ? Optional.of(extents) : Optional.empty()
        }
    }

    void withStorageCrs(Closure<List<Double>> conversion) {
        FeatureSchema schema = Stub() {
            getPrimaryGeometry() >> Optional.of(Stub(FeatureSchema))
            getPrimaryInstant() >> Optional.empty()
            getPrimaryInterval() >> Optional.empty()
        }
        providers.getFeatureSchema(_, _) >> Optional.of(schema)
        FeatureCrs crs = Stub() {
            getNativeCrs() >> NATIVE_CRS
        }
        providers.getFeatureProvider(_, _, _) >> Optional.of(crs)
        CrsTransformer transformer = Stub() {
            transform(_, _, _) >> { double[] points, int count, int dimension ->
                (0..<count).collectMany { conversion.call(points[2 * it], points[2 * it + 1]) } as double[]
            }
        }
        transformers.getTransformer(OgcCrs.CRS84, NATIVE_CRS, true) >> Optional.of(transformer)
    }
}
