/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.domain

import io.swagger.v3.oas.models.media.ObjectSchema
import jakarta.ws.rs.core.MediaType
import spock.lang.Specification

import java.time.Instant

class ByteRangesSpec extends Specification {

    def "the range '#range' of a document of #size bytes is #expected"() {
        when:
        ByteRanges.Requested requested = ByteRanges.of(Optional.ofNullable(range), size)

        then:
        requested == expected

        where:
        range                      | size || expected
        null                       | 100  || ByteRanges.Requested.whole()
        "bytes=0-9"                | 100  || ByteRanges.Requested.part(0, 9)
        "bytes=90-"                | 100  || ByteRanges.Requested.part(90, 99)
        "bytes=-10"                | 100  || ByteRanges.Requested.part(90, 99)
        "bytes=-1000"              | 100  || ByteRanges.Requested.part(0, 99)
        "bytes=50-1000"            | 100  || ByteRanges.Requested.part(50, 99)
        "Bytes = 5-5"              | 100  || ByteRanges.Requested.part(5, 5)
        "bytes=0-99999999999999999999" | 100 || ByteRanges.Requested.part(0, 99)
        "bytes=100-"               | 100  || ByteRanges.Requested.unsatisfiable()
        "bytes=99999999999999999999-" | 100 || ByteRanges.Requested.unsatisfiable()
        "bytes=-0"                 | 100  || ByteRanges.Requested.unsatisfiable()
        "bytes=-10"                | 0    || ByteRanges.Requested.unsatisfiable()
        "bytes=0-9,20-29"          | 100  || ByteRanges.Requested.whole()
        "bytes=9-0"                | 100  || ByteRanges.Requested.whole()
        "bytes=-"                  | 100  || ByteRanges.Requested.whole()
        "bytes=a-b"                | 100  || ByteRanges.Requested.whole()
        "items=0-9"                | 100  || ByteRanges.Requested.whole()
        "0-9"                      | 100  || ByteRanges.Requested.whole()
    }

    def "a part has its length and Content-Range"() {
        given:
        ByteRanges.Requested part = ByteRanges.Requested.part(10, 19)

        expect:
        part.length() == 10
        part.contentRange(100) == "bytes 10-19/100"
        ByteRanges.Requested.unsatisfiable().contentRange(100) == "bytes */100"
    }

    def "If-Range '#ifRange' holds: #holds"() {
        given:
        Optional<Instant> lastModified = Optional.of(Instant.ofEpochMilli(1_781_165_928_919L))

        expect:
        ByteRanges.ifRangeHolds(Optional.ofNullable(ifRange), "job-1-100", lastModified) == holds

        where:
        ifRange                             || holds
        null                                || true
        '"job-1-100"'                       || true
        '"job-1-200"'                       || false
        'W/"job-1-100"'                     || false
        "Thu, 11 Jun 2026 08:18:48 GMT"     || true
        "Thu, 11 Jun 2026 08:18:49 GMT"     || false
        "yesterday"                         || false
    }

    def "an operation of a stored document documents the part and the range beyond it"() {
        given:
        ApiMediaTypeContent content = new ImmutableApiMediaTypeContent.Builder()
                .ogcApiMediaType(new ImmutableApiMediaType.Builder()
                        .type(new MediaType('application', 'xml'))
                        .label('XML')
                        .parameter('xml')
                        .build())
                .schema(new ObjectSchema())
                .schemaRef('#/components/schemas/any')
                .build()
        ApiOperation operation = new ImmutableApiOperation.Builder()
                .summary('fetch a document')
                .operationId('getDocument')
                .permissionGroup(PermissionGroup.of(PermissionGroup.Base.READ, 'data', 'read data'))
                .success(new ImmutableApiResponse.Builder()
                        .description('the document')
                        .content([(content.getOgcApiMediaType().type()): content])
                        .build())
                .build()
        ApiHeader contentRange = Stub()
        contentRange.isResponseHeader() >> true
        contentRange.getResponseStatusCodes() >> Set.of('206')
        ApiHeader everyResponse = Stub()
        everyResponse.isResponseHeader() >> true
        everyResponse.getResponseStatusCodes() >> Set.of()
        ApiHeader range = Stub()
        range.isRequestHeader() >> true

        when:
        ApiOperation withRanges = ByteRanges.withRanges(operation, [contentRange, everyResponse, range])

        then:
        withRanges.additionalResponses.size() == 1
        withRanges.additionalResponses[0].statusCode == '206'
        withRanges.additionalResponses[0].headers == [contentRange]
        withRanges.additionalResponses[0].content == operation.success.get().content
        withRanges.errorStatusCodes.contains(416)
    }
}
