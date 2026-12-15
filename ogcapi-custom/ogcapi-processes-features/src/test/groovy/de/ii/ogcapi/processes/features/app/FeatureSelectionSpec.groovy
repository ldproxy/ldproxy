/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.processes.features.app

import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter
import de.ii.xtraplatform.cql.app.CqlImpl
import de.ii.xtraplatform.cql.domain.Cql
import spock.lang.Specification

class FeatureSelectionSpec extends Specification {

    static FeatureSelection selection() {
        new FeatureSelection(null, null, null, null, null, null, null, null, null, new CqlImpl())
    }

    def "the filter of an aggregate is combined with the filter of the source"() {
        given:
        def selection = selection()
        def condition = selection.condition("status = 'Pand gesloopt'")

        when:
        def filter = selection.filter(source, Optional.of(condition))

        then:
        new CqlImpl().write(filter.get(), Cql.Format.TEXT) == expected

        where:
        source                                                                                  || expected
        [gemeentecode: "0307"]                                                                  || "status = 'Pand gesloopt'"
        [gemeentecode: "0307", filter: "bouwjaar > 2000"]                                       || "bouwjaar > 2000 AND status = 'Pand gesloopt'"
        [FILTER: '{"op":"<","args":[{"property":"bouwjaar"},1900]}', "Filter-Lang": "cql2-json"] || "bouwjaar < 1900 AND status = 'Pand gesloopt'"
    }

    def "without a filter of an aggregate the filter of the source stays as it is"() {
        given:
        def selection = selection()

        expect:
        selection.filter([filter: "bouwjaar = 1990"], Optional.empty()) == Optional.of(selection.condition("bouwjaar = 1990"))
        selection.filter([gemeentecode: "0307"], Optional.empty()) == Optional.empty()
    }

    def "the filter of an aggregate is CQL2 text or CQL2 JSON"() {
        given:
        def selection = selection()

        expect:
        selection.condition("status = 'a'") == selection.condition([op: "=", args: [[property: "status"], "a"]])
    }

    def "an invalid filter of an aggregate is rejected"() {
        when:
        selection().condition("status = ")

        then:
        IllegalArgumentException e = thrown()
        e.message.startsWith("The filter is invalid.")
    }

    def "the message on unknown properties of a filter names the queryables meant"() {
        given:
        def selection = selection()

        expect:
        selection.invalidProperties(Optional.of(selection.condition(filter)), ["oorspronkelijkBouwjaar", "status"] as Set) == Optional.ofNullable(message)

        where:
        filter                  || message
        "status = 'x'"          || null
        "bouwjaar > 2000"       || "bouwjaar (did you mean 'oorspronkelijkBouwjaar'?)."
        "hoogte > 10"           || "hoogte. The queryables are: oorspronkelijkBouwjaar, status."
    }

    def "a filter of an aggregate needs a source of the features of collections"() {
        given:
        def selection = selection()

        when:
        selection.select(null, [query: "panden-in-gebied"], Optional.of(selection.condition("status = 'x'")))

        then:
        IllegalArgumentException e = thrown()
        e.message.contains("not of a stored query")
    }

    def "parameter values are written as in a query string, the ignored parameters are dropped, those that shape the returned features are kept"() {
        expect:
        FeatureSelection.parameters([status: "Pand gesloopt", huisnummer: 1, bbox: [5.0, 52.0, 5.1, 52.1], limit: 10, f: "json", crs: "x", "Exclude-Properties": "", properties: ["a", "b"], profile: "rel-as-key-title", leeg: null]) ==
                [status: "Pand gesloopt", huisnummer: "1", bbox: "5.0,52.0,5.1,52.1", "Exclude-Properties": "", properties: "a,b", profile: "rel-as-key-title"]
    }

    def "object values are rejected"() {
        when:
        FeatureSelection.parameters([filter: [op: "="]])

        then:
        IllegalArgumentException e = thrown()
        e.message.contains("filter")
    }

    def "the nearest features are sorted by distance"() {
        given:
        def queue = new PriorityQueue<FeatureNearestProcessor.Nearest>(Comparator.comparingDouble({ FeatureNearestProcessor.Nearest n -> n.distance() }).reversed())
        queue.add(new FeatureNearestProcessor.Nearest("c", "b", 5d))
        queue.add(new FeatureNearestProcessor.Nearest("c", "a", 1d))
        queue.add(new FeatureNearestProcessor.Nearest("c", "c", 5d))

        expect:
        FeatureNearestProcessor.sorted(queue)*.featureId() == ["a", "b", "c"]
    }

    OgcApiQueryParameter parameter(String name) {
        OgcApiQueryParameter param = Stub(OgcApiQueryParameter)
        param.getName() >> name
        param.isInternal() >> false
        param.validate(_, _, _) >> Optional.empty()
        return param
    }

    def "the message on an unknown parameter lists only the parameters that select features"() {
        given:
        def definitions = ["access_token", "bbox", "pretty", "debug", "pipeline-skip", "limit", "status"].collect { parameter(it) }

        when:
        def errors = FeatureSelection.validate(null, Optional.of("pand"), definitions, [pandStatus: "x"])

        then:
        errors == ["The following parameters are rejected: pandStatus. Valid parameters are: bbox, status."]
    }

    def "an access token is rejected in a selection"() {
        given:
        def definitions = ["access_token", "bbox", "status"].collect { parameter(it) }

        when:
        def errors = FeatureSelection.validate(null, Optional.of("pand"), definitions, [access_token: "secret", status: "x"])

        then:
        errors == ["The following parameters are rejected: access_token. Valid parameters are: bbox, status."]
    }

    def "parameters of stored queries in a collection source point to source.query"() {
        given:
        def queries = [
                "adres-op-postcode": ["postcode", "huisnummer"] as Set,
                "panden-in-gebied": ["gebied", "bouwjaarTot", "weglaten"] as Set,
                "verblijfsobjecten-in-gebied": ["gebied", "weglaten"] as Set,
        ]

        when:
        def hint = FeatureSelection.storedQueryHint(["bouwjaarTot", "gebied", "pandStatus"], queries)

        then:
        hint == Optional.of("The parameters bouwjaarTot, gebied are parameters of stored queries, not of collections."
                + " To select the features of a stored query, give its id in 'source.query' instead of 'source.collection'"
                + " and its parameters in 'source.parameters', for example 'source.query': 'panden-in-gebied'.")
    }

    def "a parameter of several stored queries names them in the order of their ids"() {
        when:
        def hint = FeatureSelection.storedQueryHint(["Weglaten"], ["b": ["weglaten"] as Set, "a": ["weglaten"] as Set])

        then:
        hint.get().startsWith("The parameter Weglaten is a parameter of stored queries")
        hint.get().endsWith("for example 'source.query': 'a' or 'b'.")
    }

    def "no message without a parameter of a stored query"() {
        expect:
        FeatureSelection.storedQueryHint(["pandStatus"], ["a": ["gebied"] as Set]) == Optional.empty()
        FeatureSelection.storedQueryHint(["gebied"], [:]) == Optional.empty()
    }

    def "the parameters that only shape or debug a response are dropped"() {
        expect:
        FeatureSelection.parameters([pretty: true, debug: true, "pipeline-skip": "x", status: "y"]) == [status: "y"]
    }
}
