/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app

import de.ii.ogcapi.collections.queryables.domain.ImmutableQueryParameterTemplateQueryable
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter
import de.ii.ogcapi.foundation.domain.SchemaValidator
import de.ii.ogcapi.mcp.domain.ImmutableMcpConfiguration
import de.ii.ogcapi.mcp.domain.ImmutableMcpTool
import de.ii.ogcapi.mcp.domain.McpConfiguration
import de.ii.ogcapi.mcp.domain.McpTool
import de.ii.xtraplatform.features.domain.SchemaBase
import io.swagger.v3.oas.models.media.ArraySchema
import io.swagger.v3.oas.models.media.IntegerSchema
import io.swagger.v3.oas.models.media.ObjectSchema
import io.swagger.v3.oas.models.media.StringSchema
import spock.lang.Specification

class McpGenericCollectionToolsSpec extends Specification {

    static final SchemaValidator ACCEPT_ALL = { schema, value -> Optional.empty() } as SchemaValidator

    static final McpConfiguration GENERIC = new ImmutableMcpConfiguration.Builder()
            .apiDescriptionInTools(false)
            .collectionTools(McpConfiguration.CollectionTools.GENERIC)
            .build()

    static final Set<String> WITH_GEOMETRY = ['building', 'road'] as Set

    static OgcApiDataV2 apiData() {
        new ImmutableOgcApiDataV2.Builder()
                .id('places')
                .serviceType('OGC_API')
                .label('Places')
                .putCollections('building', new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                        .id('building')
                        .label('Buildings')
                        .description('A building is a structure with a roof. It has an address.')
                        .build())
                .putCollections('road', new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                        .id('road')
                        .label('Roads')
                        .build())
                .build()
    }

    // the default of exclude-properties includes the geometry if it differs from the default of the
    // query parameter
    McpTool collectionTool(String collectionId, List<String> properties, List<String> excluded, List<String> parameterDefault = excluded) {
        OgcApiQueryParameter excludeProperties = Stub(OgcApiQueryParameter)
        excludeProperties.getName() >> McpToolUtils.EXCLUDE_PROPERTIES
        excludeProperties.getSchema(_ as OgcApiDataV2, collectionId) >> new ArraySchema().items(new StringSchema())._default(parameterDefault)
        def queryable = new ImmutableQueryParameterTemplateQueryable.Builder()
                .apiId('places')
                .collectionId(collectionId)
                .name('status')
                .baseDescription("Filter the collection by property 'status'.")
                .schema(new StringSchema())
                .schemaValidator(ACCEPT_ALL)
                .type(SchemaBase.Type.STRING)
                .build()
        def inputSchema = new ObjectSchema()
        inputSchema.addProperty('limit', new IntegerSchema().maximum(1000).description('The maximum number.'))
        inputSchema.addProperty('properties', new ArraySchema().items(new StringSchema()._enum(properties)))
        inputSchema.addProperty(McpToolUtils.EXCLUDE_PROPERTIES, new ArraySchema().items(new StringSchema())._default(excluded))
        inputSchema.addProperty('status', new StringSchema()._enum(['active', 'demolished']).description('The status.'))
        new ImmutableMcpTool.Builder()
                .id(McpToolsCollections.PREFIX + collectionId)
                .name(collectionId)
                .description(collectionId)
                .inputSchema(inputSchema)
                .outputSchema(new ObjectSchema())
                .queryParameters([queryable, excludeProperties])
                .build()
    }

    Map<String, McpTool> collectionTools() {
        def tools = new LinkedHashMap<String, McpTool>()
        tools.put('building', collectionTool('building', ['name', 'geometry'], ['geometry']))
        tools.put('road', collectionTool('road', ['name', 'width', 'geometry'], []))
        return tools
    }

