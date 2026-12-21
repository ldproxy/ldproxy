/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.common.domain.ImmutableLandingPage;
import de.ii.ogcapi.common.domain.LandingPageExtension;
import de.ii.ogcapi.discovery.domain.DiscoveryConfiguration;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.ImmutableLink;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.xtraplatform.blobs.domain.ResourceStore;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Link from the landing page to the API catalog of the deployment (RFC 9727). */
@Singleton
@AutoBind
public class LandingPageExtensionApiCatalog implements LandingPageExtension {

  private final I18n i18n;
  private final ExtensionRegistry extensionRegistry;
  private final ResourceStore rootResourcesStore;

  @Inject
  public LandingPageExtensionApiCatalog(
      I18n i18n, ExtensionRegistry extensionRegistry, ResourceStore resourceStore) {
    this.i18n = i18n;
    this.extensionRegistry = extensionRegistry;
    this.rootResourcesStore = resourceStore.with(DiscoverySupport.ROOT_RESOURCES_DIR);
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return DiscoveryConfiguration.class;
  }

  @Override
  public ImmutableLandingPage.Builder process(
      ImmutableLandingPage.Builder landingPageBuilder,
      OgcApi api,
      URICustomizer uriCustomizer,
      ApiMediaType mediaType,
      List<ApiMediaType> alternateMediaTypes,
      Optional<Locale> language) {
    if (!isEnabledForApi(api.getData())) {
      return landingPageBuilder;
    }

    URICustomizer rootUri =
        uriCustomizer
            .copy()
            .clearParameters()
            .ensureNoTrailingSlash()
            .removeLastPathSegments(api.getData().getSubPath().size());

    landingPageBuilder.addLinks(
        new ImmutableLink.Builder()
            .href(DiscoverySupport.getRootResourceUri(rootUri, ApiCatalogLinkset.PATH))
            .rel(ApiCatalogLinkset.REL)
            .type(ApiCatalogLinkset.LINK_TYPE)
            .title(i18n.get("apiCatalogLink", language))
            .build());

    // the AI catalog is linked from the APIs that have an entry in it
    if (AiCatalogJson.hasCustomFile(rootResourcesStore)
        || !AiCatalogJson.getEntries(
                extensionRegistry,
                api.getData(),
                DiscoverySupport.getLandingPageUri(rootUri, api.getData()))
            .isEmpty()) {
      landingPageBuilder.addLinks(
          new ImmutableLink.Builder()
              .href(DiscoverySupport.getRootResourceUri(rootUri, AiCatalogJson.PATH))
              .rel(AiCatalogJson.REL)
              .type(AiCatalogJson.MEDIA_TYPE)
              .title(i18n.get("aiCatalogLink", language))
              .build());
    }

    return landingPageBuilder;
  }
}
