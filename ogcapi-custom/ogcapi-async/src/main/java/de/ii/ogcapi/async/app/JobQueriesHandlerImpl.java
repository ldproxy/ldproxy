/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.async.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import com.google.common.collect.ImmutableMap;
import de.ii.ogcapi.async.app.AsyncJobs.ResultDocument;
import de.ii.ogcapi.async.app.format.JobResultsFormatAny;
import de.ii.ogcapi.async.app.parameter.QueryParameterOutputs;
import de.ii.ogcapi.async.domain.JobQueriesHandler;
import de.ii.ogcapi.async.domain.JobResultValuesFormatExtension;
import de.ii.ogcapi.common.domain.async.ImmutableOgcApiJobResultValues;
import de.ii.ogcapi.common.domain.async.ImmutableOgcApiJobResults;
import de.ii.ogcapi.common.domain.async.ImmutableOgcApiJobStatusInfo;
import de.ii.ogcapi.common.domain.async.JobResultsFormatExtension;
import de.ii.ogcapi.common.domain.async.JobStatusFormatExtension;
import de.ii.ogcapi.common.domain.async.OgcApiJobResultValues;
import de.ii.ogcapi.common.domain.async.OgcApiJobResults;
import de.ii.ogcapi.common.domain.async.OgcApiJobStatus;
import de.ii.ogcapi.common.domain.async.OgcApiJobStatus.EntityType;
import de.ii.ogcapi.common.domain.async.OgcApiJobStatusInfo;
import de.ii.ogcapi.common.domain.async.StatusInfoLinksGenerator;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.ByteRanges;
import de.ii.ogcapi.foundation.domain.HeaderCaching;
import de.ii.ogcapi.foundation.domain.HeaderContentDisposition;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.ImmutableLink;
import de.ii.ogcapi.foundation.domain.Link;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.QueryHandler;
import de.ii.ogcapi.foundation.domain.QueryInput;
import de.ii.ogcapi.foundation.domain.StoredContent;
import de.ii.ogcapi.foundation.domain.TypedClientErrorException;
import de.ii.ogcapi.html.domain.HtmlConfiguration;
import de.ii.xtralink.jobs.Identifiers.Status;
import de.ii.xtraplatform.base.domain.ETag;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.NotAcceptableException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.EntityTag;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.text.MessageFormat;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.glassfish.jersey.server.ContainerRequest;

@Singleton
@AutoBind
public class JobQueriesHandlerImpl implements JobQueriesHandler {

  static final String HEADER_VALUES_COUNT = "OGC-Output-Values-Count";
  static final String PROFILE_VALUES = "https://www.opengis.net/def/profile/OGC/0/ogc-values";

  private final AsyncJobs jobAccess;
  private final Map<Query, QueryHandler<? extends QueryInput>> queryHandlers;
  private final I18n i18n;

  @Inject
  public JobQueriesHandlerImpl(I18n i18n, AsyncJobs jobAccess) {
    this.i18n = i18n;
    this.jobAccess = jobAccess;

    this.queryHandlers =
        ImmutableMap.of(
            Query.JOB,
            QueryHandler.with(QueryInputJob.class, this::getJobResponse),
            Query.RESULTS,
            QueryHandler.with(QueryInputResults.class, this::getJobResultsResponse),
            Query.RESULTS_SPECIFIC,
            QueryHandler.with(QueryInputResultsSpecific.class, this::getJobResultsResponseSpecific),
            Query.RESULTS_SPECIFIC_N,
            QueryHandler.with(
                QueryInputResultsSpecificN.class, this::getJobResultsResponseSpecificN),
            Query.DISMISS,
            QueryHandler.with(QueryInputDismiss.class, this::dismissJobResponse));
  }

  @Override
  public Map<Query, QueryHandler<? extends QueryInput>> getQueryHandlers() {
    return queryHandlers;
  }

