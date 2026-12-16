/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.domain;

import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The part of a stored document that a request asks for with the headers {@code Range} and {@code
 * If-Range} (RFC 9110, sections 13.1.5 and 14), and the response with it.
 *
 * <p>One byte range is supported. A request for several ranges, a range in another unit or a header
 * that is not valid gets the whole document, as RFC 9110 allows a server to ignore the header.
 */
public final class ByteRanges {

  private static final String UNIT = "bytes";
  private static final String HEADER_ACCEPT_RANGES = "Accept-Ranges";
  private static final String HEADER_CONTENT_RANGE = "Content-Range";
  private static final Pattern RANGE = Pattern.compile("(\\d*)-(\\d*)");

  private ByteRanges() {}

  /** What a request asks for: the whole document, a part of it, or a range beyond it. */
  static final class Requested {

    private enum Kind {
      WHOLE,
      PART,
      UNSATISFIABLE
    }

    private final Kind kind;
    private final long first;
    private final long last;

    private Requested(Kind kind, long first, long last) {
      this.kind = kind;
      this.first = first;
      this.last = last;
    }

    static Requested whole() {
      return new Requested(Kind.WHOLE, 0, 0);
    }

    // the bytes from first to last, both included and counted from 0
    static Requested part(long first, long last) {
      return new Requested(Kind.PART, first, last);
    }

    static Requested unsatisfiable() {
      return new Requested(Kind.UNSATISFIABLE, 0, 0);
    }

    boolean isPart() {
      return kind == Kind.PART;
    }

    boolean isUnsatisfiable() {
      return kind == Kind.UNSATISFIABLE;
    }

    long first() {
      return first;
    }

    long length() {
      return last - first + 1;
    }

    String contentRange(long size) {
      return isPart()
          ? "%s %d-%d/%d".formatted(UNIT, first, last, size)
          : "%s */%d".formatted(UNIT, size);
    }

    @Override
    public boolean equals(Object other) {
      return other instanceof Requested that
          && kind == that.kind
          && first == that.first
          && last == that.last;
    }

    @Override
    public int hashCode() {
      return Objects.hash(kind, first, last);
    }

    @Override
    public String toString() {
      return isPart() ? "%s %d-%d".formatted(kind, first, last) : kind.toString();
    }
  }

  /**
   * The response with the stored document, or with the part of it that the request asks for.
   *
   * <p>The caller has evaluated the preconditions of the request with the entity tag and the time
   * of the document, and prepared the success response with them as caching headers and with its
   * media type.
   *
   * @param requestContext the request
   * @param content the stored document
   * @param success the success response, without entity
   * @return the response: 200 with the whole document or 206 with a part
   * @throws ClientErrorException 416, when the range is beyond the document
   */
  public static Response response(
      ApiRequestContext requestContext, StoredContent content, Response.ResponseBuilder success) {
    long size = content.getSize();
    Requested requested =
        ifRangeHolds(
                header(requestContext, "If-Range"),
                content.getEntityTag().getValue(),
                content.getLastModified())
            ? of(header(requestContext, "Range"), size)
            : Requested.whole();

    if (requested.isPart()) {
      return success
          .status(Response.Status.PARTIAL_CONTENT)
          .header(HEADER_ACCEPT_RANGES, UNIT)
          .header(HEADER_CONTENT_RANGE, requested.contentRange(size))
          .header(HttpHeaders.CONTENT_LENGTH, requested.length())
          // the bytes of a part are those of the stored document that Content-Range names; the
          // response compression of the server leaves a response with a content coding as is
          .header(HttpHeaders.CONTENT_ENCODING, "identity")
          .entity(content.part(requested.first(), requested.length()))
          .build();
    }
    if (requested.isUnsatisfiable()) {
      // an error with a body, as every error of the API; without one, the server would replace
      // the response, Content-Range included
      throw new ClientErrorException(
          "The requested range is beyond the document of %d bytes.".formatted(size),
          Response.status(Response.Status.REQUESTED_RANGE_NOT_SATISFIABLE)
              .header(HEADER_ACCEPT_RANGES, UNIT)
              .header(HEADER_CONTENT_RANGE, requested.contentRange(size))
              .build());
    }
    return whole(content, success).header(HEADER_ACCEPT_RANGES, UNIT).build();
  }

