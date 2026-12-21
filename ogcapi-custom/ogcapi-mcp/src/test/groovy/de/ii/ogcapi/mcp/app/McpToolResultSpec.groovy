/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app

import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter
import de.ii.ogcapi.mcp.domain.ImmutableMcpTool
import de.ii.ogcapi.mcp.domain.McpTool
import de.ii.xtraplatform.base.domain.resiliency.VolatileUnavailableException
import io.swagger.v3.oas.models.media.IntegerSchema
import io.swagger.v3.oas.models.media.ObjectSchema
import jakarta.ws.rs.InternalServerErrorException
import jakarta.ws.rs.NotFoundException
import spock.lang.Specification

class McpToolResultSpec extends Specification {

    static final String BASE = "https://example.com/bag/collections/pand/items"

    static final Map<String, Object> SELF = [rel: "self", type: "application/geo+json", title: "This document", href: BASE + "?gemeentecode=0307&limit=10&f=json"]
    static final Map<String, Object> HTML = [rel: "alternate", type: "text/html", title: "This document as HTML", href: BASE + "?gemeentecode=0307&limit=10&f=html"]
    static final Map<String, Object> FG = [rel: "alternate", type: "application/geo+json", title: "This document as JSON-FG", href: BASE + "?gemeentecode=0307&limit=10&f=json&profile=jsonfg"]
    static final Map<String, Object> NEXT = [rel: "next", type: "application/geo+json", href: BASE + "?gemeentecode=0307&f=json&limit=10&offset=20"]

    def 'a result with a next page states the offset of the next page and keeps the links to the result in the HTTP API'() {
        given:
        Map<String, Object> result = [
                type          : "FeatureCollection",
                numberReturned: 10,
                features      : [],
                links         : [SELF, HTML, FG, NEXT,
                                 [rel: "collection", type: "application/json", href: "https://example.com/bag/collections/pand"]]]

        when:
        Map<String, Object> forTool = McpServerImpl.forToolResult(result)

        then:
        forTool.keySet() as List == ["type", "nextOffset", "numberReturned", "features", "links"]
        forTool.nextOffset == 20L
        forTool.links == [SELF, HTML, NEXT]
    }

    def 'a result without a next page has no nextOffset'() {
        given:
        Map<String, Object> result = [
                type          : "FeatureCollection",
                numberReturned: 3,
                features      : [],
                links         : [SELF, HTML]]

        when:
        Map<String, Object> forTool = McpServerImpl.forToolResult(result)

        then:
        forTool.keySet() as List == ["type", "numberReturned", "features", "links"]
        forTool.links == [SELF, HTML]
    }

    def 'a result without links has neither links nor nextOffset'() {
        expect:
        McpServerImpl.forToolResult([type: "FeatureCollection", features: []]).keySet() as List == ["type", "features"]
    }

    def 'a result above the maximum size is not returned, the error states its size and links the complete result'() {
        given:
        McpTool tool = new ImmutableMcpTool.Builder()
                .id("collection_pand")
                .name("Collection - Pand")
                .description("Panden")
                .inputSchema(new ObjectSchema())
                .outputSchema(new ObjectSchema())
                .build()
        Map<String, Object> result = McpServerImpl.forToolResult([
                type          : "FeatureCollection",
                numberReturned: 2,
                features      : [[type: "Feature", id: "a"], [type: "Feature", id: "b"]],
                links         : [SELF, HTML]])

        when:
        Optional<String> error = McpServerImpl.tooLarge(tool, result, 1001, Optional.of(1000), Optional.empty())

        then:
        error.isPresent()
        error.get().startsWith("Error executing tool 'collection_pand': the result has 1001 characters (2 features), more than the 1000 characters")
        error.get().contains("The complete result is available at " + SELF.href)
    }