  private Response getJobResponse(QueryInputJob queryInput, ApiRequestContext requestContext) {
    OgcApi api = requestContext.getApi();
    String jobId = queryInput.getJobId();

    JobStatusFormatExtension outputFormat =
        api.getOutputFormat(
                JobStatusFormatExtension.class, requestContext.getMediaType(), Optional.empty())
            .orElseThrow(
                () ->
                    new NotAcceptableException(
                        MessageFormat.format(
                            "The requested media type ''{0}'' is not supported for this resource.",
                            requestContext.getMediaType())));

    OgcApiJobStatus statusInfo = requireJob(jobId, requestContext);

    // Requirement 115 (after
    // https://github.com/opengeospatial/ogcapi-processes/issues/620#issuecomment-5478959257 is
    // applied)
    if (statusInfo.getStatus() == Status.DISMISSED) {
      throw new NotFoundException(
          "The job has been dismissed and is no longer available: " + jobId);
    }

    List<Link> links =
        new StatusInfoLinksGenerator().generateLinks(requestContext, i18n, statusInfo);

    OgcApiJobStatusInfo statusInfoResponse =
        new ImmutableOgcApiJobStatusInfo.Builder().from(statusInfo).links(links).build();

    Date lastModified = getLastModified(queryInput);
    EntityTag etag =
        !MediaType.TEXT_HTML_TYPE.equals(outputFormat.getMediaType().type())
                || api.getData()
                    .getExtension(HtmlConfiguration.class)
                    .map(HtmlConfiguration::getSendEtags)
                    .orElse(false)
            ? ETag.from(
                statusInfoResponse, OgcApiJobStatusInfo.FUNNEL, outputFormat.getMediaType().label())
            : null;
    Response.ResponseBuilder response = evaluatePreconditions(requestContext, lastModified, etag);
    if (Objects.nonNull(response)) return response.build();

    return prepareSuccessResponse(
            requestContext,
            queryInput.getIncludeLinkHeader() ? links : null,
            HeaderCaching.of(lastModified, etag, queryInput),
            null,
            HeaderContentDisposition.of(
                String.format("%s.%s", jobId, outputFormat.getMediaType().fileExtension())),
            i18n.getLanguages())
        .entity(outputFormat.getEntity(statusInfoResponse, api, requestContext))
        .build();
  }

  private Response getJobResultsResponse(
      QueryInputResults queryInput, ApiRequestContext requestContext) {

    String jobId = queryInput.getJobId();
    requireJob(jobId, requestContext);
    Optional<ResultDocument> resultDocument = jobAccess.getResultDocument(jobId);
    if (resultDocument.isPresent()) {
      return resultDocumentResponse(requestContext, queryInput, jobId, resultDocument.get());
    }

    Map<String, Object> jobResults =
        selectOutputs(jobAccess.getResults(jobId), selectedOutputs(requestContext));

    // Requirement 34
    if (jobResults.isEmpty()) {
      return emptyResponse(requestContext, queryInput, jobId);
    }

    // only the catch-all format matched, none of the formats for job outputs is acceptable
    if (JobResultsFormatAny.MEDIA_TYPE.equals(requestContext.getMediaType())) {
      throw notAcceptable(requestContext, MediaType.APPLICATION_JSON_TYPE);
    }

    OgcApi api = requestContext.getApi();
    JobResultsFormatExtension outputFormat =
        api.getOutputFormat(
                JobResultsFormatExtension.class, requestContext.getMediaType(), Optional.empty())
            .orElseThrow(
                () ->
                    new NotAcceptableException(
                        MessageFormat.format(
                            "The requested media type ''{0}'' is not supported for this resource.",
                            requestContext.getMediaType())));

    OgcApiJobResults resultsResponse =
        new ImmutableOgcApiJobResults.Builder().additionalProperties(jobResults).build();

    Date lastModified = getLastModified(queryInput);
    EntityTag etag =
        !MediaType.TEXT_HTML_TYPE.equals(outputFormat.getMediaType().type())
                || api.getData()
                    .getExtension(HtmlConfiguration.class)
                    .map(HtmlConfiguration::getSendEtags)
                    .orElse(false)
            ? ETag.from(
                resultsResponse, OgcApiJobResults.FUNNEL, outputFormat.getMediaType().label())
            : null;
    Response.ResponseBuilder response = evaluatePreconditions(requestContext, lastModified, etag);
    if (Objects.nonNull(response)) return response.build();

    return prepareSuccessResponse(
            requestContext,
            null,
            HeaderCaching.of(lastModified, etag, queryInput),
            null,
            HeaderContentDisposition.of(
                String.format("%s.%s", jobId, outputFormat.getMediaType().fileExtension())),
            i18n.getLanguages())
        .entity(outputFormat.getEntity(resultsResponse, api, requestContext))
        .build();
  }

