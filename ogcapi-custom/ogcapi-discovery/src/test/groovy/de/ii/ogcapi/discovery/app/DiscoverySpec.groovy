/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.app

import de.ii.ogcapi.collections.domain.ImmutableCollectionsConfiguration
import de.ii.ogcapi.common.domain.ApiDefinitionFormatExtension
import de.ii.ogcapi.html.domain.ImmutableHtmlConfiguration
import de.ii.ogcapi.discovery.domain.ImmutableDiscoveryConfiguration
import de.ii.ogcapi.features.search.domain.ImmutableSearchConfiguration
import de.ii.ogcapi.discovery.domain.DiscoveryLinkExtension
import de.ii.ogcapi.discovery.domain.AiCatalogEntry
import de.ii.ogcapi.discovery.domain.ImmutableAiCatalogEntry
import de.ii.ogcapi.foundation.domain.MarkdownSupport
import de.ii.ogcapi.foundation.domain.ConformanceClass
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.ApiCatalogEntry
import de.ii.ogcapi.foundation.domain.ExtensionRegistry
import de.ii.ogcapi.foundation.domain.I18n
import de.ii.ogcapi.foundation.domain.ImmutableApiCatalogEntry
import de.ii.ogcapi.foundation.domain.ImmutableApiMediaType
import de.ii.ogcapi.foundation.domain.ImmutableLink
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import de.ii.xtraplatform.blobs.domain.ResourceStore
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore
import de.ii.xtraplatform.web.domain.URICustomizer
import jakarta.ws.rs.core.MediaType
import spock.lang.Specification

class DiscoverySpec extends Specification {

    static final String ROOT = 'https://example.com/prefix'

    static OgcApiDataV2 api(String id, String label, List<String> disallow = [], boolean enabled = true, boolean discovery = true) {
        def builder = new ImmutableOgcApiDataV2.Builder()
                .id(id)
                .label(label)
                .description("Description of ${label}.")
                .serviceType('OGC_API')
                .enabled(enabled)
                .addExtensions(new ImmutableDiscoveryConfiguration.Builder().enabled(discovery).robotsTxtDisallow(disallow).build())
        return builder.build()
    }

    ExtensionRegistry registryWithOpenApi() {
        def json = Stub(ApiDefinitionFormatExtension)
        json.getRel() >> Optional.of('service-desc')
        json.getMediaType() >> new ImmutableApiMediaType.Builder().type(new MediaType('application', 'vnd.oai.openapi+json')).label('JSON').parameter('json').build()
        json.isEnabledForApi(_ as OgcApiDataV2) >> true

        def html = Stub(ApiDefinitionFormatExtension)
        html.getRel() >> Optional.of('service-doc')
        html.getMediaType() >> new ImmutableApiMediaType.Builder().type(MediaType.TEXT_HTML_TYPE).label('HTML').parameter('html').build()
        html.isEnabledForApi(_ as OgcApiDataV2) >> true

        def mcp = Stub(DiscoveryLinkExtension)
        mcp.isEnabledForApi(_ as OgcApiDataV2) >> { OgcApiDataV2 apiData -> apiData.id == 'a' }
        mcp.getDiscoveryLinks(_ as OgcApiDataV2, _ as URI) >> { OgcApiDataV2 apiData, URI landingPage ->
            [new ImmutableLink.Builder().rel('service').href("${landingPage}/mcp").type('application/json').title('MCP server').build()]
        }
        mcp.getApiCatalogContexts(_ as OgcApiDataV2, _ as URI) >> { OgcApiDataV2 apiData, URI landingPage ->
            [("${landingPage}/mcp".toString()): [new ImmutableLink.Builder().rel('service-meta').href("${landingPage}/mcp/server-card").type('application/mcp-server-card+json').title('MCP server card').build()]]
        }
        mcp.getAiCatalogEntries(_ as OgcApiDataV2, _ as URI) >> { OgcApiDataV2 apiData, URI landingPage ->
            [new ImmutableAiCatalogEntry.Builder().identifier("urn:air:example.com:mcp:${apiData.id}").displayName(apiData.label).type('application/mcp-server-card+json').url(URI.create("${landingPage}/mcp/server-card")).build()]
        }

        def conformance = Stub(ConformanceClass)
        conformance.isEnabledForApi(_ as OgcApiDataV2) >> true
        conformance.getConformanceClassUris(_ as OgcApiDataV2) >> [
                'http://www.opengis.net/spec/ogcapi-features-1/1.0/conf/geojson',
                'http://www.opengis.net/spec/ogcapi-features-1/1.0/conf/core',
                'http://www.opengis.net/spec/ogcapi-common-1/1.0/conf/core',
                'http://www.opengis.net/spec/ogcapi-common-3/1.0/conf/schemas',
                'http://www.opengis.net/spec/ogcapi-tiles-1/1.0/conf/core',
                'http://www.opengis.net/spec/ogcapi-features-3/1.0/conf/filter',
                'http://www.opengis.net/spec/cql2/1.0/conf/cql2-text',
                'https://example.com/not-a-conformance-class']

        def registry = Stub(ExtensionRegistry)
        registry.getExtensionsForType(ApiDefinitionFormatExtension) >> [html, json]
        registry.getExtensionsForType(DiscoveryLinkExtension) >> [mcp]
        registry.getExtensionsForType(ConformanceClass) >> [conformance]
        return registry
    }