    def 'a result above the maximum size that is one of several pages links this page and names the links to the others'() {
        given:
        McpTool tool = new ImmutableMcpTool.Builder()
                .id("collection_pand")
                .name("Collection - Pand")
                .description("Panden")
                .inputSchema(new ObjectSchema())
                .outputSchema(new ObjectSchema())
                .build()
        Map<String, Object> result = McpServerImpl.forToolResult([
                type          : "FeatureCollection",
                numberReturned: 10,
                features      : [],
                links         : [SELF, HTML, NEXT]])

        when:
        String error = McpServerImpl.tooLarge(tool, result, 1001, Optional.of(1000), Optional.empty()).get()

        then:
        error.contains("This page of the result is available at " + SELF.href + ", the other pages through the links \"next\" and \"prev\" of each page")
        !error.contains("complete result")
    }

    static McpTool tool(String id, List<String> arguments) {
        ObjectSchema input = new ObjectSchema()
        arguments.each { input.addProperty(it, new IntegerSchema()) }
        return new ImmutableMcpTool.Builder()
                .id(id)
                .name(id)
                .description(id)
                .inputSchema(input)
                .outputSchema(new ObjectSchema())
                .build()
    }

    static final McpTool PAND = tool("collection_pand", ["limit", "offset", "sortby"])

    static Map<String, Object> page(int features, Long numberMatched, List<Map<String, Object>> links) {
        Map<String, Object> result = [type: "FeatureCollection"]
        if (numberMatched != null) {
            result.numberMatched = numberMatched
        }
        result.numberReturned = features
        result.features = (0..<features).collect { [type: "Feature", id: "f" + it] }
        result.links = links
        return McpServerImpl.forToolResult(result)
    }

    def 'a result above the maximum size suggests a small page for the first objects and states how many calls all of them would take'() {
        when:
        String error = McpServerImpl.tooLarge(PAND, page(100, numberMatched, [SELF, NEXT]), 200_000, Optional.of(100_000), Optional.of(5000)).get()

        then:
        error.contains("If only the first objects are needed, for example sorted with sortby, use a small limit, such as 5; reading all " + objects + " objects that way would take " + calls + " calls, so do not page through all of them.")

        where:
        numberMatched | objects           || calls
        2768L         | "2768"            || 554
        null          | "of at least 100" || 20
    }

    def 'the paging hint follows the arguments of the tool, and a complete result without numberMatched states its number exactly'() {
        expect:
        McpServerImpl.tooLarge(tool("query_x", arguments), page(100, null, [SELF]), 200_000, Optional.of(100_000), Optional.of(5000)).get().contains(hint) == contained

        where:
        arguments                     || hint                                                                                                                                     | contained
        ["limit", "offset"]           || "If only the first objects are needed, use a small limit, such as 5; reading all 100 objects that way would take 20 calls, so do not page through all of them." | true
        ["limit"]                     || "If only the first objects are needed, use a small limit, such as 5."                                                                         | true
        []                            || "small limit"                                                                                                                                | false
        ["limit", "offset", "sortby"] || "for example sorted with sortby, use a small limit, such as 5; reading all 100 objects"                                                      | true
    }

    def 'a result above the maximum size without features has no paging hint'() {
        expect:
        !McpServerImpl.tooLarge(PAND, [groups: [], total: [count: 0L]], 1001, Optional.of(1000), Optional.of(5000)).get().contains("sortby")
    }

    def 'a page of a larger result links all objects in one document, if one request can return them'() {
        when:
        Map<String, Object> result = page(10, numberMatched, [SELF, HTML, NEXT])
        String error = McpServerImpl.tooLarge(PAND, result, 1001, Optional.of(1000), Optional.of(5000)).get()

        then:
        error.contains(sentence)
        McpServerImpl.oneDocument(result, Optional.of(5000)) == Optional.of(BASE + "?gemeentecode=0307&f=json&limit=5000")

        where:
        numberMatched || sentence
        2768L         || "All 2768 objects are available in one document at " + BASE + "?gemeentecode=0307&f=json&limit=5000; a client can load it from there directly, for example to show it on a map"
        12000L        || "Only the first 5000 of the 12000 objects are available in one document, at " + BASE + "?gemeentecode=0307&f=json&limit=5000; to show all of them, for example on a map, select a smaller area or fewer objects."
        null          || "The result, up to 5000 objects, is available in one document at " + BASE + "?gemeentecode=0307&f=json&limit=5000; a client can load it"
    }

