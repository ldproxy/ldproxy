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
 *     processes:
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
   * @langEn Specifies which collections, stored queries, processes and skills should be included in
   *     the MCP schema.
   * @langDe Gibt an, welche Collections, Stored Queries, Prozesse und Skills ins MCP-Schema
   *     übernommen werden sollen.
   * @default []
   * @since v4.6
   */
  Optional<McpIncludeExclude> getIncluded();

  /**
   * @langEn Specifies which collections, stored queries, processes and skills should be excluded
   *     from the MCP schema.
   * @langDe Gibt an, welche Collections, Stored Queries, Prozesse und Skills vom MCP-Schema
   *     ausgeschlossen werden sollen.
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
   * @since v5.0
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
   * @since v5.0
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
   * @since v5.0
   */
  Optional<Boolean> getGeometryByDefault();

  /**
   * @langEn The tools for the features of the collections. With `PER_COLLECTION`, each collection
   *     is a tool `collection_{collectionId}` whose arguments include the queryables of the
   *     collection. With `GENERIC`, there are two tools for all collections: `collection_query`
   *     with the collection as an argument, which accepts each queryable of the collection as an
   *     argument of its own, and `collection_describe`, which returns the description of a
   *     collection, its queryables and the properties that are left out by default. This keeps the
   *     tool definitions small for APIs with several collections; an agent then asks for the
   *     properties of a collection when it needs them. The option `filterOnlyQueryables` has no
   *     effect with `GENERIC`. Only on the level of the API.
   * @langDe Die Tools für die Features der Collections. Mit `PER_COLLECTION` ist jede Collection
   *     ein Tool `collection_{collectionId}`, dessen Argumente die Queryables der Collection
   *     umfassen. Mit `GENERIC` gibt es zwei Tools für alle Collections: `collection_query` mit der
   *     Collection als Argument, das jedes Queryable der Collection als eigenes Argument
   *     akzeptiert, und `collection_describe`, das die Beschreibung einer Collection, ihre
   *     Queryables und die standardmäßig ausgelassenen Eigenschaften liefert. Das hält die
   *     Tool-Definitionen bei APIs mit mehreren Collections klein; ein Agent fragt die
   *     Eigenschaften einer Collection dann ab, wenn er sie benötigt. Die Option
   *     `filterOnlyQueryables` hat mit `GENERIC` keine Wirkung. Nur auf der Ebene der API.
   * @default PER_COLLECTION
   * @since v5.0
   */
  Optional<CollectionTools> getCollectionTools();

  enum CollectionTools {
    PER_COLLECTION,
    GENERIC
  }

  /**
   * @langEn The maximum size of a tool result, in characters of its JSON text. A larger result is
   *     not returned: the call fails with a message that states the size of the result and the
   *     number of features, suggests how to ask for less, and links the result in the HTTP API, if
   *     possible as one document. This protects clients whose model has a limited context, for
   *     example from thousands of features with their geometries. Without a value, the size is not
   *     limited.
   * @langDe Die maximale Größe eines Tool-Ergebnisses in Zeichen seines JSON-Texts. Ein größeres
   *     Ergebnis wird nicht zurückgegeben: Der Aufruf schlägt mit einer Meldung fehl, die die Größe
   *     des Ergebnisses und die Anzahl der Features nennt, Hinweise gibt, wie weniger abgefragt
   *     werden kann, und auf das Ergebnis in der HTTP-API verweist, wenn möglich als ein Dokument.
   *     Das schützt Clients, deren Modell einen begrenzten Kontext hat, zum Beispiel vor Tausenden
   *     von Features mit ihren Geometrien. Ohne Wert ist die Größe nicht begrenzt.
   * @default null
   * @since v5.0
   */
  Optional<Integer> getMaxResultSize();

  /**
   * @langEn Origins of web pages, in addition to the origin of the API itself, whose scripts may
   *     send requests to the MCP endpoint, for example `https://app.example.com`. A port can be
   *     replaced by `*`, for example `http://localhost:*`; `*` alone allows all origins. A request
   *     with the header `Origin` of another web page is rejected with status 403, as the MCP
   *     specification requires to protect against DNS rebinding. Requests without the header, as
   *     sent by clients that are not web pages, are not affected.
   * @langDe Origins von Webseiten, zusätzlich zum Origin der API selbst, deren Skripte Anfragen an
   *     den MCP-Endpunkt senden dürfen, zum Beispiel `https://app.example.com`. Ein Port kann durch
   *     `*` ersetzt werden, zum Beispiel `http://localhost:*`; `*` allein erlaubt alle Origins.
   *     Eine Anfrage mit dem Header `Origin` einer anderen Webseite wird mit Status 403 abgelehnt,
   *     wie es die MCP-Spezifikation zum Schutz vor DNS-Rebinding verlangt. Anfragen ohne den
   *     Header, wie sie Clients senden, die keine Webseiten sind, sind nicht betroffen.
   * @default []
   * @since v5.0
   */
  List<String> getAllowedOrigins();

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
        .allowedOrigins(
            Stream.concat(
                    ((McpConfiguration) source).getAllowedOrigins().stream(),
                    getAllowedOrigins().stream())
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

    /**
     * @langEn List of process ids or titles to be included or excluded, `*` includes all processes.
     *     Only processes that can be executed synchronously are tools, and only if they are
     *     included: without an entry in `included`, no process is a tool. A tool call executes the
     *     process like a request to its execution endpoint and requires the same permissions.
     * @langDe Liste der Prozess-Ids oder -Titel, die eingeschlossen oder ausgeschlossen werden
     *     sollen, `*` schließt alle Prozesse ein. Nur Prozesse, die synchron ausgeführt werden
     *     können, sind Tools, und nur, wenn sie eingeschlossen sind: ohne einen Eintrag in
     *     `included` ist kein Prozess ein Tool. Ein Tool-Aufruf führt den Prozess wie eine Anfrage
     *     an seinen Ausführungs-Endpunkt aus und erfordert dieselben Berechtigungen.
     * @default []
     * @since v5.0
     */
    List<String> getProcesses();

    /**
     * @langEn List of skill names to be included or excluded, `*` includes all skills. A skill is a
     *     directory `resources/skills/{apiId}/{name}` in the store with a file `SKILL.md` in the
     *     Agent Skills format (a frontmatter with `name` and `description`, then Markdown) and
     *     optional reference files. Each skill is a tool `skill_{name}` that returns the text of
     *     `SKILL.md` or of a reference file; its description is the `description` of the skill.
     *     Without an entry in `included`, all skills of the API are tools.
     * @langDe Liste der Skill-Namen, die eingeschlossen oder ausgeschlossen werden sollen, `*`
     *     schließt alle Skills ein. Ein Skill ist ein Verzeichnis `resources/skills/{apiId}/{name}`
     *     im Store mit einer Datei `SKILL.md` im Format der Agent Skills (ein Frontmatter mit
     *     `name` und `description`, dann Markdown) und optionalen Referenzdateien. Jeder Skill ist
     *     ein Tool `skill_{name}`, das den Text von `SKILL.md` oder einer Referenzdatei liefert;
     *     seine Beschreibung ist die `description` des Skills. Ohne einen Eintrag in `included`
     *     sind alle Skills der API Tools.
     * @default []
     * @since v5.0
     */
    List<String> getSkills();
  }

  abstract class Builder extends ExtensionConfiguration.Builder {}

  @Override
  default Builder getBuilder() {
    return new ImmutableMcpConfiguration.Builder();
  }
}
