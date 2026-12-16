/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.processes.app

import static de.ii.ogcapi.processes.app.ProcessFixtures.input
import static de.ii.ogcapi.processes.app.ProcessFixtures.output
import static de.ii.ogcapi.processes.app.ProcessFixtures.process
import static de.ii.ogcapi.processes.app.ProcessFixtures.schema
import static de.ii.ogcapi.processes.domain.model.OgcProcessSummary.JobControlOptions.ASYNC_EXECUTE
import static de.ii.ogcapi.processes.domain.model.OgcProcessSummary.JobControlOptions.SYNC_EXECUTE

import de.ii.ogcapi.common.domain.async.AsyncCallbacks
import de.ii.ogcapi.common.domain.async.ImmutableAsyncSubscriber
import de.ii.ogcapi.common.domain.async.JobContextAsync
import de.ii.ogcapi.common.domain.async.JobFailure
import de.ii.ogcapi.foundation.domain.TypedClientErrorException
import de.ii.ogcapi.foundation.domain.UpstreamErrorException
import de.ii.ogcapi.foundation.infra.json.SchemaValidatorImpl
import de.ii.ogcapi.processes.domain.model.ImmutableOgcExecute
import de.ii.ogcapi.processes.domain.model.ImmutableOgcSchema
import de.ii.ogcapi.processes.domain.model.ImmutableProcessJobOptions
import de.ii.ogcapi.processes.domain.model.ProcessData
import de.ii.ogcapi.processes.domain.model.Property.Type
import de.ii.xtralink.jobs.Identifiers.Status
import de.ii.xtralink.jobs.Job
import de.ii.xtralink.jobs.JobProgress
import de.ii.xtraplatform.base.domain.Jackson
import de.ii.xtraplatform.xtralink.domain.JobDefinition
import de.ii.xtraplatform.xtralink.domain.Jobs
import jakarta.ws.rs.WebApplicationException
import java.util.concurrent.CompletableFuture
import spock.lang.Specification

class ProcessesExecutorImplSpec extends Specification {

    ProcessData testProcess = process([SYNC_EXECUTE, ASYNC_EXECUTE],
            [
                    count : input(schema(Type.INTEGER)),
                    labels: input(schema(Type.STRING), 0, 2),
                    bbox  : input(new ImmutableOgcSchema.Builder().type(Type.OBJECT).format("ogc-bbox").build(), 0),
                    options: input(schema(Type.OBJECT), 0)
            ],
            [result: output(schema(Type.INTEGER))])

    Jobs jobs = Mock()

    ProcessesExecutorImpl executor

    def setup() {
        Jackson jackson = Stub() {
            getDefaultObjectMapper() >> Jobs.DEFAULT_MAPPER
        }
        executor = new ProcessesExecutorImpl(jackson, jobs, new SchemaValidatorImpl(), Stub(AsyncCallbacks))
    }

    def "valid inputs are accepted: #inputs"() {
        when:
        executor.executeAsync("api", testProcess, execute(inputs), 0, 3600)

        then:
        1 * jobs.push(_, _) >> job(Status.ACCEPTED, [:])

        where:
        inputs << [
                [count: 1],
                [count: 1, labels: ["a", "b"]],
                [count: [value: 1]],
                [count: 1, labels: [[value: "a"], "b"]],
                [count: 1, bbox: [bbox: [0, 0, 1, 1]]],
                [count: 1, bbox: [bbox: [0, 0, 0, 1, 1, 1]]]
        ]
    }

    def "invalid inputs are rejected before a job is created: #reason"() {
        when:
        executor.executeAsync("api", testProcess, execute(inputs), 0, 3600)

        then:
        thrown(IllegalArgumentException)
        0 * jobs.push(*_)

        where:
        reason                          | inputs
        "missing required input"        | [:]
        "unknown input"                 | [count: 1, other: 1]
        "wrong type"                    | [count: "one"]
        "wrong type in qualified value" | [count: [value: "one"]]
        "multi-valued input not array"  | [count: 1, labels: "a"]
        "too many values"               | [count: 1, labels: ["a", "b", "c"]]
        "null value in array"           | [count: 1, labels: ["a", null]]
        "bbox with 5 coordinates"       | [count: 1, bbox: [bbox: [0, 0, 1, 1, 1]]]
    }