    def 'robots.txt allows everything by default'() {
        when:
        def robotsTxt = RobotsTxt.getRobotsTxt([api('a', 'A'), api('b', 'B')], new URICustomizer(ROOT), null, Optional.empty())

        then:
        robotsTxt == 'User-agent: *\nDisallow:\n'
    }

    def 'robots.txt disallows the configured paths of each API'() {
        when:
        def robotsTxt = RobotsTxt.getRobotsTxt(
                [api('a', 'A', ['/collections/x/items', 'tiles']), api('b', 'B')],
                new URICustomizer(ROOT),
                'search=yes, ai-train=no',
                Optional.of("${ROOT}/sitemap.xml".toString()))

        then:
        robotsTxt == 'User-agent: *\n' +
                'Content-Signal: search=yes, ai-train=no\n' +
                'Disallow: /prefix/a/collections/x/items\n' +
                'Disallow: /prefix/a/tiles\n' +
                '\n' +
                'Sitemap: https://example.com/prefix/sitemap.xml\n'
    }

    def 'API catalog lists the landing pages and the API definitions'() {
        given:
        def linkset = new ApiCatalogLinkset(registryWithOpenApi(), Stub(EntityDataDefaultsStore))
        def additional = new ImmutableApiCatalogEntry.Builder()
                .id('ext')
                .title('External')
                .landingPageUri(URI.create('https://other.example.com/ext'))
                .build()
        def apis = [api('b', 'B'), api('a', 'A'), api('off', 'Disabled', [], false), api('hidden', 'Not listed', [], true, false)]

        when:
        def result = linkset.getLinkset(apis, [additional] as List<ApiCatalogEntry>, new URICustomizer(ROOT), "${ROOT}/.well-known/api-catalog")

        then:
        result.linkset.size() == 4
        result.linkset[0].anchor == "${ROOT}/.well-known/api-catalog"
        result.linkset[0].item*.href == ["${ROOT}/a", "${ROOT}/b", 'https://other.example.com/ext']
        result.linkset[1].anchor == "${ROOT}/a"
        result.linkset[1].'service-desc' == [[href: "${ROOT}/a/api?f=json", type: 'application/vnd.oai.openapi+json', title: 'API definition (application/vnd.oai.openapi+json)']]
        result.linkset[1].'service-doc' == [[href: "${ROOT}/a/api?f=html", type: 'text/html', title: 'API documentation (text/html)']]
        result.linkset[1].service == [[href: "${ROOT}/a/mcp", type: 'application/json', title: 'MCP server']]
        result.linkset[2].anchor == "${ROOT}/a/mcp"
        result.linkset[2].'service-meta' == [[href: "${ROOT}/a/mcp/server-card", type: 'application/mcp-server-card+json', title: 'MCP server card']]
        result.linkset[3].anchor == "${ROOT}/b"
        !result.linkset[3].containsKey('service')
    }

