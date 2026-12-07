/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.core.domain

import spock.lang.Specification

class UnknownPropertiesSpec extends Specification {

    static final List<String> PAND = ["identificatie", "oorspronkelijkBouwjaar", "status", "gemeentecode", "wijkcode", "buurtcode"]
    static final List<String> VERBLIJFSOBJECT = ["identificatie", "gebruiksdoel", "oppervlakte", "bouwjaarPand", "statusPand", "maaktDeelUitVan"]

    def "a queryable that contains the unknown name is suggested"() {
        when:
        def message = UnknownProperties.message(["bouwjaar"], PAND)

        then:
        message == "bouwjaar (did you mean 'oorspronkelijkBouwjaar'?)."
    }

    def "a queryable within a small edit distance or with another case is suggested"() {
        expect:
        UnknownProperties.suggestions(property, VERBLIJFSOBJECT) == expected

        where:
        property          | expected
        "bouwjaar"        | ["bouwjaarPand"]
        "Oppervlakte"     | ["oppervlakte"]
        "oppervlakt"      | ["oppervlakte"]
        "gebruikdoel"     | ["gebruiksdoel"]
        "maaktDeelUitvan" | ["maaktDeelUitVan"]
        "status"          | ["statusPand"]
        "xyz"             | []
    }

    def "the closest queryables come first and at most three are suggested"() {
        when:
        def suggestions = UnknownProperties.suggestions("code", ["gemeentecode", "wijkcode", "buurtcode", "postcode", "code2"])

        then:
        suggestions == ["code2", "postcode", "wijkcode"]
    }

    def "short names are matched with an edit distance of one, and by containment from four characters"() {
        expect:
        UnknownProperties.suggestions(property, queryables) == expected

        where:
        property | queryables                     | expected
        "naam"   | ["naam2", "nam", "straatnaam"] | ["naam2", "nam", "straatnaam"]
        "nam"    | ["naam", "straatnaam"]         | ["naam"]
        "ab"     | ["abcd", "xb"]                 | ["xb"]
    }

    def "without a close queryable, the queryables are listed"() {
        when:
        def message = UnknownProperties.message(["bouwjaar", "xyz"], PAND)

        then:
        message == "bouwjaar (did you mean 'oorspronkelijkBouwjaar'?), xyz. The queryables are: buurtcode, gemeentecode, identificatie, oorspronkelijkBouwjaar, status, wijkcode."
    }

    def "with many queryables, only their number is given"() {
        given:
        def queryables = (1..31).collect { "property" + it }

        when:
        def message = UnknownProperties.message(["xyz"], queryables)

        then:
        message == "xyz. There are 31 queryables, see the queryables resource."
    }

    def "without queryables, this is said"() {
        when:
        def message = UnknownProperties.message(["xyz"], [])

        then:
        message == "xyz. There are no queryables."
    }
}
