/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.domain

import de.ii.xtraplatform.crs.domain.BoundingBox
import de.ii.xtraplatform.crs.domain.OgcCrs
import spock.lang.Specification

class ChangingSpatialExtentClustersSpec extends Specification {

    static final BoundingBox WEST = box(0, 0, 10, 10)
    static final BoundingBox EAST = box(300, 0, 320, 10)

    static BoundingBox box(double xmin, double ymin, double xmax, double ymax) {
        BoundingBox.of(xmin / 10, ymin / 10, xmax / 10, ymax / 10, OgcCrs.CRS84)
    }

    static ChangingSpatialExtentClusters clusters(List<BoundingBox> boxes, int max = 3) {
        ChangingSpatialExtentClusters.of(boxes, max)
    }

    def "a delta inside a cluster changes nothing"() {
        expect:
        clusters([WEST, EAST]).updateWith(clusters([box(2, 2, 3, 3)])).isEmpty()
        clusters([WEST, EAST]).updateWith(clusters([EAST])).isEmpty()
    }

    def "a delta between the clusters is a new cluster"() {
        when:
        def updated = clusters([WEST, EAST]).updateWith(clusters([box(150, 5, 151, 6)])).get()

        then:
        updated.value == [WEST, box(150, 5, 151, 6), EAST]
        updated.maxClusters == 3
    }

    def "a delta close to a cluster extends it"() {
        expect:
        clusters([WEST, EAST]).updateWith(clusters([box(15, 5, 16, 6)])).get().value == [box(0, 0, 16, 10), EAST]
    }

    def "the maximum number of clusters is kept"() {
        expect:
        clusters([WEST, EAST], 2).updateWith(clusters([box(50, 0, 51, 10)])).get().value == [box(0, 0, 51, 10), EAST]
    }

    def "the first feature of an empty collection is a cluster"() {
        expect:
        clusters([]).updateWith(clusters([WEST])).get().value == [WEST]
    }

    def "the clusters of several collections are combined"() {
        given:
        def middle = box(150, 5, 151, 6)

        expect: "a collection without clusters is represented by its extent"
        ChangingSpatialExtentClusters.combine([clusters([WEST, EAST]), clusters([box(2, 2, 3, 3)])], [middle]) == [WEST, middle, EAST]

        and: "the largest maximum number applies"
        ChangingSpatialExtentClusters.combine([clusters([WEST, EAST], 2), clusters([middle], 3)], []).size() == 3

        and: "a collection that covers everything leaves a single cluster"
        ChangingSpatialExtentClusters.combine([clusters([WEST, EAST])], [box(0, 0, 320, 10)]) == [box(0, 0, 320, 10)]
    }

    def "there are no combined clusters without a collection with clusters or with an extent that crosses the antimeridian"() {
        expect:
        ChangingSpatialExtentClusters.combine([], [WEST, EAST]) == []
        ChangingSpatialExtentClusters.combine([clusters([WEST, EAST])], [box(1790, 0, -1790, 10)]) == []
    }
}