    def 'the query tool says in which collections the result has no geometry by default'() {
        given:
        def tools = new LinkedHashMap<String, McpTool>()
        tools.put('building', collectionTool('building', ['name', 'geometry'], ['geometry'], []))
        tools.put('road', collectionTool('road', ['name', 'geometry'], road, []))

        when:
        def hint = McpGenericCollectionTools.geometryHint(apiData(), tools, withGeometry as Set)

        then:
        hint.get().startsWith(start)
        hint.get().endsWith('name it in properties or give an empty exclude-properties.')

        where:
        road         | withGeometry         | start
        ['geometry'] | ['building', 'road'] | 'By default, the result has no geometry, it is needed'
        []           | ['building', 'road'] | 'By default, the result has no geometry in the collections building, it is needed'
        []           | ['building']         | 'By default, the result has no geometry, it is needed'
    }

    def 'without the option, the query tool has no note on the geometry'() {
        expect:
        McpGenericCollectionTools.geometryHint(apiData(), collectionTools(), WITH_GEOMETRY).isEmpty()
        !McpGenericCollectionTools.tools(apiData(), GENERIC, collectionTools(), WITH_GEOMETRY)[0].description.contains('no geometry')
    }

    def 'two tools for all collections, the collection is a required argument'() {
        when:
        def tools = McpGenericCollectionTools.tools(apiData(), GENERIC, collectionTools(), WITH_GEOMETRY)

        then:
        tools*.id == ['collection_query', 'collection_describe']
        tools.every { it.inputSchema.properties.collection.enum == ['building', 'road'] }
        tools.every { it.inputSchema.required == ['collection'] }
    }

    def 'the query tool lists the collections and accepts the queryables as arguments of their own'() {
        when:
        def query = McpGenericCollectionTools.tools(apiData(), GENERIC, collectionTools(), WITH_GEOMETRY)[0]

        then:
        query.inputSchema.properties.keySet() == ['collection', 'limit', 'properties', 'exclude-properties'] as Set
        query.inputSchema.additionalProperties == true
        query.description.contains('- building (Buildings): A building is a structure with a roof.')
        !query.description.contains('It has an address.')
        query.description.contains('- road (Roads)')
        query.description.contains(McpGenericCollectionTools.DESCRIBE)
    }

    def 'an argument that is the same in all collections keeps its schema, the others lose the collection-specific values'() {
        when:
        def arguments = McpGenericCollectionTools.tools(apiData(), GENERIC, collectionTools(), WITH_GEOMETRY)[0].inputSchema.properties

        then:
        arguments.limit.maximum == 1000
        arguments.limit.description == 'The maximum number.'
        arguments.get('properties').items.enum == null
        arguments.get('properties').description.endsWith('depend on the collection.')
        arguments.'exclude-properties'.default == null
    }

    def 'without collections there are no tools'() {
        expect:
        McpGenericCollectionTools.tools(apiData(), GENERIC, [:], [] as Set).isEmpty()
    }

    def 'a call names a collection with a tool'() {
        when:
        McpGenericCollectionTools.collectionTool(collectionTools(), collection)

        then:
        def e = thrown(IllegalArgumentException)
        e.message.contains(message)
        e.message.contains('The collections are: building, road.')

        where:
        collection | message
        null       | "The argument 'collection' is required."
        'river'    | "Unknown collection 'river'."
    }

    def 'the collection is not passed on as a query parameter'() {
        expect:
        McpGenericCollectionTools.withoutCollection([collection: 'road', limit: 5]) == [limit: 5]
    }

    def 'the description of a collection has the queryables, the properties and the default exclusions'() {
        given:
        OgcApi api = Stub(OgcApi)
        api.getData() >> apiData()

        when:
        def result = McpGenericCollectionTools.describe(
                api, GENERIC, 'building', collectionTools().building, { schema -> [type: schema.type, enum: schema.enum] })

        then:
        result.collection == 'building'
        result.title == 'Buildings'
        result.description == 'A building is a structure with a roof. It has an address.'
        result.queryables == [status: [type: 'string', enum: ['active', 'demolished']]]
        result.get('properties') == ['name', 'geometry']
        result.excludedByDefault == ['geometry']
        !result.containsKey('spatialExtent')
    }

    def 'the summary of a collection is its first sentence'() {
        expect:
        McpGenericCollectionTools.firstSentence(text) == sentence

        where:
        text                                    | sentence
        'One sentence. Another one.'            | 'One sentence.'
        'Only one sentence without a full stop' | 'Only one sentence without a full stop'
    }
}