    def "an input is validated with the schema of the current process description"() {
        given:
        ProcessData before = process([SYNC_EXECUTE, ASYNC_EXECUTE], [count: input(schema(Type.INTEGER))], [:])
        ProcessData after = process([SYNC_EXECUTE, ASYNC_EXECUTE], [count: input(schema(Type.STRING))], [:])
        jobs.push(_, _) >> job(Status.ACCEPTED, [:])
        executor.executeAsync("api", before, execute([count: 1]), 0, 3600)

        when:
        executor.executeAsync("api", after, execute([count: 1]), 0, 3600)

        then:
        thrown(IllegalArgumentException)

        when:
        executor.executeAsync("api", after, execute([count: "one"]), 0, 3600)

        then:
        1 * jobs.push(_, _) >> job(Status.ACCEPTED, [:])
    }

    def "by default the job has the single partial execute, without setup and cleanup steps"() {
        when:
        executor.executeAsync("api", testProcess, execute([count: 1]), 0, 3600)

        then:
        1 * jobs.push({ JobDefinition job ->
            job.getKind() == "oap:TestProcess" && job.getPartials() == ["oap:TestProcess:execute"]
                    && !job.isSetup() && !job.isCleanup() && !job.isSequential()
        }, _) >> job(Status.ACCEPTED, [:])
    }

    def "the job options of the process are passed on, with the partials qualified by the process"() {
        given:
        def options = new ImmutableProcessJobOptions.Builder()
                .setup(true)
                .partials(["transform", "execute"])
                .sequential(true)
                .cleanup(true)
                .build()
        def process = process([ASYNC_EXECUTE], [count: input(schema(Type.INTEGER))], [:], options)

        when:
        executor.executeAsync("api", process, execute([count: 1]), 0, 3600)

        then:
        1 * jobs.push({ JobDefinition job ->
            job.getPartials() == ["oap:TestProcess:transform", "oap:TestProcess:execute"]
                    && job.isSetup() && job.isCleanup() && job.isSequential()
        }, _) >> job(Status.ACCEPTED, [:])
    }

    def "a partial with a colon is the kind of a job of another processor and is queued as it is"() {
        given:
        def options = new ImmutableProcessJobOptions.Builder()
                .partials(["plan", "feature-query:execute", "build"])
                .sequential(true)
                .build()
        def process = process([ASYNC_EXECUTE], [count: input(schema(Type.INTEGER))], [:], options)

        when:
        executor.executeAsync("api", process, execute([count: 1]), 0, 3600)

        then:
        1 * jobs.push({ JobDefinition job ->
            job.getPartials() == ["oap:TestProcess:plan", "feature-query:execute", "oap:TestProcess:build"]
        }, _) >> job(Status.ACCEPTED, [:])
    }

    def "a process job without partials is rejected"() {
        when:
        new ImmutableProcessJobOptions.Builder().partials([]).build()

        then:
        thrown(IllegalStateException)
    }

    def "a callback is retried as often as configured at most: #requested requested, #configured configured"() {
        given:
        def subscriber = new ImmutableAsyncSubscriber.Builder()
                .successUri("https://example.com/callbacks/done")
                .maxRetries(Optional.ofNullable(requested))
                .build()
        def request = new ImmutableOgcExecute.Builder().inputs([count: 1]).subscriber(subscriber).build()

        when:
        executor.executeAsync("api", testProcess, request, configured, 3600)

        then:
        1 * jobs.push({ JobDefinition job ->
            JobContextAsync.asyncSubscriberFrom(Jobs.toMap(job.getContext()), Jobs.DEFAULT_MAPPER).get().getMaxRetries() == Optional.of(retries)
        }, _) >> job(Status.ACCEPTED, [:])

        where:
        requested | configured || retries
        null      | 3          || 3
        1         | 3          || 1
        1_000_000 | 3          || 3
        -5        | 3          || 0
        2         | 0          || 0
    }

    def "the selected outputs of a synchronous execution are returned"() {
        when:
        def results = executor.executeSync("api", testProcess, execute([count: 1], [result: [:]]), 1000)

        then:
        1 * jobs.push(_) >> job(Status.ACCEPTED, [:])
        1 * jobs.waitFor("job-1") >> CompletableFuture.completedFuture(job(Status.SUCCESSFUL, [result: 42, other: 1]))
        results == [result: 42]
    }

