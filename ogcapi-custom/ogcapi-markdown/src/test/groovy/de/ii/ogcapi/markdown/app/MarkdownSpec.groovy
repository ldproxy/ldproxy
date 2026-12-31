/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.markdown.app

import de.ii.ogcapi.collections.domain.ImmutableCollections
import de.ii.ogcapi.collections.domain.ImmutableOgcApiCollection
import de.ii.ogcapi.common.domain.ImmutableConformanceDeclaration
import de.ii.ogcapi.common.domain.ImmutableLandingPage
import de.ii.ogcapi.common.domain.ImmutableOgcApiExtent
import de.ii.ogcapi.common.domain.ImmutableOgcApiExtentSpatial
import de.ii.ogcapi.common.domain.ImmutableOgcApiExtentTemporal
import de.ii.ogcapi.common.domain.OgcApiExtent
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders
import de.ii.ogcapi.foundation.domain.ApiMediaType
import de.ii.ogcapi.foundation.domain.ApiRequestContext
import de.ii.ogcapi.foundation.domain.ConformanceClass
import de.ii.ogcapi.foundation.domain.ExtensionRegistry
import de.ii.ogcapi.foundation.domain.I18n
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ImmutableLink
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.Link
import de.ii.ogcapi.foundation.domain.MarkdownSupport
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.xtraplatform.crs.domain.OgcCrs
import spock.lang.Specification

import java.time.Instant

class MarkdownSpec extends Specification {

    static final String API_URI = 'https://example.com/a'

    static final Map<String, String> TEXTS = [
            linksTitle                : 'Links',
            collectionsTitle          : 'Data',
            spatialExtentTitle        : 'Spatial Extent',
            temporalExtentTitle       : 'Temporal Extent',
            itemCountTitle            : 'Number of Features',
            itemTypeTitle             : 'Type of Data',
            licenseTitle              : 'Data license',
            crsTitle                  : 'Reference system',
            storageCrsTitle           : 'Storage CRS',
            markdownStandards         : 'Implements',
            markdownConformanceClasses: 'Conformance classes',
            markdownCollectionId      : 'Identifier',
            markdownUsageTitle        : 'Usage',
            markdownUsageFormats      : 'FORMATS',
            markdownUsageItems        : 'ITEMS',
            markdownUsageQueryables   : 'QUERYABLES',
            markdownUsageFilter       : 'FILTER',
            markdownUsageCrs          : 'CRS',
            markdownUsageSearch       : 'SEARCH']

    I18n i18n = Stub(I18n) {
        get(_ as String, _ as Optional<Locale>) >> { String key, Optional<Locale> language -> TEXTS.getOrDefault(key, key) }
    }

    OgcApiDataV2 apiData = new ImmutableOgcApiDataV2.Builder()
            .id('a')
            .label('A')
            .serviceType('OGC_API')
            .putCollections('buildings', new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                    .id('buildings').label('Buildings').description('<p>All buildings. Updated daily.</p>').build())
            .putCollections('hidden', new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                    .id('hidden').label('Hidden').enabled(false).build())
            .build()

    OgcApi api = Stub(OgcApi) {
        getData() >> apiData
    }

    ApiRequestContext requestContext = Stub(ApiRequestContext) {
        getLanguage() >> Optional.of(Locale.ENGLISH)
        getApiUri() >> API_URI
    }

    static OgcApiExtent extent() {
        return ImmutableOgcApiExtent.builder()
                .spatial(ImmutableOgcApiExtentSpatial.builder()
                        .bbox([[5.1, 52.0, 5.5, 52.25] as double[]] as double[][])
                        .crs(OgcCrs.CRS84_URI)
                        .build())
                .temporal(ImmutableOgcApiExtentTemporal.builder()
                        .interval([[Instant.parse('2020-01-01T00:00:00Z'), null] as Instant[]] as Instant[][])
                        .trs('http://www.opengis.net/def/uom/ISO-8601/0/Gregorian')
                        .build())
                .build()
    }

    static Link link(String rel, String href, String title = null) {
        return new ImmutableLink.Builder().rel(rel).href(href).title(title).build()
    }

    ExtensionRegistry registry(List<String> conformanceClasses) {
        def conformance = Stub(ConformanceClass)
        conformance.isEnabledForApi(_ as OgcApiDataV2) >> true
        conformance.getConformanceClassUris(_ as OgcApiDataV2) >> conformanceClasses
        def registry = Stub(ExtensionRegistry)
        registry.getExtensionsForType(ConformanceClass) >> [conformance]
        return registry
    }

    def 'links escape brackets in the text and encode spaces and parentheses in the URL'() {
        expect:
        MarkdownSupport.link('A [b] c', 'https://x.org/a b(c)') == '[A \\[b\\] c](https://x.org/a%20b%28c%29)'
        MarkdownSupport.link(link('data', 'https://x.org/d')) == '[data](https://x.org/d)'
        MarkdownSupport.coordinate(5.123456789d) == '5.123457'
        MarkdownSupport.coordinate(52.0d) == '52'
    }