    def 'AI catalog lists the server cards of the APIs with an MCP server'() {
        given:
        def apis = [api('a', 'A'), api('b', 'B')]

        when:
        def catalog = AiCatalogJson.getCatalog(AiCatalogJson.getEntries(registryWithOpenApi(), apis, new URICustomizer(ROOT)))

        then:
        catalog == [
                specVersion: '0.9',
                entries    : [[identifier: 'urn:air:example.com:mcp:a', displayName: 'A', type: 'application/mcp-server-card+json', url: "${ROOT}/a/mcp/server-card".toString()]]]
    }

    static OgcApiDataV2 withSkill(OgcApiDataV2 api, String skill) {
        def entry = new ImmutableAiCatalogEntry.Builder()
                .identifier("urn:air:example.com:${skill}:skill".toString())
                .displayName(skill)
                .type('application/agent-skills+md')
                .url(URI.create("https://example.com/skills/${skill}/SKILL.md"))
                .build()
        return new ImmutableOgcApiDataV2.Builder()
                .from(api)
                .extensions([new ImmutableDiscoveryConfiguration.Builder().enabled(true).addAiCatalogEntries(entry).build()])
                .build()
    }

    def 'AI catalog lists the configured entries after the server cards, each once'() {
        given:
        def apis = [withSkill(api('b', 'B'), 'weather'), withSkill(api('a', 'A'), 'weather'), withSkill(api('c', 'C'), 'roads')]

        when:
        def catalog = AiCatalogJson.getCatalog(AiCatalogJson.getEntries(registryWithOpenApi(), apis, new URICustomizer(ROOT)))

        then:
        catalog.entries*.identifier == ['urn:air:example.com:mcp:a', 'urn:air:example.com:weather:skill', 'urn:air:example.com:roads:skill']
        catalog.entries[1] == [identifier: 'urn:air:example.com:weather:skill', displayName: 'weather', type: 'application/agent-skills+md', url: 'https://example.com/skills/weather/SKILL.md']
    }

    def 'configured AI catalog entries are read from the configuration and merged'() {
        given:
        def mapper = new com.fasterxml.jackson.databind.ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jdk8.Jdk8Module())
        def weather = mapper.readValue('''{"identifier": "urn:air:example.com:weather:skill", "displayName": "Weather", "type": "application/agent-skills+md", "url": "https://example.com/skills/weather/SKILL.md"}''', AiCatalogEntry)
        def roads = mapper.readValue('''{"identifier": "urn:air:example.com:roads:skill", "type": "application/agent-skills+md", "url": "https://example.com/skills/roads/SKILL.md"}''', AiCatalogEntry)
        def defaults = new ImmutableDiscoveryConfiguration.Builder().enabled(true).addAiCatalogEntries(weather).build()
        def api = new ImmutableDiscoveryConfiguration.Builder().addAiCatalogEntries(roads, weather).build()

        when:
        def merged = (ImmutableDiscoveryConfiguration) api.mergeInto(defaults)

