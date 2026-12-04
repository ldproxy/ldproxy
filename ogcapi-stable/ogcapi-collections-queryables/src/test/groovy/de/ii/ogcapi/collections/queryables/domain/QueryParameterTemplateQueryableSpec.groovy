/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.collections.queryables.domain

import de.ii.ogcapi.foundation.domain.ExtensionConfiguration
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.ogcapi.foundation.domain.SchemaValidator
import de.ii.ogcapi.foundation.infra.json.SchemaValidatorImpl
import de.ii.xtraplatform.cql.domain.AContains
import de.ii.xtraplatform.cql.domain.ArrayLiteral
import de.ii.xtraplatform.cql.domain.Eq
import de.ii.xtraplatform.cql.domain.ScalarLiteral
import de.ii.xtraplatform.cql.domain.TemporalLiteral
import de.ii.xtraplatform.entities.domain.maptobuilder.BuildableMap
import de.ii.xtraplatform.features.domain.SchemaBase
import io.swagger.v3.core.util.Json
import io.swagger.v3.oas.models.media.ArraySchema
import io.swagger.v3.oas.models.media.IntegerSchema
import io.swagger.v3.oas.models.media.Schema
import io.swagger.v3.oas.models.media.StringSchema
import spock.lang.Specification

import java.time.Instant

class QueryParameterTemplateQueryableSpec extends Specification {

    static final String ID_PATTERN = '^DEXX[A-Za-z0-9]{12}$'


    static final SchemaValidator ACCEPT_ALL = { schema, value -> Optional.empty() } as SchemaValidator

    def queryable(SchemaBase.Type type,
                  Schema<?> schema = new StringSchema(),
                  SchemaBase.Type valueType = null,
                  SchemaValidator validator = ACCEPT_ALL) {
        def builder = new ImmutableQueryParameterTemplateQueryable.Builder()
                .apiId("api")
                .collectionId("collection")
                .name("lzi.end")
                .baseDescription("a queryable")
                .schema(schema)
                .schemaValidator(validator)
                .type(type)
        if (valueType != null) {
            builder.valueType(valueType)
        }
        return builder.build()
    }

    def idQueryable(SchemaValidator validator = ACCEPT_ALL) {
        return queryable(SchemaBase.Type.STRING, new StringSchema().pattern(ID_PATTERN), null, validator)
    }

    def 'invalid temporal value raises a client error, not a CQL parse error'() {
        given:
        def parameter = queryable(SchemaBase.Type.DATETIME)

        when:
        parameter.parse("*", [:], null, Optional.empty())

        then:
        def e = thrown(IllegalArgumentException)
        e.message.contains("lzi.end")
        e.message.contains("*")
    }

    def 'valid temporal value parses to an equality expression'() {
        given:
        def parameter = queryable(SchemaBase.Type.DATETIME)

        when:
        def result = parameter.parse("2026-02-17T17:38:11Z", [:], null, Optional.empty())

        then:
        result instanceof Eq
    }

    def 'invalid numeric value raises a client error'() {
        given:
        def parameter = queryable(SchemaBase.Type.INTEGER)

        when:
        parameter.parse("abc", [:], null, Optional.empty())

        then:
        thrown(IllegalArgumentException)
    }

    def 'a value without a wildcard is validated against the schema of the property'() {
        given:
        def parameter = idQueryable()

        when:
        def schema = parameter.getSchemaForValidation(null, Optional.empty(), ["DEXX123456789012"])

        then:
        schema.pattern == ID_PATTERN
    }

    def 'a value with a wildcard is validated without the constraints of the property'() {
        given:
        def parameter = idQueryable()

        when:
        def schema = parameter.getSchemaForValidation(null, Optional.empty(), ["DEXX1*"])

        then:
        schema.type == "string"
        schema.pattern == null
    }

    def 'the constraints are kept for queryables that do not support wildcards'() {
        given:
        def parameter = queryable(SchemaBase.Type.INTEGER, new IntegerSchema().maximum(100g))

        when:
        def schema = parameter.getSchemaForValidation(null, Optional.empty(), ["1*"])

        then:
        schema.maximum == 100g
    }

    def 'a value with a wildcard for an array queryable is validated as a single pattern'() {
        given:
        def schema = new ArraySchema().items(new StringSchema().pattern(ID_PATTERN))
        def parameter = queryable(SchemaBase.Type.VALUE_ARRAY, schema, SchemaBase.Type.STRING)

        when:
        // the value is one ALIKE pattern, not a list of values, so it must not be split on the comma
        def validationSchema = parameter.getSchemaForValidation(null, Optional.empty(), ["DEXX1*,DEXX2"])

        then:
        validationSchema.type == "string"
    }