    def 'the landing page lists metadata, links, collections and usage hints'() {
        given:
        def format = new LandingPageFormatMarkdown(i18n, registry([
                'http://www.opengis.net/spec/ogcapi-features-1/1.0/conf/core',
                'http://www.opengis.net/spec/ogcapi-features-3/1.0/conf/filter']))
        def landingPage = new ImmutableLandingPage.Builder()
                .title('A')
                .description('About <b>A</b>.')
                .addLinks(link('self', "${API_URI}?f=md", 'This document'),
                        link('alternate', "${API_URI}?f=json", 'This document as JSON'),
                        link('data', "${API_URI}/collections", 'Access the data'),
                        link('http://www.opengis.net/def/rel/ogc/1.0/data', "${API_URI}/collections", 'Access the data'),
                        link('search', "${API_URI}/search", 'Stored queries'))
                .putExtensions('extent', extent())
                .putExtensions('itemCount', 42L)
                .putExtensions('license', 'CC-BY-4.0')
                .build()

        when:
        String markdown = format.getEntity(landingPage, api, requestContext)

        then:
        markdown == '''# A

About A.

Implements: OGC API - Features (Parts 1, 3).

- Data license: CC-BY-4.0
- Spatial Extent: 5.1, 52, 5.5, 52.25 (WGS 84 longitude/latitude)
- Temporal Extent: 2020-01-01T00:00:00Z/..
- Number of Features: 42

## Links

- [Access the data](https://example.com/a/collections)
- [Stored queries](https://example.com/a/search)

## Data

- [Buildings](https://example.com/a/collections/buildings): All buildings.

## Usage

- FORMATS
- ITEMS
- QUERYABLES FILTER
- SEARCH
'''
        format.getMediaType() == ApiMediaType.MARKDOWN_MEDIA_TYPE
        format.getMediaType().type().toString() == 'text/markdown;charset=utf-8'
        format.getMediaType().parameter() == 'md'
    }

    def 'links to Markdown are labeled "Markdown" in HTML'() {
        expect:
        new ImmutableLink.Builder().rel('alternate').href("${API_URI}?f=md").type('text/markdown;charset=utf-8').build().getTypeLabel() == 'Markdown'
        new ImmutableLink.Builder().rel('alternate').href("${API_URI}?f=md").mediaType(ApiMediaType.MARKDOWN_MEDIA_TYPE).build().getTypeLabel() == 'Markdown'
    }

    def 'usage hints only mention what the API implements'() {
        given:
        def format = new LandingPageFormatMarkdown(i18n, registry(['http://www.opengis.net/spec/ogcapi-common-1/1.0/conf/core']))
        def landingPage = new ImmutableLandingPage.Builder().title('A').build()

        when:
        String markdown = format.getEntity(landingPage, api, requestContext)

        then:
        markdown.endsWith('## Usage\n\n- FORMATS\n')
        !markdown.contains('## Links')
    }

    def 'the conformance declaration lists the standards and the conformance classes'() {
        given:
        def format = new ConformanceDeclarationFormatMarkdown(i18n)
        def conformance = new ImmutableConformanceDeclaration.Builder()
                .title('Conformance Declaration')
                .addConformsTo('http://www.opengis.net/spec/cql2/1.0/conf/cql2-text',
                        'http://www.opengis.net/spec/ogcapi-features-1/1.0/conf/core')
                .build()

        when:
        String markdown = format.getEntity(conformance, api, requestContext)

        then:
        markdown == '''# Conformance Declaration

Implements: OGC API - Features (Part 1), CQL2.

## Conformance classes

- <http://www.opengis.net/spec/cql2/1.0/conf/cql2-text>
- <http://www.opengis.net/spec/ogcapi-features-1/1.0/conf/core>
'''
    }

    def 'the collections list each collection with its first sentence and extent'() {
        given:
        def format = new CollectionsFormatMarkdown(i18n)
        def collections = new ImmutableCollections.Builder()
                .title('Data')
                .addCrs(OgcCrs.CRS84_URI)
                .addCollections(new ImmutableOgcApiCollection.Builder()
                        .id('buildings')
                        .title('Buildings')
                        .description('All buildings. Updated daily.')
                        .itemType('feature')
                        .extent(extent())
                        .putExtensions('itemCount', 42L)
                        .addLinks(link('items', "${API_URI}/collections/buildings/items"))
                        .build())
                .addLinks(link('self', "${API_URI}/collections?f=md"))
                .build()

        when:
        String markdown = format.getEntity(collections, api, requestContext)

        then:
        markdown == """# Data

- Reference system: ${OgcCrs.CRS84_URI}

## Buildings

[buildings](https://example.com/a/collections/buildings): All buildings.

- Type of Data: feature
- Number of Features: 42
- Spatial Extent: 5.1, 52, 5.5, 52.25 (WGS 84 longitude/latitude)
- Temporal Extent: 2020-01-01T00:00:00Z/..
"""
    }

    def 'a collection shows its metadata and links'() {
        given:
        def format = new CollectionFormatMarkdown(i18n, Stub(FeaturesCoreProviders))
        def collection = new ImmutableOgcApiCollection.Builder()
                .id('buildings')
                .title('Buildings')
                .description('<p>All buildings.</p><p>Updated daily.</p>')
                .itemType('feature')
                .addCrs(OgcCrs.CRS84_URI, 'http://www.opengis.net/def/crs/EPSG/0/28992')
                .storageCrs('http://www.opengis.net/def/crs/EPSG/0/28992')
                .putExtensions('defaultSortOrder', ['-date', 'id'])
                .addLinks(link('self', "${API_URI}/collections/buildings?f=md"),
                        link('items', "${API_URI}/collections/buildings/items", 'Features'),
                        link('items', "${API_URI}/collections/buildings/items/{featureId}", 'Feature').with { new ImmutableLink.Builder().from(it).templated(true).build() })
                .build()

        when:
        String markdown = format.getEntity(collection, api, requestContext)

        then:
        markdown == """# Buildings

All buildings.

Updated daily.

- Identifier: `buildings`
- Type of Data: feature
- Reference system: ${OgcCrs.CRS84_URI}, http://www.opengis.net/def/crs/EPSG/0/28992
- Storage CRS: http://www.opengis.net/def/crs/EPSG/0/28992
- markdownDefaultSortOrder: -date, id

## Links

- [Features](https://example.com/a/collections/buildings/items)
"""
    }
}
