/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app

import de.ii.ogcapi.collections.queryables.domain.ImmutableQueryParameterTemplateQueryable
import de.ii.ogcapi.collections.queryables.domain.QueryParameterTemplateQueryable
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter
import de.ii.ogcapi.foundation.domain.SchemaValidator
import de.ii.xtraplatform.features.domain.SchemaBase
import io.swagger.v3.core.util.Json
import io.swagger.v3.oas.models.media.ArraySchema
import io.swagger.v3.oas.models.media.NumberSchema
import io.swagger.v3.oas.models.media.Schema
import io.swagger.v3.oas.models.media.StringSchema
import spock.lang.Specification

class McpToolArgumentsSpec extends Specification {

    static final SchemaValidator ACCEPT_ALL = { schema, value -> Optional.empty() } as SchemaValidator

    OgcApiQueryParameter parameter(String name, String description) {
        OgcApiQueryParameter param = Stub(OgcApiQueryParameter)
        param.getName() >> name
        param.getDescription() >> description
        return param
    }

    def 'a standard argument has the short description and the schema of the parameter is not changed'() {
        given:
        def schema = new StringSchema().pattern("^[0-9]+\$")
        schema.setDescription("the description in the API definition")

        when:
        def argument = McpToolUtils.argumentSchema(parameter("datetime", "a long description"), schema, [])

        then:
        argument.description.startsWith("Only objects whose time intersects")
        argument.pattern == null
        schema.pattern == "^[0-9]+\$"
        schema.description == "the description in the API definition"
    }

    def 'the crs argument keeps the coordinate reference systems of the parameter, but not the default the description states'() {
        given:
        def schema = new StringSchema().format("uri")._enum([
                "http://www.opengis.net/def/crs/OGC/1.3/CRS84",
                "http://www.opengis.net/def/crs/EPSG/0/28992"])._default("http://www.opengis.net/def/crs/OGC/1.3/CRS84")

        when:
        def argument = McpToolUtils.argumentSchema(parameter("crs", "a long description"), schema, [])

        then:
        argument.description.startsWith("The CRS of the coordinates in the result")
        argument.enum == ["http://www.opengis.net/def/crs/OGC/1.3/CRS84", "http://www.opengis.net/def/crs/EPSG/0/28992"]
        argument.default == null
        !Json.mapper().writeValueAsString(argument).contains('"default"')
        schema.default == "http://www.opengis.net/def/crs/OGC/1.3/CRS84"
    }

    def 'the exclude-properties argument keeps its default, but not the property names that properties already lists'() {
        given:
        def schema = new ArraySchema().items(new StringSchema()._enum(["name", "height"]))
        schema.setDefault(["height"])

        when:
        def argument = McpToolUtils.argumentSchema(parameter("exclude-properties", "a long description"), schema, [])
        def properties = McpToolUtils.argumentSchema(parameter("properties", "a long description"), schema, [])

        then:
        argument.description.contains("named as in properties")
        argument.items.enum == null
        argument.default == ["height"]
        properties.items.enum == ["name", "height"]
        schema.items.enum == ["name", "height"]
    }

    def 'the offset argument has the short description and the paging hint'() {
        when:
        def argument = McpToolUtils.argumentSchema(
                parameter("offset", "The optional offset parameter identifies the index of the first feature"),
                new Schema<Integer>().type("integer"), [])

        then:
        argument.description == "The index of the first object in the result. " + McpToolUtils.PAGING_HINT
    }

    def 'the filter argument names the queryables that are only available in the filter'() {
        when:
        def argument = McpToolUtils.argumentSchema(
                parameter("filter", "a long description"), new StringSchema(), filterOnly)

        then:
        argument.description.startsWith("CQL2 text over the queryables")
        argument.description.contains("Queryables that are only available here") == !filterOnly.isEmpty()
        filterOnly.every { argument.description.contains(it) }

        where:
        filterOnly << [[], ["eindRegistratie", "buurtnaam"]]
    }

    def 'a queryable argument without a property description has the description without the note on wildcards'() {
        given:
        QueryParameterTemplateQueryable queryable = new ImmutableQueryParameterTemplateQueryable.Builder()
                .apiId("api")
                .collectionId("collection")
                .name("naam")
                .baseDescription("Filter the collection by property 'naam'.")
                .schema(new StringSchema())
                .schemaValidator(ACCEPT_ALL)
                .type(SchemaBase.Type.STRING)
                .build()

        when:
        def argument = McpToolUtils.argumentSchema(queryable, queryable.getSchema(null), [])

        then:
        queryable.description.contains(QueryParameterTemplateQueryable.WILDCARD_NOTE)
        argument.description == "Filter the collection by property 'naam'."
    }

    def 'a queryable argument has the description of the property'() {
        given:
        def schema = new StringSchema().title("name")
        schema.setDescription("The name of the street.")
        QueryParameterTemplateQueryable queryable = new ImmutableQueryParameterTemplateQueryable.Builder()
                .apiId("api")
                .collectionId("collection")
                .name("naam")
                .baseDescription("Filter the collection by property 'naam' (name): The name of the street.")
                .schema(schema)
                .schemaValidator(ACCEPT_ALL)
                .type(SchemaBase.Type.STRING)
                .build()

        when:
        def argument = McpToolUtils.argumentSchema(queryable, queryable.getSchema(null), [])

        then:
        argument.description == "The name of the street."
        argument.title == "name"
    }

    def 'if the geometry is only returned on request, exclude-properties also leaves out the geometry by default'() {
        given:
        def schema = new ArraySchema().items(new StringSchema()._enum(["name", "height", "geometry"]))
        schema.setDefault(["height"])
        def argument = McpToolUtils.argumentSchema(parameter("exclude-properties", "a long description"), schema, [])

        when: 'the second geometry is not a property that the parameter can exclude'
        McpToolUtils.withGeometryExcluded(argument, schema, ["geometry", "position"])

        then:
        argument.default == ["height", "geometry"]
        argument.description.endsWith("The default includes the geometry (geometry), which is needed only for maps and spatial calculations.")
        schema.default == ["height"]
    }

    def 'without geometry properties, the default of exclude-properties is not changed'() {
        given:
        def schema = new ArraySchema().items(new StringSchema()._enum(["name", "height"]))
        def argument = McpToolUtils.argumentSchema(parameter("exclude-properties", "a long description"), schema, [])
        def description = argument.description

        when:
        McpToolUtils.withGeometryExcluded(argument, schema, [])

        then:
        argument.default == null
        argument.description == description
    }

    def 'the alternatives of an array argument are not turned into objects'() {
        given: 'a schema like the one of bbox'
        def schema = new ArraySchema()
                .items(new NumberSchema().format("double"))
                .oneOf([new Schema<>().minItems(4).maxItems(4), new Schema<>().minItems(6).maxItems(6)])

        when:
        def argument = McpToolUtils.argumentSchema(parameter("bbox", "a long description"), schema, [])
        def json = Json.mapper().convertValue(argument, Map)

        then:
        json.type == "array"
        json.oneOf.every { it.type == null }
        json.oneOf*.minItems == [4, 6]
    }

    def 'another argument keeps the description of the parameter'() {
        when:
        def argument = McpToolUtils.argumentSchema(parameter("zoom-level", "the zoom level"), new StringSchema(), [])

        then:
        argument.description == "the zoom level"
    }
}
