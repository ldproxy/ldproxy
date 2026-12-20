/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.domain;

import java.net.URI;
import java.util.Optional;
import org.immutables.value.Value;

/**
 * An entry of the AI catalog ({@code /.well-known/ai-catalog.json}): an AI artifact that is
 * retrieved from a URL, e.g. the server card of an MCP server.
 */
@Value.Immutable
public interface AiCatalogEntry {

  /**
   * @return the identifier of the artifact, e.g. {@code urn:air:example.com:mcp:weather}
   */
  String getIdentifier();

  /**
   * @return the human-readable name of the artifact in the catalog, e.g. the title of the API
   */
  Optional<String> getDisplayName();

  /**
   * @return the media type of the artifact, e.g. {@code application/mcp-server-card+json}
   */
  String getType();

  /**
   * @return the URL of the artifact
   */
  URI getUrl();
}
