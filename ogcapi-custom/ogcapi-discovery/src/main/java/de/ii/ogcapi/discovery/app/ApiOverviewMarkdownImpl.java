/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.app;

import static de.ii.ogcapi.foundation.domain.MarkdownSupport.link;
import static de.ii.ogcapi.foundation.domain.MarkdownSupport.singleLine;
import static de.ii.ogcapi.foundation.domain.MarkdownSupport.toMarkdown;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.discovery.domain.ApiOverviewMarkdown;
import de.ii.ogcapi.foundation.domain.ApiCatalogEntry;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.Link;
import de.ii.ogcapi.foundation.domain.MarkdownSupport;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore;
import de.ii.xtraplatform.services.domain.ServiceData;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Singleton
@AutoBind
public class ApiOverviewMarkdownImpl implements ApiOverviewMarkdown {

  static final int MAX_COLLECTIONS = 50;

  private static final String USAGE =
      """
      - Request JSON with `f=json` or `Accept: application/json`, HTML with `f=html`.
      - The features of a collection are at `/collections/{collectionId}/items`. Page through \
      them with `limit` and the `next` link of each response.
      - Filter features with `bbox`, `datetime` and the queryables of a collection \
      (`/collections/{collectionId}/queryables`) as query parameters, or with a CQL2 text \
      expression in `filter` (OGC API - Features - Part 3).
      - Coordinates are WGS 84 longitude/latitude unless `crs` requests another coordinate \
      reference system (OGC API - Features - Part 2).
      - Stored queries (`/search`) answer common questions with a few parameters; prefer them \
      over writing filters.
      """;

  private final EntityDataDefaultsStore defaultsStore;
  private final ExtensionRegistry extensionRegistry;

  @Inject
  public ApiOverviewMarkdownImpl(
      EntityDataDefaultsStore defaultsStore, ExtensionRegistry extensionRegistry) {
    this.defaultsStore = defaultsStore;
    this.extensionRegistry = extensionRegistry;
  }

  @Override
  public String getMarkdown(
      String title,
      String description,
      List<OgcApiDataV2> apis,
      List<ApiCatalogEntry> additionalEntries,
      URICustomizer rootUri) {
    StringBuilder markdown = new StringBuilder();

    markdown.append("# ").append(singleLine(title)).append("\n\n");
    markdown.append("> ").append(singleLine(toMarkdown(description))).append("\n\n");
    markdown.append(
        "Each API below is an OGC Web API. Its landing page links to all resources of the API;"
            + " the API definition (OpenAPI) describes all operations and parameters. The"
            + " standards and conformance classes that an API implements tell which of the"
            + " following applies. An API may also offer an MCP server for AI tools.");
    if (hasApiCatalog(apis)) {
      markdown
          .append(" The API catalog of this deployment (RFC 9727) is ")
          .append(DiscoverySupport.getRootResourceUri(rootUri, ApiCatalogLinkset.PATH))
          .append('.');
    }
    markdown.append("\n\n").append(USAGE);

    for (OgcApiDataV2 api : apis) {
      appendApi(markdown, api, rootUri);
    }

    if (!additionalEntries.isEmpty()) {
      markdown.append("\n## Optional\n\n");
      for (ApiCatalogEntry entry : additionalEntries) {
        markdown
            .append("- ")
            .append(
                link(entry.getTitle().orElse(entry.getId()), entry.getLandingPageUri().toString()));
        entry
            .getDescription()
            .filter(entryDescription -> !entryDescription.isBlank())
            .ifPresent(
                entryDescription ->
                    markdown.append(": ").append(singleLine(toMarkdown(entryDescription))));
        markdown.append('\n');
      }
    }

    return markdown.toString();
  }

  private boolean hasApiCatalog(List<OgcApiDataV2> apis) {
    return DiscoverySupport.getDiscoveryDefaults(defaultsStore).isEnabled()
        || !DiscoverySupport.getApis(new ArrayList<ServiceData>(apis)).isEmpty();
  }

  private void appendApi(StringBuilder markdown, OgcApiDataV2 api, URICustomizer rootUri) {
    URI landingPage = DiscoverySupport.getLandingPageUri(rootUri, api);

    markdown.append("\n## ").append(singleLine(api.getLabel())).append("\n\n");
    api.getDescription()
        .map(MarkdownSupport::toMarkdown)
        .filter(apiDescription -> !apiDescription.isBlank())
        .ifPresent(apiDescription -> markdown.append(apiDescription).append("\n\n"));
    Map<String, Set<Integer>> standards = MarkdownSupport.getStandards(extensionRegistry, api);
    if (!standards.isEmpty()) {
      markdown
          .append("Implements: ")
          .append(MarkdownSupport.formatStandards(standards))
          .append(".\n\n");
    }
    markdown.append("- ").append(link("Landing page", landingPage.toString())).append('\n');
    for (Link apiLink : DiscoverySupport.getApiLinks(extensionRegistry, landingPage, api)) {
      markdown.append("- ").append(link(apiLink)).append('\n');
    }
    if (!standards.isEmpty()) {
      markdown
          .append("- ")
          .append(link("Conformance declaration", landingPage + "/conformance?f=json"))
          .append('\n');
    }
    appendCollections(markdown, api, landingPage);
  }

  private static void appendCollections(StringBuilder markdown, OgcApiDataV2 api, URI landingPage) {
    List<FeatureTypeConfigurationOgcApi> collections =
        api.getCollections().values().stream()
            .filter(FeatureTypeConfigurationOgcApi::getEnabled)
            .toList();
    if (collections.isEmpty()) {
      return;
    }

    markdown.append("\n### Collections\n\n");
    collections.stream()
        .limit(MAX_COLLECTIONS)
        .forEach(
            collection -> {
              markdown
                  .append("- ")
                  .append(
                      link(
                          collection.getLabel(),
                          landingPage + "/collections/" + collection.getId()));
              collection
                  .getDescription()
                  .map(MarkdownSupport::toMarkdown)
                  .map(MarkdownSupport::firstSentence)
                  .filter(sentence -> !sentence.isBlank())
                  .ifPresent(sentence -> markdown.append(": ").append(sentence));
              markdown.append('\n');
            });
    if (collections.size() > MAX_COLLECTIONS) {
      markdown
          .append("- ")
          .append(link("All " + collections.size() + " collections", landingPage + "/collections"))
          .append('\n');
    }
  }
}
