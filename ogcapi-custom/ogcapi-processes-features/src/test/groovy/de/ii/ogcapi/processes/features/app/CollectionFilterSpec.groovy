/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.processes.features.app

import de.ii.xtraplatform.cql.app.CqlImpl
import de.ii.xtraplatform.cql.domain.Cql
import spock.lang.Shared
import spock.lang.Specification

class CollectionFilterSpec extends Specification {

    @Shared
    Cql cql = new CqlImpl()

    // wegdeel has bgtFunctie and bgtFysiekVoorkomen, waterdeel has bgtType; both have objecttype as a constant
    static final List<String> WEGDEEL = ["bgtFunctie", "bgtFysiekVoorkomen", "buurtcode"]
    static final List<String> WATERDEEL = ["bgtType", "buurtcode"]

    String reduce(String filter, List<String> properties, Map<String, String> constants = [:]) {
        def reduced = CollectionFilter.of(cql, cql.read(filter, Cql.Format.TEXT), properties, constants)
        return CollectionFilter.isFalse(reduced) ? "FALSE" : CollectionFilter.isTrue(reduced) ? "TRUE" : cql.write(reduced, Cql.Format.TEXT)
    }

    def "a filter on the properties of the collection is kept"() {
        expect:
        reduce("bgtFunctie = 'fietspad' AND buurtcode = 'BU03070100'", WEGDEEL) == "bgtFunctie = 'fietspad' AND buurtcode = 'BU03070100'"
    }

    def "a comparison with a property that the collection does not have selects nothing"() {
        expect:
        reduce("bgtFunctie = 'fietspad'", WATERDEEL) == "FALSE"
        reduce("bgtFunctie = 'fietspad' AND buurtcode = 'BU03070100'", WATERDEEL) == "FALSE"
    }

    def "in a disjunction only the operands on properties of the collection remain"() {
        expect:
        reduce("bgtFysiekVoorkomen = 'gesloten verharding' OR bgtType = 'waterloop'", WEGDEEL) == "bgtFysiekVoorkomen = 'gesloten verharding'"
        reduce("bgtFysiekVoorkomen = 'gesloten verharding' OR bgtType = 'waterloop'", WATERDEEL) == "bgtType = 'waterloop'"
    }

    def "a negated comparison with a missing property selects nothing, as in SQL"() {
        expect:
        reduce("NOT (bgtFunctie = 'fietspad')", WATERDEEL) == "FALSE"
    }

    def "a missing property is null"() {
        expect:
        reduce("bgtFunctie IS NULL", WATERDEEL) == "TRUE"
        reduce("bgtFunctie IS NULL AND buurtcode = 'BU03070100'", WATERDEEL) == "buurtcode = 'BU03070100'"
    }

    def "a condition on a property with a constant value is decided"() {
        expect:
        reduce("objecttype = 'wegdeel'", WEGDEEL, [objecttype: "wegdeel"]) == "TRUE"
        reduce("objecttype = 'wegdeel'", WATERDEEL, [objecttype: "waterdeel"]) == "FALSE"
        reduce("objecttype IN ('wegdeel', 'waterdeel') AND buurtcode = 'BU03070100'", WATERDEEL, [objecttype: "waterdeel"]) == "buurtcode = 'BU03070100'"
        reduce("objecttype <> 'wegdeel'", WEGDEEL, [objecttype: "wegdeel"]) == "FALSE"
        reduce("NOT (objecttype IN ('pand'))", WEGDEEL, [objecttype: "wegdeel"]) == "TRUE"
    }

    def "the parameters that every collection rejects are errors, the others are not"() {
        when:
        def errors = FeatureSelection.selectionErrors(
                3,
                [bgtFysiekVoorkomen: 3, bgtFunctie: 2, gebied: 3],
                [bgtFysiekVoorkomen: ["value not in the enumeration of wegdeel", "value not in the enumeration of begroeidterreindeel"] as Set],
                ["bbox", "filter"])

        then:
        errors == [
                "The following parameters are rejected by all collections: gebied. Valid parameters are: bbox, filter.",
                "No collection accepts the parameter 'bgtFysiekVoorkomen' with this value. value not in the enumeration of wegdeel value not in the enumeration of begroeidterreindeel"
        ]
    }

    def "with one collection the errors read as for a request of its features"() {
        when:
        def errors = FeatureSelection.selectionErrors(
                1,
                [pandStatus: 1, objecttype: 1],
                [objecttype: ["In collection 'wegdeel', objecttype is 'wegdeel'."] as Set],
                ["bbox", "status"])

        then:
        errors == [
                "The following parameters are rejected: pandStatus. Valid parameters are: bbox, status.",
                "In collection 'wegdeel', objecttype is 'wegdeel'."
        ]
    }
}
