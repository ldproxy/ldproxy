/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.domain;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.net.URI;
import java.util.Optional;
import org.immutables.value.Value;

/**
 * An entry of the AI catalog ({@code /.well-known/ai-catalog.json}): an AI artifact that is
 * retrieved from a URL, e.g. the server card of an MCP server or an agent skill.
 */
@Value.Immutable
@JsonDeserialize(builder = ImmutableAiCatalogEntry.Builder.class)
public interface AiCatalogEntry {

  /**
   * @langEn The identifier of the artifact, a URN according to the AI Catalog specification, for
   *     example `urn:air:example.com:weather:skill`.
   * @langDe Der Identifikator des Artefakts, ein URN nach der AI-Catalog-Spezifikation, zum
   *     Beispiel `urn:air:example.com:weather:skill`.
   * @since v4.10
   */
  String getIdentifier();

  /**
   * @langEn The name of the artifact for humans, for example the title of an API.
   * @langDe Der Name des Artefakts für Menschen, zum Beispiel der Titel einer API.
   * @default null
   * @since v4.10
   */
  Optional<String> getDisplayName();

  /**
   * @langEn The media type of the artifact, for example `application/agent-skills+md` for an agent
   *     skill in a Markdown file.
   * @langDe Der Medientyp des Artefakts, zum Beispiel `application/agent-skills+md` für einen
   *     Agent-Skill in einer Markdown-Datei.
   * @since v4.10
   */
  String getType();

  /**
   * @langEn The URL of the artifact.
   * @langDe Die URL des Artefakts.
   * @since v4.10
   */
  URI getUrl();
}