  private Response getJobResultsResponseSpecific(
      QueryInputResultsSpecific queryInput, ApiRequestContext requestContext) {

    String jobId = queryInput.getJobId();
    String outputId = queryInput.getOutputId();
    Optional<Response> failure = failureResponse(requestContext, queryInput, jobId);
    if (failure.isPresent()) {
      return failure.get();
    }
    Object output = jobAccess.getResultsSpecific(jobId, outputId);
    boolean multiValued = jobAccess.isMultiValued(jobId, outputId);

    // Requirement 53 D: the values of a multi-valued output
    List<Link> links =
        multiValued
            ? List.of(new ImmutableLink.Builder().href(PROFILE_VALUES).rel("profile").build())
            : null;

    return basicResponse(
        requestContext, queryInput, jobId, output, valuesCount(output, multiValued), links);
  }

  private Response getJobResultsResponseSpecificN(
      QueryInputResultsSpecificN queryInput, ApiRequestContext requestContext) {
    String jobId = queryInput.getJobId();
    String outputId = queryInput.getOutputId();
    int indexN = queryInput.getIndexN();
    Optional<Response> failure = failureResponse(requestContext, queryInput, jobId);
    if (failure.isPresent()) {
      return failure.get();
    }
    Object value = jobAccess.getResultsSpecificN(jobId, outputId, indexN);
    int count =
        valuesCount(
            jobAccess.getResultsSpecific(jobId, outputId),
            jobAccess.isMultiValued(jobId, outputId));

    return basicResponse(requestContext, queryInput, jobId, value, count, null);
  }

  // Requirement 60: the results of a failed job, also of each output, are the reason
  private Optional<Response> failureResponse(
      ApiRequestContext requestContext, QueryInput queryInput, String jobId) {
    if (requireJob(jobId, requestContext).getStatus() != Status.FAILED) {
      return Optional.empty();
    }
    return jobAccess
        .getResultDocument(jobId)
        .map(failure -> resultDocumentResponse(requestContext, queryInput, jobId, failure));
  }

  // Requirements 51 to 53: the number of values that can be retrieved for an output
  private static int valuesCount(Object output, boolean multiValued) {
    return multiValued && output instanceof List<?> values ? values.size() : 1;
  }