    def 'the link to all objects in one document keeps the other parameters and their encoding'() {
        given:
        String href = BASE + "?filter=status%20%3D%20%27Pand%20gesloopt%27%20AND%20oorspronkelijkBouwjaar%20%3C%201800&limit=100&offset=200&f=json"
        Map<String, Object> result = page(10, 2768L, [
                [rel: "self", type: "application/geo+json", href: href],
                [rel: "prev", type: "application/geo+json", href: href.replace("offset=200", "offset=100")]])

        expect:
        McpServerImpl.oneDocument(result, Optional.of(5000)) == Optional.of(BASE + "?filter=status%20%3D%20%27Pand%20gesloopt%27%20AND%20oorspronkelijkBouwjaar%20%3C%201800&f=json&limit=5000")
        McpServerImpl.oneDocument(result, Optional.empty()) == Optional.of(href)
        McpServerImpl.resourceLink(PAND, result, McpServerImpl.oneDocument(result, Optional.of(5000)).get()).get().uri().endsWith("&f=json&limit=5000")
    }

    def 'a result that is not paged is linked as it is'() {
        given:
        Map<String, Object> result = page(2, 2L, [SELF, HTML])

        expect:
        McpServerImpl.oneDocument(result, Optional.of(5000)) == Optional.of(SELF.href)
        McpServerImpl.tooLarge(PAND, result, 1001, Optional.of(1000), Optional.of(5000)).get().contains("The complete result is available at " + SELF.href)
    }

    def 'a result within the maximum size, or without a maximum, is returned'() {
        given:
        McpTool tool = new ImmutableMcpTool.Builder()
                .id("process_aggregate-features")
                .name("Aggregate features")
                .description("Aggregates")
                .inputSchema(new ObjectSchema())
                .outputSchema(new ObjectSchema())
                .build()
        Map<String, Object> result = [groups: [], total: [count: 0L]]

        expect:
        McpServerImpl.tooLarge(tool, result, 1000, Optional.of(1000), Optional.empty()).isEmpty()
        McpServerImpl.tooLarge(tool, result, 5_000_000, Optional.empty(), Optional.empty()).isEmpty()
        McpServerImpl.tooLarge(tool, result, 1001, Optional.of(1000), Optional.empty()).get() ==~ /Error executing tool 'process_aggregate-features': the result has 1001 characters, more than .*if there is one\./
    }

    def 'the result in the HTTP API is a resource link'() {
        given:
        McpTool tool = new ImmutableMcpTool.Builder()
                .id("collection_pand")
                .name("Collection - Pand")
                .description("Panden")
                .inputSchema(new ObjectSchema())
                .outputSchema(new ObjectSchema())
                .build()

        when:
        def link = McpServerImpl.resourceLink(tool, McpServerImpl.forToolResult([type: "FeatureCollection", features: [], links: [HTML, SELF, NEXT]]))

        then:
        link.isPresent()
        link.get().uri() == SELF.href
        link.get().mimeType() == "application/geo+json"
        link.get().name() == "collection_pand"
        link.get().title() == "Collection - Pand"

        and:
        McpServerImpl.resourceLink(tool, [groups: [], total: [count: 0L]]).isEmpty()
        McpServerImpl.resourceLink(tool, [type: "FeatureCollection", features: [], links: [HTML]]).isEmpty()
    }

    def 'the links of the features are left out, their other members are kept'() {
        given:
        Map<String, Object> result = [
                type    : "FeatureCollection",
                features: [
                        [type: "Feature", id: "a", geometry: null, properties: [x: 1],
                         links: [[rel: "predecessor-version", href: BASE + "/a?datetime=2020-01-01T00:00:00Z"]]],
                        [type: "Feature", id: "b", geometry: null, properties: [x: 2]]]]

        when:
        Map<String, Object> forTool = McpServerImpl.forToolResult(result)

        then:
        forTool.features == [
                [type: "Feature", id: "a", geometry: null, properties: [x: 1]],
                [type: "Feature", id: "b", geometry: null, properties: [x: 2]]]
        forTool.features[0].keySet() as List == ["type", "id", "geometry", "properties"]
        result.features[0].links.size() == 1
    }