    def 'the constraints are kept for arrays that do not have string values'() {
        given:
        def schema = new ArraySchema().items(new IntegerSchema())
        def parameter = queryable(SchemaBase.Type.VALUE_ARRAY, schema, SchemaBase.Type.INTEGER)

        when:
        def validationSchema = parameter.getSchemaForValidation(null, Optional.empty(), ["1*"])

        then:
        validationSchema.type == "array"
    }

    def 'a value with a wildcard is accepted, a value that violates the constraints is rejected'() {
        given:
        def parameter = idQueryable(new SchemaValidatorImpl())

        expect:
        parameter.validate(null, Optional.empty(), [value]).isPresent() == invalid

        where:
        value              || invalid
        "DEXX123456789012" || false
        "DEXX1*"           || false
        "*"                || false
        "DEXX1"            || true
    }

    def 'the published schema of a queryable with constraints accepts a value with a wildcard'() {
        given:
        def parameter = idQueryable()
        def schemaContent = Json.mapper().writeValueAsString(parameter.getSchema(null))

        expect:
        new SchemaValidatorImpl().validate(schemaContent, '"' + value + '"').isPresent() == invalid

        where:
        value              || invalid
        "DEXX123456789012" || false
        "DEXX1*"           || false
        "*"                || false
        "DEXX1"            || true
    }

    def 'the alternatives of the published schema only have the constraints'() {
        given:
        def schema = new StringSchema().pattern(ID_PATTERN)
        schema.setTitle("identifier")
        schema.setDescription("The identifier of the object.")
        def parameter = queryable(SchemaBase.Type.STRING, schema)

        when:
        def published = parameter.getSchema(null)

        then:
        published.title == "identifier"
        published.description == "The identifier of the object."
        published.anyOf*.pattern == [ID_PATTERN, '\\*']
        published.anyOf.every { it.title == null && it.description == null }
        schema.description == "The identifier of the object."
    }

    def 'the published schema is the schema of the property without constraints or wildcards'() {
        given:
        def parameter = queryable(type, schema, valueType)

        expect:
        parameter.getSchema(null).is(schema)

        where:
        type                        | schema                                                          | valueType
        SchemaBase.Type.STRING      | new StringSchema()                                              | null
        SchemaBase.Type.INTEGER     | new IntegerSchema().minimum(1)                                  | null
        SchemaBase.Type.VALUE_ARRAY | new ArraySchema().items(new StringSchema().pattern(ID_PATTERN)) | SchemaBase.Type.STRING
    }

    def 'an empty value of an array queryable is an empty string, not an empty list'() {
        given:
        def parameter = queryable(SchemaBase.Type.VALUE_ARRAY, new StringSchema(), SchemaBase.Type.STRING)

        when:
        def result = parameter.parse("", [:], null, Optional.empty())

        then:
        result instanceof AContains
        ((ArrayLiteral) ((AContains) result).getArgs().get(1)).getValue() == [ScalarLiteral.of("")]
    }

    def 'a timestamp with an offset is converted to UTC'() {
        given:
        def parameter = queryable(SchemaBase.Type.DATETIME)

        when:
        def result = parameter.parse(value, [:], null, Optional.empty())

        then:
        result instanceof Eq
        ((TemporalLiteral) ((Eq) result).getArgs().get(1)).getValue() == Instant.parse(expected)

        where:
        value                           || expected
        "2020-01-01T10:00:00+01:00"     || "2020-01-01T09:00:00Z"
        "2020-01-01T10:00:00.5-08:20"   || "2020-01-01T18:20:00.5Z"
        "2020-01-01T10:00:00Z"          || "2020-01-01T10:00:00Z"
    }

    def 'a value of a temporal array queryable must be a valid date or timestamp'() {
        given:
        def parameter = queryable(SchemaBase.Type.VALUE_ARRAY, new StringSchema(), valueType)

        when:
        parameter.parse(value, [:], null, Optional.empty())

        then:
        def e = thrown(IllegalArgumentException)
        e.message.contains("is not a valid value")

        where:
        valueType                  | value
        SchemaBase.Type.DATE       | ""
        SchemaBase.Type.DATE       | "abc"
        SchemaBase.Type.DATE       | "2020-01-01,2020-13-01"
        SchemaBase.Type.DATETIME   | ""
        SchemaBase.Type.DATETIME   | "2020-01-01"
    }

