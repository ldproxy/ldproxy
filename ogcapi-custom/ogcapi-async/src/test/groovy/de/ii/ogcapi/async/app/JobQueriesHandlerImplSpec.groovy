/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.async.app

import de.ii.ogcapi.async.app.format.JobResultsFormatAny
import de.ii.ogcapi.async.domain.ImmutableQueryInputResults
import de.ii.ogcapi.async.domain.ImmutableQueryInputResultsSpecific
import de.ii.ogcapi.async.domain.ImmutableQueryInputResultsSpecificN
import de.ii.ogcapi.async.domain.JobQueriesHandler.Query
import de.ii.ogcapi.common.domain.async.OgcApiJobStatus
import de.ii.ogcapi.foundation.domain.ApiRequestContext
import de.ii.ogcapi.foundation.domain.I18n
import de.ii.ogcapi.foundation.domain.QueryParameterSet
import de.ii.ogcapi.foundation.domain.TypedClientErrorException
import de.ii.xtralink.jobs.Identifiers.Status
import jakarta.ws.rs.ClientErrorException
import jakarta.ws.rs.NotAcceptableException
import jakarta.ws.rs.core.HttpHeaders
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.core.StreamingOutput
import org.glassfish.jersey.internal.MapPropertiesDelegate
import org.glassfish.jersey.server.ContainerRequest
import de.ii.ogcapi.foundation.domain.ImmutableStoredContent
import de.ii.ogcapi.foundation.domain.StoredContent
import spock.lang.Specification

import java.nio.file.Path

import java.time.Instant

class JobQueriesHandlerImplSpec extends Specification {

    static final MediaType GEO_JSON = new MediaType("application", "geo+json")
    static final MediaType PROBLEM_JSON = new MediaType("application", "problem+json")

    AsyncJobs jobs = Stub()
    JobQueriesHandlerImpl handler = new JobQueriesHandlerImpl(Stub(I18n) { getLanguages() >> ([] as Set) }, jobs)

    def setup() {
        jobs.getStatusInfo("job-1") >> Optional.of(Stub(OgcApiJobStatus))
    }

    def "a result document of type application/geo+json is returned for Accept '#accept'"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.of(ImmutableResultDocument.of(GEO_JSON, Stub(StreamingOutput)))

        when:
        Response response = results(accept)

        then:
        response.status == 200
        response.mediaType == GEO_JSON

