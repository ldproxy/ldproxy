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
 *     find and use the APIs: an API catalog, `robots.txt` and `llms.txt`.
 * @langDe Ressourcen im Wurzelverzeichnis des Deployments, mit denen Crawler, KI-Agenten und
 *     Kataloge die APIs finden und nutzen können: ein API-Katalog, `robots.txt` und `llms.txt`.
 * @scopeEn The resources describe all APIs of the deployment for which this building block is
 *     enabled:
 *     <p><code>
 * - `/.well-known/api-catalog`: the API catalog according to [RFC
 *     9727](https://www.rfc-editor.org/rfc/rfc9727), a linkset with the landing page, the API
 *     definition and the API documentation of each API and, if enabled, its stored queries,
 *     processes and MCP server. The API overview and the landing pages link to it with the link
 *     relation `api-catalog`.
 * - `/robots.txt`: allows crawlers to retrieve everything except the paths that an API excludes
 *     with `robotsTxtDisallow`.
 * - `/llms.txt`: the APIs in Markdown according to [llmstxt.org](https://llmstxt.org/), with their
 *     descriptions, the implemented standards, the same links as in the API catalog and the
 *     collections, plus general hints how to use the APIs; linked from the API overview.
 *     </code>
 *     <p>A file `robots.txt` or `llms.txt` in the directory `root-resources` of the resource store
 *     replaces the generated resource.
 *     <p>If the external URL of the deployment has a path, for example `https://example.com/apis/`,
 *     the resources are published below it, e.g. `https://example.com/apis/robots.txt`. Crawlers
 *     and agents look for them at the root of the host, so the reverse proxy should forward
 *     `/robots.txt`, `/llms.txt` and `/.well-known/api-catalog` to these paths.
 * @scopeDe Die Ressourcen beschreiben alle APIs des Deployments, für die dieser Baustein aktiviert
 *     ist:
 *     <p><code>
 * - `/.well-known/api-catalog`: der API-Katalog nach [RFC
 *     9727](https://www.rfc-editor.org/rfc/rfc9727), ein Linkset mit der Landing Page, der
 *     API-Definition und der API-Dokumentation jeder API und, sofern aktiviert, ihren
 *     gespeicherten Abfragen, Prozessen und ihrem MCP-Server. Die API-Übersicht und die Landing
 *     Pages verweisen mit der Link-Relation `api-catalog` darauf.
 * - `/robots.txt`: erlaubt Crawlern, alles abzurufen, außer den Pfaden, die eine API mit
 *     `robotsTxtDisallow` ausschließt.
 * - `/llms.txt`: die APIs in Markdown nach [llmstxt.org](https://llmstxt.org/), mit ihren
 *     Beschreibungen, den implementierten Standards, denselben Links wie im API-Katalog und den
 *     Collections, sowie allgemeinen Hinweisen zur Nutzung der APIs; verlinkt aus der
 *     API-Übersicht.
 *     </code>
 *     <p>Eine Datei `robots.txt` oder `llms.txt` im Verzeichnis `root-resources` des
 *     Ressourcen-Speichers ersetzt die generierte Ressource.
 *     <p>Hat die externe URL des Deployments einen Pfad, zum Beispiel `https://example.com/apis/`,
 *     werden die Ressourcen darunter veröffentlicht, z.B. `https://example.com/apis/robots.txt`.
 *     Crawler und Agenten suchen sie im Wurzelverzeichnis des Hosts, daher sollte der Reverse Proxy
 *     `/robots.txt`, `/llms.txt` und `/.well-known/api-catalog` an diese Pfade weiterleiten.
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
