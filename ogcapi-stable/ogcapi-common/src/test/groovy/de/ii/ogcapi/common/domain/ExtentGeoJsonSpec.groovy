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
import groovy.json.JsonSlurper
import spock.lang.Specification

class ExtentGeoJsonSpec extends Specification {

    static BoundingBox box(double xmin, double ymin, double xmax, double ymax) {
        BoundingBox.of(xmin, ymin, xmax, ymax, OgcCrs.CRS84)
    }

    def "the overall extent is an outline, clusters are areas or points"() {
        when:
        def geojson = new JsonSlurper().parseText(ExtentGeoJson.of([box(5, 49, 10, 52), box(5, 49, 6, 50), box(10, 52, 10, 52)]))

        then:
        geojson.type == "FeatureCollection"
        geojson.features*.type.unique() == ["Feature"]
        geojson.features*.geometry*.type == ["LineString", "Polygon", "Point"]
        geojson.features[0].geometry.coordinates == [[5, 49], [10, 49], [10, 52], [5, 52], [5, 49]]
        geojson.features[1].geometry.coordinates == [[[5, 49], [6, 49], [6, 50], [5, 50], [5, 49]]]
        geojson.features[2].geometry.coordinates == [10, 52]
    }
}
