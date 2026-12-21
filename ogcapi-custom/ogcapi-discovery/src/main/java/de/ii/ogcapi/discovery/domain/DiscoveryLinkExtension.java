/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.domain;

import com.github.azahnen.dagger.annotations.AutoMultiBind;
import de.ii.ogcapi.foundation.domain.ApiExtension;
import de.ii.ogcapi.foundation.domain.Link;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Links of an API that the resources at the root of the deployment list in addition to the API
 * definitions, i.e. the API catalog ({@code /.well-known/api-catalog}) and {@code llms.txt}, the
 * HTML pages of the API in {@code sitemap.xml} and the AI artifacts of the API in the AI catalog
 * ({@code /.well-known/ai-catalog.json}). Only the extensions enabled for the API are asked.
 */
@AutoMultiBind
public interface DiscoveryLinkExtension extends ApiExtension {

  /**
   * @param apiData the API
   * @param landingPageUri the URI of the landing page of the API, without a trailing slash
   * @return the links, each with a relation type, a media type and a title
   */
  List<Link> getDiscoveryLinks(OgcApiDataV2 apiData, URI landingPageUri);

  /**
   * @param apiData the API
   * @return the paths of HTML pages that search engines may index, relative to the landing page and
   *     without a leading slash, e.g. {@code search}; none by default
   */
  default List<String> getSitemapPaths(OgcApiDataV2 apiData) {
    return List.of();
  }

  /**
   * @param apiData the API
   * @param landingPageUri the URI of the landing page of the API, without a trailing slash
   * @return further contexts of the API in the API catalog, by anchor, each with its links, e.g. a
   *     service of the API with a link to its description; none by default
   */
  default Map<String, List<Link>> getApiCatalogContexts(OgcApiDataV2 apiData, URI landingPageUri) {
    return Map.of();
  }

  /**
   * @param apiData the API
   * @param landingPageUri the URI of the landing page of the API, without a trailing slash
   * @return the entries of the API in the AI catalog, e.g. the server card of an MCP server; none
   *     by default
   */
  default List<AiCatalogEntry> getAiCatalogEntries(OgcApiDataV2 apiData, URI landingPageUri) {
    return List.of();
  }
}
