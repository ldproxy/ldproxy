/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.markdown.app

import de.ii.ogcapi.foundation.domain.I18n
import de.ii.xtraplatform.features.domain.ImmutableFeatureSchema
import de.ii.xtraplatform.features.domain.ImmutableSchemaConstraints
import de.ii.xtraplatform.features.domain.SchemaBase
import de.ii.xtraplatform.geometries.domain.GeometryType
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.Operation
import io.swagger.v3.oas.models.PathItem
import io.swagger.v3.oas.models.Paths
import io.swagger.v3.oas.models.media.ArraySchema
import io.swagger.v3.oas.models.media.IntegerSchema
import io.swagger.v3.oas.models.media.NumberSchema
import io.swagger.v3.oas.models.media.StringSchema
import io.swagger.v3.oas.models.parameters.Parameter
import io.swagger.v3.oas.models.tags.Tag
import spock.lang.Specification

class ApiDefinitionMarkdownSpec extends Specification {

    static final Map<String, String> TEXTS = [
            markdownApiDefinition        : 'API definition',
            markdownApiDefinitionIntro   : 'Summary. Complete definition:',
            markdownOperations           : 'Operations',
            markdownParameters           : 'Parameters',
            markdownNotForCollections    : 'not for the collections',
            markdownForCollections       : 'for the collections',
            markdownCollectionIdParameter: 'The identifier of a collection.',
            markdownValues               : 'Values',
            markdownCodelist             : 'Codelist']

    I18n i18n = Stub(I18n) {
        get(_ as String, _ as Optional<Locale>) >> { String key, Optional<Locale> language -> TEXTS.getOrDefault(key, key) }
    }

    MarkdownWriter writer() {
        return new MarkdownWriter(i18n, Optional.of(Locale.ENGLISH))
    }

    static Parameter query(String name, String description, io.swagger.v3.oas.models.media.Schema schema) {
        return new Parameter().name(name).in('query').description(description).schema(schema)
    }

    static PathItem get(String summary, String tag, List<Parameter> parameters) {
        return new PathItem().get(new Operation().summary(summary).tags([tag]).parameters(parameters))
    }

    def 'the resources of the collections are listed once, parameters name the collections that have them'() {
        given:
        def bbox = query('bbox', 'Only features in the box. More text.', new ArraySchema().items(new NumberSchema()))
        def limit = query('limit', 'The number of features.', new IntegerSchema())
        def code = query('F_CODE', 'Feature type code.', new StringSchema())
        def openApi = new OpenAPI()
                .tags([new Tag().name('Capabilities'), new Tag().name('Data')])
                .components(new Components().parameters([fCommon: query('f', 'The format.', new StringSchema()._enum(['json', 'html']))]))
                .paths(new Paths()
                        .addPathItem('/', get('landing page.', 'Capabilities', [new Parameter().$ref('#/components/parameters/fCommon')]))
                        .addPathItem('/collections/a/items', get("retrieve features in the feature collection 'a'", 'Data', [bbox, limit, query('name', 'Name | of a.', new StringSchema())]))
                        .addPathItem('/collections/b/items', get("retrieve features in the feature collection 'b'", 'Data', [bbox, limit, query('height', 'Height.', new NumberSchema())]))
                        .addPathItem('/collections/c/items', get("retrieve features in the feature collection 'c'", 'Data', [bbox, limit, query('name', 'Name | of a.', new StringSchema()), code]))
                        .addPathItem('/collections/b/items/{featureId}', get("retrieve a feature in the feature collection 'B (Points)'", 'Data', [])))
        def markdown = writer()

        when:
        new ApiDefinitionMarkdown(openApi, [a: 'A', b: 'B (Points)', c: 'C']).write(markdown, 'A', [JSON: 'https://example.com/a/api?f=json'])

        then:
        markdown.toString() == '''# A - API definition

Summary. Complete definition: [JSON](https://example.com/a/api?f=json).

## Capabilities

- `GET /`: landing page. Parameters: `f`

## Data

- `GET /collections/{collectionId}/items`: retrieve features in the feature collection '{collectionId}'. Parameters: `bbox`, `limit`, `name` (not for the collections `b`), `height` (for the collections `b`), `F_CODE` (for the collections `c`)
- `GET /collections/{collectionId}/items/{featureId}` (for the collections `b`): retrieve a feature in the feature collection '{collectionId}'

## Parameters

- `collectionId` (path): The identifier of a collection.
- `bbox` (query, array of number): Only features in the box.
- `f` (query, string): The format. Values: `html`, `json`.
- `F_CODE` (query, string): Feature type code.
- `height` (query, number): Height.
- `limit` (query, integer): The number of features.
- `name` (query, string): Name | of a.
'''
    }

    def 'queryables show their type, first sentence and allowed values'() {
        given:
        def markdown = writer()

        expect:
        QueryablesMarkdown.typeOf(schema) == type
        QueryablesMarkdown.descriptionOf(markdown, schema) == description

        where:
        schema                                                                                                       || type                        | description
        new ImmutableFeatureSchema.Builder().name('a').type(SchemaBase.Type.STRING).description('First. Second.').build() || 'string'                    | 'First.'
        new ImmutableFeatureSchema.Builder().name('b').type(SchemaBase.Type.VALUE_ARRAY).valueType(SchemaBase.Type.INTEGER).label('Numbers').build() || 'array of integer' | 'Numbers'
        new ImmutableFeatureSchema.Builder().name('c').type(SchemaBase.Type.GEOMETRY).geometryType(GeometryType.MULTI_POLYGON).build() || 'geometry (MultiPolygon)' | ''
        new ImmutableFeatureSchema.Builder().name('d').type(SchemaBase.Type.STRING).description('Status')
                .constraints(new ImmutableSchemaConstraints.Builder().enumValues(['active', 'retired']).build()).build() || 'string' | 'Status. Values: `active`, `retired`.'
        new ImmutableFeatureSchema.Builder().name('e').type(SchemaBase.Type.STRING)
                .constraints(new ImmutableSchemaConstraints.Builder().codelist('kinds').build()).build() || 'string' | 'Codelist: `kinds`.'
        new ImmutableFeatureSchema.Builder().name('f').type(SchemaBase.Type.DATETIME).build()                         || 'date-time'                 | ''
    }

    def 'pipes in table cells are escaped'() {
        given:
        def markdown = writer()

        when:
        markdown.table(['Name', 'Description'], [['`a`', 'x | y']])

        then:
        markdown.toString() == '| Name | Description |\n| --- | --- |\n| `a` | x \\| y |\n'
    }
}
