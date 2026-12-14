/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.geometry.simplification.app

import spock.lang.Specification

class ZoomLevelPrecisionSpec extends Specification {

    static final double METRES_PER_DEGREE = Math.PI / 180 * 6_378_137

    def 'a pixel is 0.28 mm at the scale of the zoom level'() {
        expect:
        Math.abs(QueryParameterZoomLevelFeatures.pixelSize(level) - metres) < 0.01

        where:
        level || metres
        0     || 156_543.03
        12    || 38.22
        18    || 0.60
    }

    def 'the default tolerance is 7/8 of a pixel'() {
        expect:
        Math.abs(QueryParameterZoomLevelFeatures.defaultTolerance(level) - metres) < 0.01

        where:
        level || metres
        0     || 136_975.15
        12    || 33.44
        18    || 0.52
    }

    def 'the decimal places of a zoom level keep the rounding within a quarter pixel'() {
        given:
        def pixel = QueryParameterZoomLevelFeatures.pixelSize(level)

        when:
        def precision = QueryParameterZoomLevelFeatures.precision(pixel / 4)

        then:
        precision == [degree: degree, metre: metre]
        degree == 0 || 0.5 * Math.sqrt(2) * Math.pow(10, -degree) * METRES_PER_DEGREE <= pixel / 4
        metre == 0 || 0.5 * Math.sqrt(2) * Math.pow(10, -metre) <= pixel / 4

        where:
        level || degree | metre
        8     || 3      | 0
        12    || 4      | 0
        13    || 5      | 0
        15    || 5      | 0
        16    || 6      | 1
        18    || 6      | 1
    }

    def 'simplification and rounding together stay within one pixel'() {
        given:
        def pixel = QueryParameterZoomLevelFeatures.pixelSize(level)
        def precision = QueryParameterZoomLevelFeatures.precision(pixel / 4)
        def units = [METRES_PER_DEGREE, METRES_PER_DEGREE]
        def decimals = [precision.degree, precision.degree]

        when:
        def rounding = QueryParameterZoomLevelFeatures.roundingError(decimals, units)
        def tolerance = Math.min(QueryParameterZoomLevelFeatures.defaultTolerance(level), pixel - rounding)

        then:
        rounding <= pixel / 4
        tolerance + rounding <= pixel
        tolerance >= 0.75 * pixel

        where:
        level << (0..24)
    }

    def 'the rounding error combines both horizontal axes and ignores unrounded axes'() {
        expect:
        Math.abs(QueryParameterZoomLevelFeatures.roundingError(precision, units) - metres) < 1e-6

        where:
        precision | units                                  || metres
        [0, 0]    | [1.0d, 1.0d]                           || 0.0
        [1, 1]    | [1.0d, 1.0d]                           || 0.05 * Math.sqrt(2)
        [1, 0]    | [1.0d, 1.0d]                           || 0.05
        [2, 2, 1] | [1.0d, 1.0d, 1.0d]                     || 0.005 * Math.sqrt(2)
        [1, 1]    | [0.3048d, 0.3048d]                     || 0.05 * 0.3048 * Math.sqrt(2)
        [4, 4]    | [METRES_PER_DEGREE, METRES_PER_DEGREE] || 0.00005 * Math.sqrt(2) * METRES_PER_DEGREE
    }

    def 'per axis the smaller number of decimal places applies, 0 means no rounding'() {
        expect:
        QueryParameterZoomLevelFeatures.coarser(precision, configured) == result

        where:
        precision | configured || result
        [0, 0, 0] | [8, 8, 3]  || [8, 8, 3]
        [4, 4, 0] | [8, 8, 3]  || [4, 4, 3]
        [4, 4, 4] | [3, 3, 3]  || [3, 3, 3]
        [5, 5, 5] | [0, 0, 0]  || [5, 5, 5]
        [4, 4]    | [8, 8, 3]  || [4, 4, 3]
    }

    def 'the option is off by default'() {
        expect:
        !new ImmutableGeometrySimplificationConfiguration.Builder().build().usesZoomLevelPrecision()
        new ImmutableGeometrySimplificationConfiguration.Builder().zoomLevelPrecision(true).build().usesZoomLevelPrecision()
    }
}
