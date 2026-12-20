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

/**
 * Links of an API that the resources at the root of the deployment list in addition to the API
 * definitions, i.e. the API catalog ({@code /.well-known/api-catalog}) and {@code llms.txt}, and
 * the HTML pages of the API in {@code sitemap.xml}. Only the extensions enabled for the API are
 * asked.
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
}