    def "the job receives the validated inputs: #inputs"() {
        when:
        executor.executeAsync("api", testProcess, execute(inputs), 0, 3600)

        then:
        1 * jobs.push({ JobDefinition job -> Jobs.toMap(job.getInputs()) == jobInputs }, _) >> job(Status.ACCEPTED, [:])

        where:
        inputs                                                     | jobInputs
        [count: 1]                                                 | [count: 1]
        [count: [value: 1]]                                        | [count: 1]
        [count: 1, labels: [[value: "a"], "b"]]                    | [count: 1, labels: ["a", "b"]]
        [count: 1, bbox: [bbox: [0, 0, 1, 1]]]                     | [count: 1, bbox: [bbox: [0, 0, 1, 1]]]
        [count: 1, bbox: [value: [bbox: [0, 0, 1, 1]]]]            | [count: 1, bbox: [bbox: [0, 0, 1, 1]]]
        // an object value is a qualified value (Requirement 22, NOTE 3), also if the wrapper
        // matches the object schema itself
        [count: 1, options: [value: [a: 1]]]                       | [count: 1, options: [a: 1]]
        [count: 1, options: [value: [a: 1], mediaType: 'application/json']] | [count: 1, options: [a: 1]]
        // tolerated: an object value without the wrapper
        [count: 1, options: [a: 1]]                                | [count: 1, options: [a: 1]]
    }

    def "a synchronous execution whose job #status fails"() {
        when:
        executor.executeSync("api", testProcess, execute([count: 1]), 1000)

        then:
        1 * jobs.push(_) >> job(Status.ACCEPTED, [:])
        1 * jobs.waitFor("job-1") >> CompletableFuture.completedFuture(job(status, [:], errors))
        IllegalStateException e = thrown()
        e.message == message

        where:
        status           | errors   | message
        Status.FAILED    | ["boom"] | "The execution of process 'TestProcess' ended with job status FAILED: boom"
        Status.DISMISSED | []       | "The execution of process 'TestProcess' ended with job status DISMISSED."
    }

    def "a synchronous execution whose job failed with a stated client error answers it"() {
        when:
        executor.executeSync("api", testProcess, execute([count: 1]), 1000)

        then:
        1 * jobs.push(_) >> job(Status.ACCEPTED, [:])
        1 * jobs.waitFor("job-1") >> CompletableFuture.completedFuture(
                job(Status.FAILED, JobFailure.of(422, "urn:example:invalid", "The input is invalid.").asOutputs(), ["The input is invalid."]))
        TypedClientErrorException e = thrown()
        e.response.status == 422
        e.message == "The input is invalid."
        e.type == "urn:example:invalid"
    }

    def "a synchronous execution whose job failed with a stated upstream error answers it"() {
        when:
        executor.executeSync("api", testProcess, execute([count: 1]), 1000)

        then:
        1 * jobs.push(_) >> job(Status.ACCEPTED, [:])
        1 * jobs.waitFor("job-1") >> CompletableFuture.completedFuture(
                job(Status.FAILED, JobFailure.of(502, "The external API cannot be reached.").asOutputs(), ["The external API cannot be reached."]))
        UpstreamErrorException e = thrown()
        e.response.status == 502
        e.message == "The external API cannot be reached."
    }

    def "a synchronous execution whose job failed with a stated status of no client or upstream error is unexpected: #failure.status"() {
        when:
        executor.executeSync("api", testProcess, execute([count: 1]), 1000)

        then:
        1 * jobs.push(_) >> job(Status.ACCEPTED, [:])
        1 * jobs.waitFor("job-1") >> CompletableFuture.completedFuture(
                job(Status.FAILED, [failure: failure], ["Disk full."]))
        IllegalStateException e = thrown()
        e.message == "The execution of process 'TestProcess' ended with job status FAILED: Disk full."

        where: 'as stated by a processor outside of ldproxy'
        failure << [[status: 500, detail: "Disk full."], [status: 200, detail: "Disk full."]]
    }

    def "a synchronous execution that exceeds the timeout is cancelled"() {
        when:
        executor.executeSync("api", testProcess, execute([count: 1]), 10)

        then:
        1 * jobs.push(_) >> job(Status.ACCEPTED, [:])
        1 * jobs.waitFor("job-1") >> new CompletableFuture<Job>()
        1 * jobs.cancel("job-1")
        WebApplicationException e = thrown()
        e.response.status == 504
    }

    private static def execute(Map<String, Object> inputs, Map<String, Object> outputs = null) {
        def builder = new ImmutableOgcExecute.Builder().inputs(inputs)
        if (outputs != null) {
            builder.outputSelections(outputs.collectEntries { k, v -> [(k): new de.ii.ogcapi.processes.domain.model.ImmutableOgcFormat.Builder().build()] })
        }
        builder.build()
    }

    private static Job job(Status status, Map<String, Object> outputs, List<String> errors = []) {
        new Job("job-1", "oap:TestProcess", 0L, -1L, -1L, -1L, 1000, new JobProgress(0, 1, 0, null), status, errors,
                [:], null, null, [:], outputs, Optional.empty(), Optional.empty(), [], [], Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty())
    }
}
