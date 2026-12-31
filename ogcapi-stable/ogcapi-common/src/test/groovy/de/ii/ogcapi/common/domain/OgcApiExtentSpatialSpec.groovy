/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.common.domain

import de.ii.xtraplatform.crs.domain.BoundingBox
import de.ii.xtraplatform.crs.domain.OgcCrs
import spock.lang.Specification

class OgcApiExtentSpatialSpec extends Specification {

    static final BoundingBox OVERALL = BoundingBox.of(5, 49, 10, 52, OgcCrs.CRS84)
    static final BoundingBox WEST = BoundingBox.of(5, 49, 6, 50, OgcCrs.CRS84)
    static final BoundingBox EAST = BoundingBox.of(9, 51, 10, 52, OgcCrs.CRS84)

    def "clusters follow the overall bounding box, if there is more than one"() {
        expect:
        OgcApiExtentSpatial.withClusters(Optional.ofNullable(overall), clusters) == bboxes

        where:
        overall | clusters     || bboxes
        OVERALL | [WEST, EAST] || [OVERALL, WEST, EAST]
        OVERALL | [WEST]       || [OVERALL]
        OVERALL | []           || [OVERALL]
        null    | [WEST, EAST] || []
    }
}
