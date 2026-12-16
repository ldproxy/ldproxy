/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.core.domain

import de.ii.xtraplatform.jsonschema.domain.ImmutableJsonSchemaArray
import de.ii.xtraplatform.jsonschema.domain.ImmutableJsonSchemaString
import spock.lang.Specification

class SchemaPropertySpec extends Specification {

    static listOf(String pattern, Object defaultValue = null) {
        def builder = new ImmutableJsonSchemaArray.Builder()
                .items(new ImmutableJsonSchemaString.Builder().pattern(pattern).build())
        if (defaultValue != null) {
            builder.default_(defaultValue)
        }
        return builder.build()
    }

    def 'an empty array as default is a default, so the form field is optional'() {

        when:
        def property = SchemaProperty.of("fluren", listOf('^06[0-9]{7}$', []), SchemaType.STORED_QUERY_PARAMETER)

        then:
        property.hasDefault()
        property.getDefaultValues().isEmpty()
        property.getFormValue() == ""
    }

    def 'without a default the form field is required'() {

        when:
        def property = SchemaProperty.of("fluren", listOf('^06[0-9]{7}$'), SchemaType.STORED_QUERY_PARAMETER)

        then:
        !property.hasDefault()
    }

    def 'the form field of an array takes a comma-separated list of items that match the item pattern'() {

        when:
        def property = SchemaProperty.of("fluren", listOf('^06[0-9]{7}$', ["060024001", "060024002"]),
                SchemaType.STORED_QUERY_PARAMETER)
        def pattern = ~('^(?:' + property.getFormPattern().get() + ')$')

        then:
        property.getFormPattern().get() == '(?:06[0-9]{7})(?:\\s*,\\s*(?:06[0-9]{7}))*'
        property.getFormValue() == "060024001,060024002"
        "060024001" ==~ pattern
        "060024001,060024002" ==~ pattern
        "060024001, 060024002" ==~ pattern
        !("060024001,0600" ==~ pattern)
        !("" ==~ pattern)
    }

    def 'an item pattern that is not anchored at both ends is not repeated'() {

        when:
        def property = SchemaProperty.of("names", listOf('[a-z]+'), SchemaType.STORED_QUERY_PARAMETER)

        then:
        property.getFormPattern().isEmpty()
    }

    def 'an object as default is shown as JSON, which a parameter value accepts'() {

        given:
        def schema = new ImmutableJsonSchemaString.Builder()
                .format("geometry-any")
                .default_([type: "GeometryCollection", geometries: []])
                .build()

        when:
        def property = SchemaProperty.of("gebiet", schema, SchemaType.STORED_QUERY_PARAMETER)

        then:
        property.hasDefault()
        property.getDefaultValue().get() == '{"type":"GeometryCollection","geometries":[]}'
        property.getFormValue() == '{"type":"GeometryCollection","geometries":[]}'
    }

    def 'a scalar default stays as it is'() {

        given:
        def schema = new ImmutableJsonSchemaString.Builder().default_("innerhalb").build()

        when:
        def property = SchemaProperty.of("geometrieoperation", schema, SchemaType.STORED_QUERY_PARAMETER)

        then:
        property.getDefaultValue().get() == "innerhalb"
        property.getFormPattern().isEmpty()
    }
}
