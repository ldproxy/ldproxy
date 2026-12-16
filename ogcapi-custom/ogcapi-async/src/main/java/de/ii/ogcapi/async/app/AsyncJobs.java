/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.async.app;

import de.ii.ogcapi.common.domain.async.OgcApiJobStatus;
import de.ii.ogcapi.foundation.domain.StoredContent;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.StreamingOutput;
import java.util.Map;
import java.util.Optional;
import org.immutables.value.Value;

public interface AsyncJobs {

  Optional<OgcApiJobStatus> getStatusInfo(String jobId);

  /**
   * The result document of a job that produced a single document instead of named outputs, see
   * {@link de.ii.ogcapi.common.domain.async.JobResultFile}.
   */
  Optional<ResultDocument> getResultDocument(String jobId);

  Map<String, Object> getResults(String jobId);

  Object getResultsSpecific(String jobId, String outputId);

  Object getResultsSpecificN(String jobId, String outputId, int index);

  /** Whether the output can have more than one value. */
  boolean isMultiValued(String jobId, String outputId);

  Optional<OgcApiJobStatus> dismissJob(String jobId);

  @Value.Immutable
  interface ResultDocument {

    @Value.Parameter
    MediaType getMediaType();

    @Value.Parameter
    StreamingOutput getContent();

    /** The HTTP status of the response, e.g. of a rejected transaction. */
    @Value.Default
    default int getStatus() {
      return 200;
    }

    /** The file extension of the document, for the name of a download. */
    Optional<String> getFileExtension();

    /** The stored document, for a successful job: sent with its length and in parts. */
    Optional<StoredContent> getStoredContent();
  }
}