  private Response dismissJobResponse(
      QueryInputDismiss queryInput, ApiRequestContext requestContext) {
    OgcApi api = requestContext.getApi();
    JobStatusFormatExtension outputFormat =
        api.getOutputFormat(
                JobStatusFormatExtension.class, requestContext.getMediaType(), Optional.empty())
            .orElseThrow(
                () ->
                    new NotAcceptableException(
                        MessageFormat.format(
                            "The requested media type ''{0}'' is not supported for this resource.",
                            requestContext.getMediaType())));

    String jobId = queryInput.getJobId();
    requireJob(jobId, requestContext);
    OgcApiJobStatus statusInfo =
        jobAccess.dismissJob(jobId).orElseThrow(() -> noSuchJob(jobId, requestContext));

    // the job is removed, so there is nothing left to link
    OgcApiJobStatusInfo statusInfoResponse =
        new ImmutableOgcApiJobStatusInfo.Builder().from(statusInfo).build();

    Date lastModified = getLastModified(queryInput);
    EntityTag etag =
        !MediaType.TEXT_HTML_TYPE.equals(outputFormat.getMediaType().type())
                || api.getData()
                    .getExtension(HtmlConfiguration.class)
                    .map(HtmlConfiguration::getSendEtags)
                    .orElse(false)
            ? ETag.from(
                statusInfoResponse, OgcApiJobStatusInfo.FUNNEL, outputFormat.getMediaType().label())
            : null;
    Response.ResponseBuilder response = evaluatePreconditions(requestContext, lastModified, etag);
    if (Objects.nonNull(response)) return response.build();

    return prepareSuccessResponse(
            requestContext,
            null,
            HeaderCaching.of(lastModified, etag, queryInput),
            null,
            HeaderContentDisposition.of(
                String.format("%s.%s", jobId, outputFormat.getMediaType().fileExtension())),
            i18n.getLanguages())
        .entity(outputFormat.getEntity(statusInfoResponse, api, requestContext))
        .build();
  }

  /*** Helper methods ***/
  @SuppressWarnings("unchecked")
  private static Optional<List<String>> selectedOutputs(ApiRequestContext requestContext) {
    return Optional.ofNullable(
            requestContext.getQueryParameterSet().getTypedValues().get(QueryParameterOutputs.NAME))
        .map(value -> (List<String>) value)
        .filter(outputs -> !outputs.isEmpty());
  }

  // Requirements 45, 46 and 55: only the selected outputs, each must be one of the results
  private static Map<String, Object> selectOutputs(
      Map<String, Object> results, Optional<List<String>> outputs) {
    if (outputs.isEmpty()) {
      return results;
    }

    Map<String, Object> selected = new LinkedHashMap<>();
    for (String outputId : outputs.get()) {
      if (!results.containsKey(outputId)) {
        throw new TypedClientErrorException(
            "Invalid value for query parameter 'outputs', the results do not contain an output '%s'."
                .formatted(outputId),
            Response.Status.BAD_REQUEST,
            EntityType.OGC_API_PROCESSES
                .exceptionType("invalid-query-parameter-value")
                .orElse(null));
      }
      selected.put(outputId, results.get(outputId));
    }
    return selected;
  }

  private static List<MediaType> acceptableMediaTypes(ApiRequestContext requestContext) {
    return requestContext
        .getRequest()
        .filter(ContainerRequest.class::isInstance)
        .map(request -> ((ContainerRequest) request).getAcceptableMediaTypes())
        .orElse(List.of(MediaType.WILDCARD_TYPE));
  }

  private static NotAcceptableException notAcceptable(
      ApiRequestContext requestContext, MediaType resultMediaType) {
    return new NotAcceptableException(
        MessageFormat.format(
            "None of the requested media types {0} matches the media type of the job results: {1}.",
            acceptableMediaTypes(requestContext), resultMediaType));
  }

  private Response resultDocumentResponse(
      ApiRequestContext requestContext,
      QueryInput queryInput,
      String jobId,
      ResultDocument resultDocument) {
    if (resultDocument.getStatus() == Response.Status.OK.getStatusCode()
        && resultDocument.getStoredContent().isPresent()) {
      StoredContent stored = resultDocument.getStoredContent().get();
      Response.ResponseBuilder notModified =
          evaluatePreconditions(
              requestContext,
              stored.getLastModified().map(Date::from).orElse(null),
              stored.getEntityTag());
      if (Objects.nonNull(notModified)) {
        return notModified.build();
      }
      // a client can fetch a part of the document, e.g. to resume an interrupted download
      return ByteRanges.response(
          requestContext,
          stored,
          resultDocumentResponseBuilder(
              requestContext,
              queryInput,
              jobId,
              resultDocument,
              stored.getLastModified(),
              stored.getEntityTag()));
    }

    return resultDocumentResponseBuilder(
            requestContext, queryInput, jobId, resultDocument, Optional.empty(), null)
        .status(resultDocument.getStatus())
        .entity(resultDocument.getContent())
        .build();
  }

