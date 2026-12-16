/*
 * Copyright 2024 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.processes.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.ii.ogcapi.common.domain.async.JobContextAsync;
import de.ii.ogcapi.common.domain.async.OgcApiJobStatus.EntityType;
import de.ii.ogcapi.processes.domain.model.OgcExecute;
import de.ii.ogcapi.processes.domain.model.ProcessData;
import de.ii.ogcapi.processes.domain.model.ProcessJobOptions;
import de.ii.xtraplatform.xtralink.domain.ImmutableJobDefinition;
import de.ii.xtraplatform.xtralink.domain.JobDefinition;
import de.ii.xtraplatform.xtralink.domain.JobInputs;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.immutables.value.Value;

@Value.Immutable
public interface OapJob extends JobInputs {

  String KIND = "oap";
  String LABEL = "OGC API Processes";

  static String kind(String... parts) {
    return String.join(":", KIND, String.join(":", parts));
  }

  /**
   * The kind of the partial job of a step: a step of the process, e.g. {@code execute}, becomes
   * {@code oap:{processId}:execute}; a step with a colon is the kind of a job of another processor,
   * e.g. {@code feature-query:execute}, and is used as it is.
   */
  static String partialKind(String processId, String step) {
    return step.contains(":") ? step : kind(processId, step);
  }

  static String processId(String jobKind) {
    if (!jobKind.startsWith(KIND + ":")) {
      throw new IllegalArgumentException("Invalid job kind for OapJob: " + jobKind);
    }
    return jobKind.substring(KIND.length() + 1);
  }

  // the inputs are the validated inputs of the execute request, with qualified values unwrapped
  static JobDefinition of(
      String apiId,
      ProcessData process,
      OgcExecute executeRequest,
      Map<String, Object> inputs,
      long ttlSeconds) {
    return of(apiId, process, executeRequest, ExecutionRequestContext.NONE, inputs, ttlSeconds);
  }

  static JobDefinition of(
      String apiId,
      ProcessData process,
      OgcExecute executeRequest,
      ExecutionRequestContext requestContext,
      Map<String, Object> inputs,
      long ttlSeconds) {
    ImmutableOapJob oapJob = new ImmutableOapJob.Builder().inputs(inputs).build();
    ProcessJobOptions options = process.getJob();
    List<String> partials =
        options.getPartials().stream()
            .map(partial -> partialKind(process.getId(), partial))
            .toList();
    return new ImmutableJobDefinition.Builder()
        .kind(kind(process.getId()))
        .label(LABEL)
        .description(String.format(" (Process: %s)", process.getTitle().orElse(process.getId())))
        .inputs(oapJob)
        .context(new OapJobContext(apiId, executeRequest, process.getId(), requestContext))
        .setup(options.getSetup())
        .cleanup(options.getCleanup())
        .partials(partials)
        .sequential(options.getSequential())
        .ttlSeconds((int) ttlSeconds)
        .build();
  }

  class OapJobContext extends JobContextAsync {
    public static boolean is(Map<String, Object> context) {
      return JobContextAsync.is(context) && context.containsKey("executeRequest");
    }

    public static Optional<OapJobContext> from(Map<String, Object> context, ObjectMapper mapper) {
      if (!is(context)) {
        return Optional.empty();
      }
      try {
        return Optional.ofNullable(mapper.convertValue(context, OapJobContext.class));
      } catch (Throwable e) {
        return Optional.empty();
      }
    }

    private final OgcExecute executeRequest;
    private final ExecutionRequestContext requestContext;

    public OapJobContext(String entity, OgcExecute executeRequest, String processId) {
      this(entity, executeRequest, processId, ExecutionRequestContext.NONE);
    }

    public OapJobContext(
        String entity,
        OgcExecute executeRequest,
        String processId,
        ExecutionRequestContext requestContext) {
      super(
          entity,
          EntityType.OGC_API_PROCESSES,
          Optional.ofNullable(processId),
          executeRequest.getSubscriber());
      this.executeRequest = executeRequest;
      this.requestContext = requestContext;
    }

    public OgcExecute getExecuteRequest() {
      return executeRequest;
    }

    // the member ExecutionRequestContext.JOB_CONTEXT_MEMBER of the context of the job
    public ExecutionRequestContext getRequestContext() {
      return requestContext;
    }
  }

  // the JSON of the job inputs is the object of the inputs; no input name is reserved, e.g. a
  // process may have an input "inputs"
  @JsonValue
  Map<String, Object> getInputs();

  @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
  static OapJob fromInputs(Map<String, Object> inputs) {
    return new ImmutableOapJob.Builder().inputs(inputs).build();
  }
}