    def 'the values of a temporal array queryable are normalized'() {
        given:
        def parameter = queryable(SchemaBase.Type.VALUE_ARRAY, new StringSchema(), valueType)

        when:
        def result = parameter.parse(value, [:], null, Optional.empty())

        then:
        ((ArrayLiteral) ((AContains) result).getArgs().get(1)).getValue() == expected.collect { ScalarLiteral.of(it) }

        where:
        valueType                  | value                                              || expected
        SchemaBase.Type.DATE       | "2020-01-01,2021-02-28"                            || ["2020-01-01", "2021-02-28"]
        SchemaBase.Type.DATETIME   | "2020-01-01T10:00:00+01:00,2020-01-01T10:00:00Z"   || ["2020-01-01T09:00:00Z", "2020-01-01T10:00:00Z"]
    }

    def 'the description has the note on wildcards only if the value may contain one'() {
        given:
        def parameter = queryable(type, new StringSchema(), valueType)

        expect:
        parameter.baseDescription == "a queryable"
        parameter.description == expected

        where:
        type                        | valueType              || expected
        SchemaBase.Type.STRING      | null                   || "a queryable " + QueryParameterTemplateQueryable.WILDCARD_NOTE
        SchemaBase.Type.VALUE_ARRAY | SchemaBase.Type.STRING || "a queryable " + QueryParameterTemplateQueryable.WILDCARD_NOTE
        SchemaBase.Type.INTEGER     | null                   || "a queryable"
        SchemaBase.Type.DATETIME    | null                   || "a queryable"
    }

    def statusQueryable(SchemaBase.Type type = SchemaBase.Type.STRING, SchemaBase.Type valueType = null) {
        def builder = new ImmutableQueryParameterTemplateQueryable.Builder()
                .apiId("api")
                .collectionId("pand")
                .name("status")
                .baseDescription("the status")
                .schema(new StringSchema()._enum(["Pand in gebruik", "Verbouwing pand", "Pand gesloopt"]))
                .schemaValidator(new SchemaValidatorImpl())
                .type(type)
        if (valueType != null) {
            builder.valueType(valueType)
        }
        return builder.build()
    }

    def apiData(boolean filter) {
        ExtensionConfiguration extension = Stub(ExtensionConfiguration)
        extension.getBuildingBlock() >> "FILTER"
        extension.getEnabled() >> filter
        FeatureTypeConfigurationOgcApi collection = Stub(FeatureTypeConfigurationOgcApi)
        collection.getMergedExtensions() >> [extension]
        OgcApiDataV2 apiData = Stub(OgcApiDataV2)
        BuildableMap collections = Stub(BuildableMap)
        collections.get("pand") >> collection
        apiData.getCollections() >> collections
        return apiData
    }

    def 'a list of valid values for a single value says how to select several values with a filter'() {
        given:
        def parameter = statusQueryable()

        when:
        def result = parameter.validate(apiData(true), Optional.of("pand"), ["Pand in gebruik,Verbouwing pand"])

        then:
        result.isPresent()
        result.get().startsWith("Parameter value '[Pand in gebruik,Verbouwing pand]' is invalid for parameter 'status'")
        result.get().endsWith(" The parameter takes one value, not a list. For several values use the parameter 'filter', for example: status IN ('Pand in gebruik','Verbouwing pand')")
    }

    def 'for an array queryable the example selects any of the values'() {
        given:
        def parameter = statusQueryable(SchemaBase.Type.VALUE_ARRAY, SchemaBase.Type.STRING)

        when:
        def result = parameter.validate(apiData(true), Optional.of("pand"), ["Pand in gebruik,Verbouwing pand"])

        then:
        result.get().endsWith("for example: A_OVERLAPS(status,('Pand in gebruik','Verbouwing pand'))")
    }

    def 'without filtering the message only says that the parameter takes one value'() {
        given:
        def parameter = statusQueryable()

        when:
        def result = parameter.validate(apiData(false), Optional.of("pand"), ["Pand in gebruik,Verbouwing pand"])

        then:
        result.get().endsWith(" The parameter takes one value, not a list.")
    }

    def 'a list with an invalid value and a single invalid value keep the message of the schema'() {
        given:
        def parameter = statusQueryable()

        when:
        def list = parameter.validate(apiData(true), Optional.of("pand"), ["Pand in gebruik,Bouw gestart"])
        def single = parameter.validate(apiData(true), Optional.of("pand"), ["Bouw gestart"])
        def valid = parameter.validate(apiData(true), Optional.of("pand"), ["Verbouwing pand"])

        then:
        !list.get().contains("takes one value")
        !single.get().contains("takes one value")
        valid.isEmpty()
    }
}
