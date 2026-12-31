/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.discovery.domain.ImmutableDiscoveryConfiguration;
import de.ii.ogcapi.foundation.domain.ApiBuildingBlock;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * @title Discovery
 * @langEn Resources at the root of the deployment that help crawlers, AI agents and catalogs to
 *     find and use the APIs: an API catalog, an AI catalog, `robots.txt`, `llms.txt` and
 *     `sitemap.xml`.
 * @langDe Ressourcen im Wurzelverzeichnis des Deployments, mit denen Crawler, KI-Agenten und
 *     Kataloge die APIs finden und nutzen können: ein API-Katalog, ein KI-Katalog, `robots.txt`,
 *     `llms.txt` und `sitemap.xml`.
 * @scopeEn The resources describe all APIs of the deployment for which this building block is
 *     enabled:
 *     <p><code>
 * - `/.well-known/api-catalog`: the API catalog according to [RFC
 *     9727](https://www.rfc-editor.org/rfc/rfc9727), a linkset with the landing page, the API
 *     definition and the API documentation of each API and, if enabled, its stored queries,
 *     processes and MCP server, with a link to the server card of the MCP server. The API overview
 *     and the landing pages link to it with the link relation `api-catalog`.
 * - `/.well-known/ai-catalog.json`: the AI catalog according to the [AI Catalog
 *     specification](https://github.com/Agent-Card/ai-catalog) (version 0.9), with the server card
 *     of the MCP server of each API with the building block [MCP](mcp.md) enabled. MCP clients find
 *     the MCP servers of a host this way. The API overview and the landing pages of these APIs link
 *     to it with the link relation `ai-catalog`. Further entries, for example agent skills, are
 *     configured with `aiCatalogEntries`. Without an MCP server and without a configured entry,
 *     there is no AI catalog.
 * - `/robots.txt`: allows crawlers to retrieve everything except the paths that an API excludes
 *     with `robotsTxtDisallow`, and points to the sitemap, if there is one.
 * - `/llms.txt`: the APIs in Markdown according to [llmstxt.org](https://llmstxt.org/), with their
 *     descriptions, the implemented standards, the same links as in the API catalog and the
 *     collections, plus general hints how to use the APIs; linked from the API overview.
 * - `/sitemap.xml`: the HTML pages that search engines may index: the landing page, the
 *     collections, each collection and, if enabled, the stored queries and the processes of every
 *     API with `noIndexEnabled: false` in the HTML
 *     building block, and the API overview, if the HTML defaults of all APIs set it as well. If no
 *     API may be indexed, there is no sitemap.
 *     </code>
 *     <p>A file `robots.txt`, `llms.txt`, `sitemap.xml` or `ai-catalog.json` in the directory
 *     `root-resources` of the resource store replaces the generated resource.
 *     <p>If the external URL of the deployment has a path, for example `https://example.com/apis/`,
 *     the resources are published below it, e.g. `https://example.com/apis/robots.txt`. Crawlers
 *     and agents look for them at the root of the host, so the reverse proxy should forward
 *     `/robots.txt`, `/llms.txt`, `/sitemap.xml`, `/.well-known/api-catalog` and
 *     `/.well-known/ai-catalog.json` to these paths.
 *     <p>Agents that find the APIs this way read them best in a compact form. It is therefore
 *     recommended to enable the building block [Markdown](markdown.md) as well: agents that request
 *     `text/markdown` then receive the API overview, the landing pages and the collections in
 *     Markdown.
 * @scopeDe Die Ressourcen beschreiben alle APIs des Deployments, für die dieser Baustein aktiviert
 *     ist:
 *     <p><code>
 * - `/.well-known/api-catalog`: der API-Katalog nach [RFC
 *     9727](https://www.rfc-editor.org/rfc/rfc9727), ein Linkset mit der Landing Page, der
 *     API-Definition und der API-Dokumentation jeder API und, sofern aktiviert, ihren
 *     gespeicherten Abfragen, Prozessen und ihrem MCP-Server, mit einem Link auf die Server-Card
 *     des MCP-Servers. Die API-Übersicht und die Landing Pages verweisen mit der Link-Relation
 *     `api-catalog` darauf.
 * - `/.well-known/ai-catalog.json`: der KI-Katalog nach der
 *     [AI-Catalog-Spezifikation](https://github.com/Agent-Card/ai-catalog) (Version 0.9), mit der
 *     Server-Card des MCP-Servers jeder API, für die der Baustein [MCP](mcp.md) aktiviert ist. MCP-Clients finden
 *     so die MCP-Server eines Hosts. Die API-Übersicht und die Landing Pages dieser APIs verweisen
 *     mit der Link-Relation `ai-catalog` darauf. Weitere Einträge, zum Beispiel Agent-Skills,
 *     werden mit `aiCatalogEntries` konfiguriert. Ohne MCP-Server und ohne konfigurierten Eintrag
 *     gibt es keinen KI-Katalog.
 * - `/robots.txt`: erlaubt Crawlern, alles abzurufen, außer den Pfaden, die eine API mit
 *     `robotsTxtDisallow` ausschließt, und verweist auf die Sitemap, sofern es eine gibt.
 * - `/llms.txt`: die APIs in Markdown nach [llmstxt.org](https://llmstxt.org/), mit ihren
 *     Beschreibungen, den implementierten Standards, denselben Links wie im API-Katalog und den
 *     Collections, sowie allgemeinen Hinweisen zur Nutzung der APIs; verlinkt aus der
 *     API-Übersicht.
 * - `/sitemap.xml`: die HTML-Seiten, die Suchmaschinen indexieren dürfen: die Landing Page, die
 *     Collections, jede Collection und, sofern aktiviert, die gespeicherten Abfragen und die Prozesse
 *     jeder API mit `noIndexEnabled: false` im HTML-Baustein, und
 *     die API-Übersicht, sofern die HTML-Voreinstellungen aller APIs dies ebenfalls setzen. Darf
 *     keine API indexiert werden, gibt es keine Sitemap.
 *     </code>
 *     <p>Eine Datei `robots.txt`, `llms.txt`, `sitemap.xml` oder `ai-catalog.json` im Verzeichnis
 *     `root-resources` des Ressourcen-Speichers ersetzt die generierte Ressource.
 *     <p>Hat die externe URL des Deployments einen Pfad, zum Beispiel `https://example.com/apis/`,
 *     werden die Ressourcen darunter veröffentlicht, z.B. `https://example.com/apis/robots.txt`.
 *     Crawler und Agenten suchen sie im Wurzelverzeichnis des Hosts, daher sollte der Reverse Proxy
 *     `/robots.txt`, `/llms.txt`, `/sitemap.xml`, `/.well-known/api-catalog` und
 *     `/.well-known/ai-catalog.json` an diese Pfade weiterleiten.
 *     <p>Agenten, die die APIs auf diesem Weg finden, lesen sie am besten in einer kompakten Form.
 *     Es wird daher empfohlen, auch den Baustein [Markdown](markdown.md) zu aktivieren: Agenten,
 *     die `text/markdown` anfordern, erhalten dann die API-Übersicht, die Landing Pages und die
 *     Collections in Markdown.
 * @ref:cfg {@link de.ii.ogcapi.discovery.domain.DiscoveryConfiguration}
 * @ref:cfgProperties {@link de.ii.ogcapi.discovery.domain.ImmutableDiscoveryConfiguration}
 */
@Singleton
@AutoBind
public class DiscoveryBuildingBlock implements ApiBuildingBlock {

  @Inject
  public DiscoveryBuildingBlock() {}

  @Override
  public ExtensionConfiguration getDefaultConfiguration() {
    return new ImmutableDiscoveryConfiguration.Builder().enabled(true).build();
  }
}
