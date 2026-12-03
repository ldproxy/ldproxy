/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.domain;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.xtraplatform.docs.JsonDynamicSubType;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.immutables.value.Value;

/**
 * @buildingBlock MCP
 * @examplesAll <code>
 * ```yaml
 * - buildingBlock: MCP
 *   enabled: true
 *   included:
 *     collections:
 *       - "*"
 *     queries:
 *       - "*"
 *   excluded:
 *     collections:
 *      - "collection_to_exclude"
 * ```
 * </code>
 */
@Value.Immutable
@JsonDynamicSubType(superType = ExtensionConfiguration.class, id = "MCP")
@JsonDeserialize(builder = ImmutableMcpConfiguration.Builder.class)
public interface McpConfiguration extends ExtensionConfiguration {

  /**
   * @langEn Specifies which collections and queries should be included in the MCP schema.
   * @langDe Gibt an, welche Collections und Queries ins MCP-Schema übernommen werden sollen.
   * @default []
   * @since v4.6
   */
  Optional<McpIncludeExclude> getIncluded();

  /**
   * @langEn Specifies which collections and queries should be excluded from the MCP schema.
   * @langDe Gibt an, welche Collections und Queries vom MCP-Schema ausgeschlossen werden sollen.
   * @default []
   * @since v4.6
   */
  Optional<McpIncludeExclude> getExcluded();

  /**
   * @langEn If set to `true`, the collection metadata (spatial and temporal extent, item count) is
   *     included in the textual description.
   * @langDe Wenn auf `true` gesetzt, werden die Metadaten der Sammlung (räumlicher und zeitlicher
   *     Umfang, Anzahl der Objekte) in die Textbeschreibung aufgenommen.
   * @default false
   * @since v4.7
   */
  Optional<Boolean> getAddMetadataAsText();

  /**
   * @langEn If set to `false`, the description of the API is only given in the instructions of the
   *     MCP server, not also at the end of each tool description. This keeps the tool definitions
   *     small, but clients that do not pass the instructions to the model then no longer see the
   *     description of the API.
   * @langDe Wenn auf `false` gesetzt, wird die Beschreibung der API nur in den Anweisungen
   *     (Instructions) des MCP-Servers angegeben, nicht zusätzlich am Ende jeder Tool-Beschreibung.
   *     Das hält die Tool-Definitionen klein, Clients, die die Anweisungen nicht an das Modell
   *     weitergeben, sehen die Beschreibung der API dann aber nicht mehr.
   * @default true
   * @since v4.10
   */
  Optional<Boolean> getApiDescriptionInTools();

  /**
   * @langEn Queryables that are not arguments of their own in the tools of the collections. They
   *     can still be used in the argument `filter`. This keeps the tool definitions small, for
   *     example for queryables that are rarely used on their own.
   * @langDe Queryables, die in den Tools der Collections keine eigenen Argumente sind. Sie können
   *     weiterhin im Argument `filter` verwendet werden. Das hält die Tool-Definitionen klein, zum
   *     Beispiel bei Queryables, die selten allein verwendet werden.
   * @default []
   * @since v4.10
   */
  List<String> getFilterOnlyQueryables();

  /**
   * @langEn If set to `false`, the tools of the collections return the geometry only on request:
   *     the geometry properties are added to the properties that the argument `exclude-properties`
   *     leaves out by default. A call asks for the geometry with an empty `exclude-properties` or
   *     by naming it in `properties`. Most questions do not need the geometry, which is often the
   *     largest part of a result. Requires the building block "Projections".
   * @langDe Wenn auf `false` gesetzt, liefern die Tools der Collections die Geometrie nur auf
   *     Anfrage: Die Geometrie-Eigenschaften werden zu den Eigenschaften hinzugefügt, die das
   *     Argument `exclude-properties` standardmäßig auslässt. Ein Aufruf fordert die Geometrie mit
   *     einem leeren `exclude-properties` an oder indem er sie in `properties` nennt. Die meisten
   *     Fragen benötigen die Geometrie nicht, die oft den größten Teil eines Ergebnisses ausmacht.
   *     Erfordert das Modul "Projections".
   * @default true
   * @since v4.10
   */
  Optional<Boolean> getGeometryByDefault();

  @Override
  default ExtensionConfiguration mergeInto(ExtensionConfiguration source) {
    return new ImmutableMcpConfiguration.Builder()
        .from(source)
        .from(this)
        .filterOnlyQueryables(
            Stream.concat(
                    ((McpConfiguration) source).getFilterOnlyQueryables().stream(),
                    getFilterOnlyQueryables().stream())
                .distinct()
                .toList())
        .build();
  }

  @Value.Immutable
  @JsonDeserialize(builder = ImmutableMcpIncludeExclude.Builder.class)
  interface McpIncludeExclude {

    /**
     * @langEn List of collection Ids to be included or excluded.
     * @langDe Liste der Collection-Ids, die eingeschlossen oder ausgeschlossen werden sollen.
     * @default []
     * @since v4.6
     */
    List<String> getCollections();

    /**
     * @langEn List of stored query Ids to be included or excluded.
     * @langDe Liste der Stored-Query-Ids, die eingeschlossen oder ausgeschlossen werden sollen.
     * @default []
     * @since v4.6
     */
    List<String> getQueries();
  }

  abstract class Builder extends ExtensionConfiguration.Builder {}

  @Override
  default Builder getBuilder() {
    return new ImmutableMcpConfiguration.Builder();
  }
}
