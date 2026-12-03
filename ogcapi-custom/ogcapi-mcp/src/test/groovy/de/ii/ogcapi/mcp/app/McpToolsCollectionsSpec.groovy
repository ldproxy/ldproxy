/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app

import spock.lang.Specification

class McpToolsCollectionsSpec extends Specification {

    def 'a call that selects no properties gets the default of exclude-properties of the tool'() {
        when:
        def arguments = McpToolsCollections.withDefaultExclusions([limit: 10], ["height", "geometry"], ["height"])

        then:
        arguments == [limit: 10, "exclude-properties": ["height", "geometry"]]
    }

    def 'a call that selects the properties itself keeps its selection'() {
        when:
        def arguments = McpToolsCollections.withDefaultExclusions(call, ["height", "geometry"], ["height"])

        then:
        arguments == call

        where:
        call << [
                ["exclude-properties": []],
                ["exclude-properties": ["name"]],
                [properties: ["name", "geometry"]]
        ]
    }

    def 'the default of the query parameter is not passed as an argument'() {
        when:
        def arguments = McpToolsCollections.withDefaultExclusions([limit: 10], argumentDefault, parameterDefault)

        then:
        arguments == [limit: 10]

        where:
        argumentDefault | parameterDefault
        null            | null
        ["height"]      | ["height"]
    }
}