  /**
   * The success response with the whole stored document and its length, without byte ranges, e.g.
   * for a document that can be fetched only once.
   *
   * @param content the stored document
   * @param success the success response, without entity
   * @return the success response with the document
   */
  public static Response.ResponseBuilder whole(
      StoredContent content, Response.ResponseBuilder success) {
    return success.header(HttpHeaders.CONTENT_LENGTH, content.getSize()).entity(content.whole());
  }

  /**
   * The operation that returns a stored document, with the response with a part of it and the error
   * of a range beyond it.
   *
   * @param operation the GET operation of the document
   * @param headers the headers of the operation, among them those of byte ranges
   * @return the operation with the responses 206 and 416
   */
  public static ApiOperation withRanges(ApiOperation operation, List<ApiHeader> headers) {
    ApiResponse partialContent =
        new ImmutableApiResponse.Builder()
            .statusCode(ApiOperation.STATUS_206)
            .description("A part of the document, as requested with the header `Range`.")
            .headers(
                headers.stream()
                    .filter(ApiHeader::isResponseHeader)
                    .filter(
                        header -> header.getResponseStatusCodes().contains(ApiOperation.STATUS_206))
                    .toList())
            .content(operation.getSuccess().map(ApiResponse::getContent).orElse(Map.of()))
            .build();

    return new ImmutableApiOperation.Builder()
        .from(operation)
        .addAdditionalResponses(partialContent)
        .addErrorStatusCodes(Response.Status.REQUESTED_RANGE_NOT_SATISFIABLE.getStatusCode())
        .build();
  }

  static Requested of(Optional<String> range, long size) {
    if (range.isEmpty()) {
      return Requested.whole();
    }
    String value = range.get().trim();
    int equals = value.indexOf('=');
    if (equals < 0 || !UNIT.equalsIgnoreCase(value.substring(0, equals).trim())) {
      return Requested.whole();
    }
    Matcher matcher = RANGE.matcher(value.substring(equals + 1).trim());
    if (!matcher.matches() || matcher.group(1).isEmpty() && matcher.group(2).isEmpty()) {
      return Requested.whole();
    }
    return matcher.group(1).isEmpty()
        ? suffix(number(matcher.group(2)), size)
        : range(
            number(matcher.group(1)),
            matcher.group(2).isEmpty() ? Optional.empty() : Optional.of(number(matcher.group(2))),
            size);
  }

  // the last bytes of the document
  private static Requested suffix(long length, long size) {
    if (length == 0 || size == 0) {
      return Requested.unsatisfiable();
    }
    return Requested.part(Math.max(0, size - length), size - 1);
  }

  // the bytes from first to last, or to the end of the document
  private static Requested range(long first, Optional<Long> last, long size) {
    // a last position before the first one makes the header invalid
    if (last.isPresent() && last.get() < first) {
      return Requested.whole();
    }
    if (first >= size) {
      return Requested.unsatisfiable();
    }
    return Requested.part(first, Math.min(last.orElse(size - 1), size - 1));
  }

  /*
   * Whether the range applies to the stored document: without If-Range, or when it names the
   * entity tag or the time of the stored document. Otherwise the client holds a part of another
   * document and gets the whole current one.
   */
  static boolean ifRangeHolds(
      Optional<String> ifRange, String entityTag, Optional<Instant> lastModified) {
    if (ifRange.isEmpty()) {
      return true;
    }
    String value = ifRange.get().trim();
    if (value.startsWith("W/")) {
      // a weak entity tag never matches (RFC 9110, section 13.1.5)
      return false;
    }
    if (value.startsWith("\"")) {
      return value.equals("\"" + entityTag + "\"");
    }
    if (lastModified.isEmpty()) {
      return false;
    }
    try {
      long seconds =
          ZonedDateTime.parse(
                  value, DateTimeFormatter.RFC_1123_DATE_TIME.withLocale(Locale.ENGLISH))
              .toEpochSecond();
      return seconds == lastModified.get().getEpochSecond();
    } catch (DateTimeParseException e) {
      return false;
    }
  }

  private static Optional<String> header(ApiRequestContext requestContext, String name) {
    return requestContext
        .getRequest()
        .filter(ContainerRequestContext.class::isInstance)
        .map(request -> ((ContainerRequestContext) request).getHeaderString(name))
        .filter(value -> !value.isBlank());
  }

  // a position beyond any document, too large for a long, is the largest long
  private static long number(String digits) {
    try {
      return Long.parseLong(digits);
    } catch (NumberFormatException e) {
      return Long.MAX_VALUE;
    }
  }
}
