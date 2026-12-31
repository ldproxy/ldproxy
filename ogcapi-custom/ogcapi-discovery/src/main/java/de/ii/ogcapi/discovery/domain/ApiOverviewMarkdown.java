/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.domain;

import de.ii.ogcapi.foundation.domain.ApiCatalogEntry;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.xtraplatform.web.domain.URICustomizer;
import java.util.List;

/** The overview of the APIs of the deployment in Markdown, as served at /llms.txt. */
public interface ApiOverviewMarkdown {

  /**
   * @param title the title of the deployment
   * @param description the description of the deployment, may contain HTML
   * @param apis the APIs, each with its description, standards, links and collections
   * @param additionalEntries other entries of the API catalog, listed with their title and link
   * @param rootUri the URI of the root of the deployment
   * @return the overview
   */
  String getMarkdown(
      String title,
      String description,
      List<OgcApiDataV2> apis,
      List<ApiCatalogEntry> additionalEntries,
      URICustomizer rootUri);
}
