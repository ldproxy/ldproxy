/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app;

import de.ii.ogcapi.foundation.domain.ApiMetadata;
import de.ii.ogcapi.foundation.domain.MarkdownSupport;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The server card of the MCP server of an API (MCP extension {@code
 * io.modelcontextprotocol/server-card}, SEP-2127): identity and connection details for clients that
 * discover the server before they connect. The server is the API, not the software.
 */
final class McpServerCard {

  static final String MEDIA_TYPE = "application/mcp-server-card+json";
  static final String SCHEMA =
      "https://static.modelcontextprotocol.io/schemas/v1/server-card.schema.json";
  static final String PATH = "server-card";
  static final String TRANSPORT = "streamable-http";
  static final String DEFAULT_VERSION = "1.0.0";
  static final int MAX_TEXT = 100;

  private static final Pattern INVALID_NAMESPACE_CHARACTERS = Pattern.compile("[^a-zA-Z0-9.-]");
  private static final Pattern INVALID_NAME_CHARACTERS = Pattern.compile("[^a-zA-Z0-9._-]");
  private static final Pattern MARKDOWN_LINK = Pattern.compile("\\[([^]]*)]\\([^)]*\\)");

  private McpServerCard() {}

  /**
   * @param apiData the API
   * @param landingPageUri the URI of the landing page of the API, without a trailing slash
   * @param protocolVersions the MCP protocol versions of the server endpoint
   * @return the server card
   */
  static Map<String, Object> of(
      OgcApiDataV2 apiData, URI landingPageUri, List<String> protocolVersions) {
    Map<String, Object> card = new LinkedHashMap<>();
    card.put("$schema", SCHEMA);
    card.put("name", getName(apiData, landingPageUri));
    card.put("version", getVersion(apiData));
    card.put("description", getDescription(apiData));
    card.put("title", truncate(MarkdownSupport.singleLine(apiData.getLabel())));
    card.put("websiteUrl", landingPageUri.toString());

    Map<String, Object> remote = new LinkedHashMap<>();
    remote.put("type", TRANSPORT);
    remote.put("url", getEndpointUri(landingPageUri));
    if (!protocolVersions.isEmpty()) {
      remote.put("supportedProtocolVersions", protocolVersions);
    }
    card.put("remotes", List.of(remote));

    return card;
  }

  static String getEndpointUri(URI landingPageUri) {
    return landingPageUri + "/mcp";
  }

  static String getCardUri(URI landingPageUri) {
    return getEndpointUri(landingPageUri) + "/" + PATH;
  }

  /**
   * The name in reverse-DNS format: the host of the deployment in reverse order as the namespace,
   * the id of the API as the name, e.g. {@code net.ldproxy.bag/bag}.
   */
  static String getName(OgcApiDataV2 apiData, URI landingPageUri) {
    return getNamespace(landingPageUri)
        + "/"
        + INVALID_NAME_CHARACTERS.matcher(apiData.getId()).replaceAll("-");
  }

  /**
   * The identifier of the server card in the AI catalog, e.g. {@code
   * urn:air:bag.ldproxy.net:mcp:bag}.
   */
  static String getCatalogIdentifier(OgcApiDataV2 apiData, URI landingPageUri) {
    return "urn:air:"
        + getHost(landingPageUri)
        + ":mcp:"
        + INVALID_NAME_CHARACTERS.matcher(apiData.getId()).replaceAll("-");
  }

  private static String getNamespace(URI landingPageUri) {
    List<String> labels = new ArrayList<>(List.of(getHost(landingPageUri).split("\\.")));
    Collections.reverse(labels);
    return INVALID_NAMESPACE_CHARACTERS.matcher(String.join(".", labels)).replaceAll("-");
  }

  private static String getHost(URI landingPageUri) {
    String host = landingPageUri.getHost();
    return Objects.isNull(host) || host.isBlank() ? "localhost" : host.toLowerCase(Locale.ROOT);
  }

  /** The version of the API, as in the API definition. */
  static String getVersion(OgcApiDataV2 apiData) {
    return apiData
        .getMetadata()
        .flatMap(ApiMetadata::getVersion)
        .filter(version -> !version.isBlank())
        .orElse(DEFAULT_VERSION);
  }

  /** The first sentence of the API description as plain text, at most 100 characters. */
  static String getDescription(OgcApiDataV2 apiData) {
    String description =
        apiData
            .getDescription()
            .map(MarkdownSupport::toMarkdown)
            .map(text -> MARKDOWN_LINK.matcher(text).replaceAll("$1"))
            .filter(text -> !text.isBlank())
            .map(MarkdownSupport::firstSentence)
            .orElse(apiData.getLabel());
    return truncate(MarkdownSupport.singleLine(description));
  }

  /** At most 100 characters, cut at a word if possible. */
  static String truncate(String text) {
    if (text.length() <= MAX_TEXT) {
      return text;
    }
    String cut = text.substring(0, MAX_TEXT - 1);
    int lastSpace = cut.lastIndexOf(' ');
    if (lastSpace > MAX_TEXT / 2) {
      cut = cut.substring(0, lastSpace);
    }
    return cut.trim() + "…";
  }
}