        then:
        merged.aiCatalogEntries*.identifier == ['urn:air:example.com:weather:skill', 'urn:air:example.com:roads:skill']
        merged.enabled
        merged.aiCatalogEntries[0].displayName == Optional.of('Weather')
        merged.aiCatalogEntries[1].displayName == Optional.empty()
        merged.aiCatalogEntries[1].url == URI.create('https://example.com/skills/roads/SKILL.md')
    }

    def 'there is no AI catalog without an entry or a file'() {
        given:
        def noFile = Stub(ResourceStore)
        noFile.has(_) >> false
        def file = Stub(ResourceStore)
        file.has(_) >> true
        def registry = registryWithOpenApi()

        expect:
        !AiCatalogJson.hasCatalog(registry, noFile, [api('b', 'B')], new URICustomizer(ROOT))
        AiCatalogJson.hasCatalog(registry, noFile, [api('a', 'A'), api('b', 'B')], new URICustomizer(ROOT))
        AiCatalogJson.hasCatalog(registry, file, [api('b', 'B')], new URICustomizer(ROOT))
        AiCatalogJson.hasCatalog(registry, noFile, [withSkill(api('b', 'B'), 'weather')], new URICustomizer(ROOT))
    }

    def 'llms.txt describes the APIs and links to their definitions'() {
        given:
        def llmsTxt = new LlmsTxt(Stub(I18n), Stub(EntityDataDefaultsStore), new ApiOverviewMarkdownImpl(Stub(EntityDataDefaultsStore), registryWithOpenApi()), Stub(ResourceStore))

        when:
        def withCollections = new ImmutableOgcApiDataV2.Builder()
                .from(api('a', 'A'))
                .putCollections('buildings', new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                        .id('buildings').label('Buildings').description('<p>All <a href="https://example.com/b" target="_blank">buildings</a>. Updated daily.</p>').build())
                .putCollections('hidden', new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                        .id('hidden').label('Hidden').enabled(false).build())
                .build()
        def result = llmsTxt.getLlmsTxt('APIs', 'All\nAPIs.', [withCollections], [], new URICustomizer(ROOT))

        then:
        result.startsWith('# APIs\n\n> All APIs.\n\n')
        result.contains("${ROOT}/.well-known/api-catalog")
        result.contains('- Request JSON with `f=json`')
        result.contains('\n## A\n\nDescription of A.\n\n' +
                'Implements: OGC API - Common (Parts 1, 3), OGC API - Features (Parts 1, 3, 5), OGC API - Tiles (Part 1), CQL2.\n\n' +
                "- [Landing page](${ROOT}/a)\n" +
                "- [API documentation (text/html)](${ROOT}/a/api?f=html)\n" +
                "- [API definition (application/vnd.oai.openapi+json)](${ROOT}/a/api?f=json)\n" +
                "- [MCP server](${ROOT}/a/mcp)\n" +
                "- [Conformance declaration](${ROOT}/a/conformance?f=json)\n" +
                '\n### Collections\n\n' +
                "- [Buildings](${ROOT}/a/collections/buildings): All [buildings](https://example.com/b).\n")
        !result.contains('Hidden')
        !result.contains('## Optional')
    }

    def 'standards are grouped by name with their parts'() {
        given:
        def standards = new TreeMap<String, Set<Integer>>()

        when:
        ['ogcapi-features-3', 'ogcapi-features-1', 'ogcapi-features-n', 'ogcapi-moving-features', 'tms', 'other-1'].each {
            MarkdownSupport.addStandard(standards, it)
        }

        then:
        MarkdownSupport.formatStandards(standards) == 'OGC API - Features (Parts 1, 3), OGC API - Moving Features, OGC Two Dimensional Tile Matrix Set, other-1'
    }

    def 'HTML in descriptions becomes Markdown'() {
        expect:
        MarkdownSupport.toMarkdown(html) == markdown

        where:
        html                                                             || markdown
        'Plain text.'                                                    || 'Plain text.'
        '<p>One.</p>\n<p>Two &amp; <b>three</b>.</p>'                    || 'One.\n\nTwo & three.'
        "See <a href='https://x.org/a' target='_blank'>A</a>.<br/>Next." || 'See [A](https://x.org/a).\nNext.'
    }

    def 'first sentences are short'() {
        expect:
        MarkdownSupport.firstSentence('Version 1.2 of the data. More text.') == 'Version 1.2 of the data.'
        MarkdownSupport.firstSentence('One range of bytes, e.g. the first 100. More text.') == 'One range of bytes, e.g. the first 100.'
        MarkdownSupport.firstSentence('x' * 300).length() == 200
    }

    def "stored queries and processes are linked if enabled for the API"() {
        given:
        def withSearch = new ImmutableOgcApiDataV2.Builder()
                .from(api('a', 'A'))
                .addExtensions(new ImmutableSearchConfiguration.Builder().enabled(true).build())
                .build()
        def storedQueries = new DiscoveryLinkStoredQueries()
        def processes = new DiscoveryLinkProcesses()

        when:
        def queryLinks = storedQueries.getDiscoveryLinks(withSearch, URI.create("${ROOT}/a"))
        def processLinks = processes.getDiscoveryLinks(withSearch, URI.create("${ROOT}/a"))

        then:
        storedQueries.isEnabledForApi(withSearch)
        !storedQueries.isEnabledForApi(api('b', 'B'))
        !processes.isEnabledForApi(withSearch)
        queryLinks*.rel == ['search']
        queryLinks*.href == ["${ROOT}/a/search?f=json".toString()]
        processLinks*.rel == ['http://www.opengis.net/def/rel/ogc/1.0/processes']
        processLinks*.href == ["${ROOT}/a/processes?f=json".toString()]
        storedQueries.getSitemapPaths(withSearch) == ['search']
        processes.getSitemapPaths(withSearch) == ['processes']
    }

    static OgcApiDataV2 indexable(OgcApiDataV2 api, Boolean noIndex, boolean collections = true) {
        return new ImmutableOgcApiDataV2.Builder()
                .from(api)
                .addExtensions(new ImmutableHtmlConfiguration.Builder().enabled(true).noIndexEnabled(noIndex).build())
                .addExtensions(new ImmutableCollectionsConfiguration.Builder().enabled(collections).build())
                .putCollections('roads', new ImmutableFeatureTypeConfigurationOgcApi.Builder().id('roads').label('Roads').build())
                .putCollections('buildings', new ImmutableFeatureTypeConfigurationOgcApi.Builder().id('buildings').label('Buildings').build())
                .putCollections('hidden', new ImmutableFeatureTypeConfigurationOgcApi.Builder().id('hidden').label('Hidden').enabled(false).build())
                .build()
    }

    def 'sitemap lists the pages of the APIs that may be indexed'() {
        given:
        def apis = [
                indexable(api('a', 'A'), false),
                indexable(api('b', 'B'), true),
                indexable(api('c', 'C'), false, false),
                api('d', 'D')]

        when:
        def sitemap = SitemapXml.getSitemapXml(apis, new URICustomizer(ROOT), true, { it.id == 'a' ? ['search', 'processes'] : [] })

        then:
        sitemap.isPresent()
        sitemap.get().contains('<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">')
        (sitemap.get() =~ /<loc>([^<]*)<\/loc>/).collect { it[1] } == [
                "${ROOT}/",
                "${ROOT}/a",
                "${ROOT}/a/collections",
                "${ROOT}/a/collections/buildings",
                "${ROOT}/a/collections/roads",
                "${ROOT}/a/search",
                "${ROOT}/a/processes",
                "${ROOT}/c"]*.toString()
    }

    def 'sitemap leaves out the overview if it may not be indexed'() {
        when:
        def sitemap = SitemapXml.getSitemapXml([indexable(api('a', 'A'), false, false)], new URICustomizer(ROOT), false, { [] })

        then:
        sitemap.get() == '<?xml version="1.0" encoding="UTF-8"?>\n' +
                '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n' +
                "  <url><loc>${ROOT}/a</loc></url>\n" +
                '</urlset>\n'
    }

    def 'there is no sitemap if no API may be indexed'() {
        given:
        def apis = [indexable(api('a', 'A'), true), api('b', 'B')]
        def store = Stub(ResourceStore)
        store.has(_) >> false

        expect:
        SitemapXml.getSitemapXml(apis, new URICustomizer(ROOT), true, { ['search'] }).isEmpty()
        !SitemapXml.hasSitemap(apis, store)
        SitemapXml.hasSitemap([indexable(api('a', 'A'), false)], store)
    }

    def 'a sitemap file in the resource store counts as a sitemap'() {
        given:
        def store = Stub(ResourceStore)
        store.has(_) >> true

        expect:
        SitemapXml.hasSitemap([api('a', 'A')], store)
    }
}