  // A result document is stored in one media type, its only representation; as a resource at
  // /resources/{resourceId}, it is returned whatever the client accepts.
  private Response.ResponseBuilder resultDocumentResponseBuilder(
      ApiRequestContext requestContext,
      QueryInput queryInput,
      String jobId,
      ResultDocument resultDocument,
      Optional<Instant> lastModified,
      EntityTag etag) {
    return prepareSuccessResponse(
            requestContext,
            null,
            HeaderCaching.of(lastModified.map(Date::from).orElse(null), etag, queryInput),
            null,
            HeaderContentDisposition.of(
                resultDocument
                    .getFileExtension()
                    .map(extension -> jobId + "." + extension)
                    .orElse(jobId)),
            i18n.getLanguages())
        .type(resultDocument.getMediaType());
  }

  private OgcApiJobStatus requireJob(String jobId, ApiRequestContext requestContext) {
    return jobAccess.getStatusInfo(jobId).orElseThrow(() -> noSuchJob(jobId, requestContext));
  }

  // jobs of all kinds share the job resources, so the type cannot be derived from a missing job;
  // jobs with named outputs are processes jobs
  private static TypedClientErrorException noSuchJob(
      String jobId, ApiRequestContext requestContext) {
    EntityType entityType =
        AsyncBuildingBlock.isNamedOutputsEnabled(requestContext.getApi().getData())
            ? EntityType.OGC_API_PROCESSES
            : EntityType.OGC_API_FEATURES;
    return new TypedClientErrorException(
        "No job found with job id '%s'.".formatted(jobId),
        Response.Status.NOT_FOUND,
        entityType.exceptionType("no-such-job").orElse(null));
  }

  private Response emptyResponse(
      ApiRequestContext requestContext, QueryInput queryInput, String jobId) {
    return prepareSuccessResponse(
            requestContext,
            null,
            HeaderCaching.of(null, null, queryInput),
            null,
            HeaderContentDisposition.of(jobId),
            i18n.getLanguages())
        .build();
  }

  private Response basicResponse(
      ApiRequestContext requestContext,
      QueryInput queryInput,
      String jobId,
      Object output,
      int valuesCount,
      List<Link> links) {
    OgcApi api = requestContext.getApi();
    JobResultValuesFormatExtension outputFormat =
        api.getOutputFormat(
                JobResultValuesFormatExtension.class,
                requestContext.getMediaType(),
                Optional.empty())
            .orElseThrow(
                () ->
                    new NotAcceptableException(
                        MessageFormat.format(
                            "The requested media type ''{0}'' is not supported for this resource.",
                            requestContext.getMediaType())));

    OgcApiJobResultValues valuesResponse =
        new ImmutableOgcApiJobResultValues.Builder().inlineOrRefValues(output).build();

    Date lastModified = getLastModified(queryInput);
    EntityTag etag =
        !MediaType.TEXT_HTML_TYPE.equals(outputFormat.getMediaType().type())
                || api.getData()
                    .getExtension(HtmlConfiguration.class)
                    .map(HtmlConfiguration::getSendEtags)
                    .orElse(false)
            ? ETag.from(
                valuesResponse, OgcApiJobResultValues.FUNNEL, outputFormat.getMediaType().label())
            : null;
    Response.ResponseBuilder response = evaluatePreconditions(requestContext, lastModified, etag);
    if (Objects.nonNull(response)) return response.build();

    return prepareSuccessResponse(
            requestContext,
            links,
            HeaderCaching.of(lastModified, etag, queryInput),
            null,
            HeaderContentDisposition.of(
                String.format("%s.%s", jobId, outputFormat.getMediaType().fileExtension())),
            i18n.getLanguages())
        .header(HEADER_VALUES_COUNT, valuesCount)
        .entity(outputFormat.getEntity(valuesResponse, api, requestContext))
        .build();
  }
}
