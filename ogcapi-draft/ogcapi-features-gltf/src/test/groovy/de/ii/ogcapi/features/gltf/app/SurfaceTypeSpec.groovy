/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app

import spock.lang.Specification

class SurfaceTypeSpec extends Specification {

    def "surface type '#type' is encoded as #code"() {
        expect:
        SurfaceType.of(Optional.ofNullable(type)).getCode() == (byte) code

        where:
        type                    || code
        "roof"                  || 0
        "RoofSurface"           || 0
        "outer ceiling"         || 4
        "outerceiling"          || 4
        "OuterCeilingSurface"   || 4
        "OuterFloorSurface"     || 5
        "OuterBuildingCeilingSurface" || 4
        "BuildingWallSurface"   || 2
        "InteriorWallSurface"   || 8
        "Window"                || 6
        "something else"        || 255
        null                    || 255
    }

    def "the codes and labels are part of the tiles and used in styles, they must not change"() {
        expect:
        SurfaceType.values().collectEntries { [it.getLabel(), it.getCode() & 0xff] } == [
                "roof"         : 0,
                "ground"       : 1,
                "wall"         : 2,
                "closure"      : 3,
                "outer ceiling": 4,
                "outer floor"  : 5,
                "window"       : 6,
                "door"         : 7,
                "interior wall": 8,
                "ceiling"      : 9,
                "floor"        : 10,
                "unknown"      : 255
        ]
    }
}