        where:
        accept << [
                "application/geo+json",
                "application/json",
                "*/*",
                "text/csv, application/geo+json;q=0.9",
        ]
    }

    def "a result document, the only representation, is returned also for Accept '#accept'"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.of(ImmutableResultDocument.of(GEO_JSON, Stub(StreamingOutput)))

        when:
        Response response = results(accept)

        then:
        response.status == 200
        response.mediaType == GEO_JSON

        where:
        accept << ["image/png", "text/html"]
    }

    def "the reason of a failure is returned with its status for Accept '#accept'"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.of(ImmutableResultDocument.of(MediaType.APPLICATION_JSON_TYPE, Stub(StreamingOutput)).withStatus(422))

        when:
        Response response = results(accept)

        then:
        response.status == 422
        response.mediaType == MediaType.APPLICATION_JSON_TYPE

        where:
        accept << ["application/json", "image/png"]
    }

    def "the file name of a result document has its extension: #extension"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.of(ImmutableResultDocument.of(GEO_JSON, Stub(StreamingOutput)).withFileExtension(extension))

        when:
        Response response = results("application/geo+json")

        then:
        response.getHeaderString("Content-Disposition") == disposition

        where:
        extension          || disposition
        Optional.of("json") || 'inline; filename="job-1.json"'
        Optional.empty()    || 'inline; filename="job-1"'
    }

    def "named outputs are not acceptable when only the catch-all format matched"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.empty()
        jobs.getResults("job-1") >> [value: 1]

        when:
        results("image/png")

        then:
        thrown(NotAcceptableException)
    }

    def "the result of each output of a failed job is the reason of the failure, value #index"() {
        given:
        jobs.getStatusInfo("job-2") >> Optional.of(Stub(OgcApiJobStatus) { getStatus() >> Status.FAILED })
        jobs.getResultDocument("job-2") >> Optional.of(ImmutableResultDocument.of(PROBLEM_JSON, Stub(StreamingOutput)).withStatus(422))

        when:
        Response response = handler.handle(query, input, requestContext("application/json", [:]))

        then:
        response.status == 422
        response.mediaType == PROBLEM_JSON

        where:
        query                   | input                                                                                  | index
        Query.RESULTS_SPECIFIC   | new ImmutableQueryInputResultsSpecific.Builder().jobId("job-2").outputId("value").build()            | "-"
        Query.RESULTS_SPECIFIC_N | new ImmutableQueryInputResultsSpecificN.Builder().jobId("job-2").outputId("value").indexN(0).build() | "0"
    }

    def "an output that is not among the results is an invalid value of outputs"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.empty()
        jobs.getResults("job-1") >> [value: 1]

        when:
        handler.handle(Query.RESULTS, new ImmutableQueryInputResults.Builder().jobId("job-1").build(),
                requestContext("application/json", [outputs: ["other"]]))

        then:
        TypedClientErrorException e = thrown()
        e.response.status == 400
        e.type == "https://www.opengis.net/def/exceptions/ogcapi-processes-1/1.0/invalid-query-parameter-value"
    }

    static final byte[] STORED = (0..99).collect { (byte) it } as byte[]
    static final Instant WRITTEN = Instant.ofEpochMilli(1_781_165_928_919L)

    static final StoredContent STORED_CONTENT = ImmutableStoredContent.of(
            Path.of("job-1.json"), 100L, Optional.of(WRITTEN), { new ByteArrayInputStream(STORED) } as StoredContent.Source)
    static final String TAG = STORED_CONTENT.entityTag.value

    private static AsyncJobs.ResultDocument stored() {
        ImmutableResultDocument.of(GEO_JSON, { OutputStream out -> out.write(STORED) } as StreamingOutput)
                .withStoredContent(STORED_CONTENT)
    }

    def "a stored result document has its length, validators and accepts byte ranges"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.of(stored())

        when:
        Response response = results("*/*", [:])

        then:
        response.status == 200
        response.getHeaderString(HttpHeaders.CONTENT_LENGTH) == "100"
        response.getHeaderString("Accept-Ranges") == "bytes"
        response.entityTag.value == TAG
        response.lastModified == Date.from(WRITTEN)
        bytes(response) == STORED
    }

    def "a part of a stored result document is returned for Range '#range'"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.of(stored())

        when:
        Response response = results("*/*", [Range: range])

        then:
        response.status == 206
        response.getHeaderString("Content-Range") == contentRange
        response.getHeaderString(HttpHeaders.CONTENT_ENCODING) == "identity"
        response.getHeaderString(HttpHeaders.CONTENT_LENGTH) == length
        bytes(response) == STORED[first..last] as byte[]

        where:
        range          || contentRange       | length | first | last
        "bytes=10-19"  || "bytes 10-19/100"  | "10"   | 10    | 19
        "bytes=95-"    || "bytes 95-99/100"  | "5"    | 95    | 99
        "bytes=-3"     || "bytes 97-99/100"  | "3"    | 97    | 99
    }

    def "a range beyond a stored result document is not satisfiable"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.of(stored())

        when:
        results("*/*", [Range: "bytes=100-"])

        then:
        ClientErrorException e = thrown()
        e.response.status == 416
        e.response.getHeaderString("Content-Range") == "bytes */100"
    }

    def "the whole stored result document is returned when If-Range names another document"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.of(stored())

        when:
        Response response = results("*/*", [Range: "bytes=10-19", "If-Range": '"another"'])

        then:
        response.status == 200
        response.getHeaderString(HttpHeaders.CONTENT_LENGTH) == "100"
        bytes(response) == STORED
    }

    def "a part is returned when If-Range names the stored result document"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.of(stored())

        when:
        Response response = results("*/*", [Range: "bytes=10-19", "If-Range": "\"${TAG}\"".toString()])

        then:
        response.status == 206
        response.getHeaderString("Content-Range") == "bytes 10-19/100"
    }

    def "a stored result document that the client has is not modified"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.of(stored())

        when:
        Response response = results("*/*", ["If-None-Match": "\"${TAG}\"".toString()])

        then:
        response.status == 304
    }

    def "the reason of a failure accepts no byte ranges"() {
        given:
        jobs.getResultDocument("job-1") >> Optional.of(stored().withStatus(422))

        when:
        Response response = results("*/*", [Range: "bytes=10-19"])

        then:
        response.status == 422
        response.getHeaderString("Accept-Ranges") == null
        response.getHeaderString("Content-Range") == null
    }

    private static byte[] bytes(Response response) {
        def out = new ByteArrayOutputStream()
        ((StreamingOutput) response.entity).write(out)
        out.toByteArray()
    }

    private ApiRequestContext requestContext(String accept, Map<String, Object> typedValues) {
        QueryParameterSet parameters = Stub() {
            getTypedValues() >> typedValues
        }
        Stub(ApiRequestContext) {
            getRequest() >> Optional.of(request(accept))
            getMediaType() >> JobResultsFormatAny.MEDIA_TYPE
            getAlternateMediaTypes() >> []
            getLanguage() >> Optional.empty()
            getQueryParameterSet() >> parameters
        }
    }

    private Response results(String accept) {
        results(accept, [:])
    }

    private Response results(String accept, Map<String, String> headers) {
        ApiRequestContext requestContext = Stub() {
            getRequest() >> Optional.of(request(accept, headers))
            getMediaType() >> JobResultsFormatAny.MEDIA_TYPE
            getAlternateMediaTypes() >> []
            getLanguage() >> Optional.empty()
        }
        handler.handle(Query.RESULTS, new ImmutableQueryInputResults.Builder().jobId("job-1").build(), requestContext)
    }

    private static ContainerRequest request(String accept) {
        request(accept, [:])
    }

    private static ContainerRequest request(String accept, Map<String, String> headers) {
        def request = new ContainerRequest(
                URI.create("http://localhost/"),
                URI.create("http://localhost/api/jobs/job-1/results"),
                "GET",
                null,
                new MapPropertiesDelegate(),
                null)
        request.header(HttpHeaders.ACCEPT, accept)
        headers.each { name, value -> request.header(name, value) }
        request
    }
}