    def 'an error in the arguments keeps its message'() {
        expect:
        McpServerImpl.toolError("query_x", error) == "Error executing tool 'query_x': " + message

        where:
        error                                                                       | message
        new IllegalArgumentException("Parameter 'punt' is not a valid geometry")    | "Parameter 'punt' is not a valid geometry"
        new NotFoundException("The feature 'a' does not exist.")                    | "The feature 'a' does not exist."
        new RuntimeException("wrapped", new IllegalArgumentException("bad filter")) | "bad filter"
    }

    def 'an invalid argument includes the reason given by its cause, like the API'() {
        expect:
        McpServerImpl.toolError("collection_x", error) == "Error executing tool 'collection_x': " + message

        where:
        error                                                                                                   | message
        new IllegalArgumentException("The parameter 'filter' is invalid", new RuntimeException("line 1:7 mismatched input")) | "The parameter 'filter' is invalid: line 1:7 mismatched input"
        new RuntimeException("wrapped", new IllegalArgumentException("The parameter 'filter' is invalid", new RuntimeException("line 1:7"))) | "The parameter 'filter' is invalid: line 1:7"
        new IllegalArgumentException(new RuntimeException("line 1:7"))                                         | "java.lang.RuntimeException: line 1:7"
        new IllegalArgumentException(null, new RuntimeException("line 1:7"))                                   | "line 1:7"
        new IllegalArgumentException("The parameter 'filter' is invalid", new RuntimeException())               | "The parameter 'filter' is invalid"
    }

    def 'an error in the arguments is logged without a stacktrace'() {
        given:
        def logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(McpServerImpl)
        def appender = new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>()
        def level = logger.level
        appender.start()
        logger.addAppender(appender)
        logger.level = ch.qos.logback.classic.Level.DEBUG

        when:
        McpServerImpl.toolError("process_x", new NotFoundException("The workId 'a' does not exist."))

        then:
        appender.list.size() == 1
        appender.list[0].formattedMessage.contains("The workId 'a' does not exist.")
        appender.list[0].throwableProxy == null

        cleanup:
        logger.detachAppender(appender)
        logger.level = level
    }

    def 'an error of the server does not disclose its message'() {
        when:
        String text = McpServerImpl.toolError("query_x", error)

        then:
        text.startsWith("Error executing tool 'query_x': an error of the server, not caused by the arguments")
        text =~ /error ID [0-9a-f]{16}/
        !text.contains("relation")

        where:
        error << [
                new RuntimeException("Unexpected SQL query error: relation \"wegdeel\" does not exist"),
                new InternalServerErrorException("relation \"wegdeel\" does not exist")]
    }

    def 'unavailable data is reported as temporary'() {
        expect:
        McpServerImpl.toolError("query_x", new VolatileUnavailableException("provider bgt not available")) ==
                "Error executing tool 'query_x': the data is currently not available. Please try again later."
    }

    def 'the paging hint is added to a copy of the schema of the offset parameter'() {
        given:
        OgcApiQueryParameter offset = Stub(OgcApiQueryParameter)
        offset.getName() >> "offset"
        IntegerSchema schema = new IntegerSchema().minimum(0)
        schema.setDescription("The index of the first feature.")

        when:
        def published = McpToolUtils.withPagingHint(offset, schema, schema.getDescription())

        then:
        published.getDescription() == "The index of the first feature. " + McpToolUtils.PAGING_HINT
        published.getMinimum() == 0
        schema.getDescription() == "The index of the first feature."
    }

    def 'the schema of another parameter is not changed'() {
        given:
        OgcApiQueryParameter limit = Stub(OgcApiQueryParameter)
        limit.getName() >> "limit"
        IntegerSchema schema = new IntegerSchema()

        expect:
        McpToolUtils.withPagingHint(limit, schema, "The maximum number of features.").is(schema)
    }
}
