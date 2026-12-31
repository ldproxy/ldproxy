/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.discovery.domain.ApiOverviewMarkdown;
import de.ii.ogcapi.foundation.domain.ApiCatalogEntry;
import de.ii.ogcapi.foundation.domain.FoundationConfiguration;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.xtraplatform.blobs.domain.ResourceStore;
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore;
import de.ii.xtraplatform.services.domain.ServiceData;
import de.ii.xtraplatform.services.domain.ServiceRootResourceProvider;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code llms.txt} at the root of the deployment (<a href="https://llmstxt.org/">llmstxt.org</a>):
 * the APIs with their descriptions, the standards they implement, the links to their landing pages
 * and API definitions and their collections, and general hints how to use the APIs. A file {@code
 * llms.txt} in the resource store directory {@code root-resources} replaces the generated one.
 */
@Singleton
@AutoBind
public class LlmsTxt implements ServiceRootResourceProvider {

  static final String MEDIA_TYPE = "text/plain; charset=utf-8";
  static final String LINK_TYPE = "text/markdown";

  private final I18n i18n;
  private final EntityDataDefaultsStore defaultsStore;
  private final ApiOverviewMarkdown apiOverviewMarkdown;
  private final ResourceStore rootResourcesStore;

  @Inject
  public LlmsTxt(
      I18n i18n,
      EntityDataDefaultsStore defaultsStore,
      ApiOverviewMarkdown apiOverviewMarkdown,
      ResourceStore resourceStore) {
    this.i18n = i18n;
    this.defaultsStore = defaultsStore;
    this.apiOverviewMarkdown = apiOverviewMarkdown;
    this.rootResourcesStore = resourceStore.with(DiscoverySupport.ROOT_RESOURCES_DIR);
  }

  @Override
  public String getPath() {
    return LLMS_TXT;
  }

  @Override
  public Optional<Response> getResource(
      List<ServiceData> services, URICustomizer rootUri, Map<String, String> queryParameters) {
    if (!DiscoverySupport.isAvailable(services, defaultsStore)) {
      return Optional.empty();
    }

    Optional<Response> custom =
        DiscoverySupport.getCustomFile(rootResourcesStore, LLMS_TXT, MEDIA_TYPE);
    if (custom.isPresent()) {
      return custom;
    }

    FoundationConfiguration foundationDefaults =
        DiscoverySupport.getFoundationDefaults(defaultsStore);
    Optional<Locale> language = Optional.of(Locale.ENGLISH);

    return Optional.of(
        Response.ok(
                getLlmsTxt(
                    Objects.requireNonNullElse(
                        foundationDefaults.getApiCatalogLabel(), i18n.get("rootTitle", language)),
                    Objects.requireNonNullElse(
                        foundationDefaults.getApiCatalogDescription(),
                        i18n.get("rootDescription", language)),
                    DiscoverySupport.getApis(services),
                    foundationDefaults.getApiCatalogAdditionalEntries(),
                    rootUri),
                MEDIA_TYPE)
            .build());
  }

  String getLlmsTxt(
      String title,
      String description,
      List<OgcApiDataV2> apis,
      List<ApiCatalogEntry> additionalEntries,
      URICustomizer rootUri) {
    return apiOverviewMarkdown.getMarkdown(title, description, apis, additionalEntries, rootUri);
  }
}
