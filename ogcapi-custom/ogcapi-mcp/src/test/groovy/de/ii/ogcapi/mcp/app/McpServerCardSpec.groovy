/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app

import com.fasterxml.jackson.databind.ObjectMapper
import de.ii.ogcapi.foundation.domain.ImmutableApiMetadata
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiDataV2
import de.ii.ogcapi.foundation.domain.OgcApiDataV2
import spock.lang.Specification

class McpServerCardSpec extends Specification {

    static final URI LANDING_PAGE = URI.create('https://Bag.LDProxy.net:8443/bag')

    static OgcApiDataV2 api(String description, String version = null) {
        def builder = new ImmutableOgcApiDataV2.Builder()
                .id('bag')
                .label('BAG')
                .serviceType('OGC_API')
        if (description != null) {
            builder.description(description)
        }
        if (version != null) {
            builder.metadata(new ImmutableApiMetadata.Builder().version(version).build())
        }
        return builder.build()
    }

    def 'the server card describes the API and how to connect to its MCP server'() {
        when:
        def card = McpServerCard.of(
                api('Addresses and <a href="https://example.com">buildings</a> of the Netherlands. More text.', '261204080831'),
                LANDING_PAGE,
                ['2025-06-18', '2025-11-25'])

        then:
        card == [
                '$schema'  : 'https://static.modelcontextprotocol.io/schemas/v1/server-card.schema.json',
                name       : 'net.ldproxy.bag/bag',
                version    : '261204080831',
                description: 'Addresses and buildings of the Netherlands.',
                title      : 'BAG',
                websiteUrl : 'https://Bag.LDProxy.net:8443/bag',
                remotes    : [[
                                      type                     : 'streamable-http',
                                      url                      : 'https://Bag.LDProxy.net:8443/bag/mcp',
                                      supportedProtocolVersions: ['2025-06-18', '2025-11-25']]]]
        card.name ==~ /^[a-zA-Z0-9.-]+\/[a-zA-Z0-9._-]+$/
    }

    def 'without a description or version the label and the default version are used'() {
        when:
        def card = McpServerCard.of(api(null), URI.create('http://localhost:7080/bag'), [])

        then:
        card.name == 'localhost/bag'
        card.version == '1.0.0'
        card.description == 'BAG'
        !card.remotes[0].containsKey('supportedProtocolVersions')
    }

    def 'texts are cut at a word to at most 100 characters'() {
        given:
        def text = ('word ' * 30).trim()

        when:
        def truncated = McpServerCard.truncate(text)

        then:
        truncated.length() <= 100
        truncated.endsWith('word…')
        McpServerCard.truncate('short') == 'short'
    }

    def 'the AI catalog entry points to the server card'() {
        given:
        def link = new DiscoveryLinkMcp()

        when:
        def entries = link.getAiCatalogEntries(api(null), LANDING_PAGE)
        def contexts = link.getApiCatalogContexts(api(null), LANDING_PAGE)

        then:
        entries.size() == 1
        entries[0].identifier == 'urn:air:bag.ldproxy.net:mcp:bag'
        entries[0].displayName == Optional.of('BAG')
        entries[0].type == 'application/mcp-server-card+json'
        entries[0].url == URI.create('https://Bag.LDProxy.net:8443/bag/mcp/server-card')
        contexts.keySet() == ['https://Bag.LDProxy.net:8443/bag/mcp'] as Set
        contexts.values()[0]*.rel == ['service-meta']
        contexts.values()[0]*.href == ['https://Bag.LDProxy.net:8443/bag/mcp/server-card']
    }

    def 'the server card lists the protocol versions of the transport'() {
        expect:
        McpServerImpl.protocolVersions(new ObjectMapper()) == ['2025-03-26', '2025-06-18', '2025-11-25', '2026-07-28']
    }
}
