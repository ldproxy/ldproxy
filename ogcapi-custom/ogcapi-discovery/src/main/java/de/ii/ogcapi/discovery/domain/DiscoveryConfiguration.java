/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.domain;

import com.fasterxml.jackson.annotation.JsonMerge;
import com.fasterxml.jackson.annotation.OptBoolean;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.xtraplatform.docs.JsonDynamicSubType;
import java.util.List;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import org.immutables.value.Value;

/**
 * @buildingBlock DISCOVERY
 * @examplesAll <code>
 * ```yaml
 * - buildingBlock: DISCOVERY
 *   enabled: true
 *   robotsTxtDisallow:
 *   - /tiles
 *   robotsTxtContentSignal: 'search=yes, ai-input=yes, ai-train=no'
 *   aiCatalogEntries:
 *   - identifier: 'urn:air:example.com:weather:skill'
 *     displayName: Weather
 *     type: application/agent-skills+md
 *     url: https://example.com/skills/weather/SKILL.md
 * ```
 * </code>
 */
@Value.Immutable
@JsonDynamicSubType(superType = ExtensionConfiguration.class, id = "DISCOVERY")
@JsonDeserialize(builder = ImmutableDiscoveryConfiguration.Builder.class)
public interface DiscoveryConfiguration extends ExtensionConfiguration {

  /**
   * @default true
   */
  @Nullable
  @Override
  Boolean getEnabled();

  /**
   * @langEn Paths of the API that crawlers should not retrieve, relative to the landing page, for
   *     example `/collections/buildings/items` for the features of a collection or `/tiles` for the
   *     tiles of the dataset. Each path becomes a `Disallow` line in `robots.txt`. A path may
   *     contain `*` as a wildcard and end with `$`. Pages that should not be indexed are better
   *     marked with `noIndexEnabled` in the HTML building block: a crawler that may not retrieve a
   *     page never sees its `noindex`.
   * @langDe Pfade der API, die Crawler nicht abrufen sollen, relativ zur Landing Page, zum Beispiel
   *     `/collections/buildings/items` für die Features einer Collection oder `/tiles` für die
   *     Kacheln des Datensatzes. Jeder Pfad wird eine `Disallow`-Zeile in `robots.txt`. Ein Pfad
   *     darf `*` als Platzhalter enthalten und mit `$` enden. Seiten, die nicht indexiert werden
   *     sollen, werden besser mit `noIndexEnabled` im HTML-Baustein gekennzeichnet: ein Crawler,
   *     der eine Seite nicht abrufen darf, sieht ihr `noindex` nie.
   * @default []
   * @since v4.10
   */
  @JsonMerge(OptBoolean.FALSE)
  List<String> getRobotsTxtDisallow();

  /**
   * @langEn If set, `robots.txt` declares with a `Content-Signal` line how crawlers may use the
   *     content, for example `search=yes, ai-input=yes, ai-train=no` (see [Content
   *     Signals](https://contentsignals.org/)). Since `robots.txt` covers all APIs, only the value
   *     in the defaults of all APIs applies.
   * @langDe Sofern gesetzt, erklärt `robots.txt` mit einer `Content-Signal`-Zeile, wie Crawler die
   *     Inhalte verwenden dürfen, zum Beispiel `search=yes, ai-input=yes, ai-train=no` (siehe
   *     [Content Signals](https://contentsignals.org/)). Da `robots.txt` alle APIs umfasst, gilt
   *     nur der Wert in den Voreinstellungen für alle APIs.
   * @default null
   * @since v4.10
   */
  @Nullable
  String getRobotsTxtContentSignal();

  /**
   * @langEn Further entries of the AI catalog `/.well-known/ai-catalog.json`, for example agent
   *     skills for the APIs, each with `identifier`, `displayName`, `type` and `url` (see the [AI
   *     Catalog specification](https://github.com/Agent-Card/ai-catalog)). The catalog lists them
   *     after the server cards of the MCP servers, an entry that several APIs configure once.
   * @langDe Weitere Einträge des KI-Katalogs `/.well-known/ai-catalog.json`, zum Beispiel
   *     Agent-Skills für die APIs, jeweils mit `identifier`, `displayName`, `type` und `url` (siehe
   *     die [AI-Catalog-Spezifikation](https://github.com/Agent-Card/ai-catalog)). Der Katalog
   *     listet sie nach den Server-Cards der MCP-Server, einen Eintrag, den mehrere APIs
   *     konfigurieren, einmal.
   * @default []
   * @since v4.10
   */
  @JsonMerge(OptBoolean.FALSE)
  List<AiCatalogEntry> getAiCatalogEntries();

  abstract class Builder extends ExtensionConfiguration.Builder {}

  @Override
  default Builder getBuilder() {
    return new ImmutableDiscoveryConfiguration.Builder();
  }

  @Override
  default ExtensionConfiguration mergeInto(ExtensionConfiguration source) {
    return new ImmutableDiscoveryConfiguration.Builder()
        .from(source)
        .from(this)
        .robotsTxtDisallow(
            Stream.concat(
                    ((DiscoveryConfiguration) source).getRobotsTxtDisallow().stream(),
                    getRobotsTxtDisallow().stream())
                .distinct()
                .toList())
        .aiCatalogEntries(
            Stream.concat(
                    ((DiscoveryConfiguration) source).getAiCatalogEntries().stream(),
                    getAiCatalogEntries().stream())
                .distinct()
                .toList())
        .build();
  }
}
