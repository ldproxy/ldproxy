/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.discovery.domain.DiscoveryConfiguration;
import de.ii.ogcapi.foundation.domain.ApiCatalogExtension;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.ImmutableApiCatalog;
import de.ii.ogcapi.foundation.domain.ImmutableLink;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.xtraplatform.blobs.domain.ResourceStore;
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore;
import de.ii.xtraplatform.entities.domain.EntityRegistry;
import de.ii.xtraplatform.services.domain.ServiceData;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Links from the API overview to the API catalog (RFC 9727) and to {@code llms.txt}, if the
 * building block is enabled in the defaults.
 */
@Singleton
@AutoBind
public class ApiCatalogExtensionDiscovery implements ApiCatalogExtension {

  private final I18n i18n;
  private final EntityDataDefaultsStore defaultsStore;
  private final ExtensionRegistry extensionRegistry;
  private final EntityRegistry entityRegistry;
  private final ResourceStore rootResourcesStore;

  @Inject
  public ApiCatalogExtensionDiscovery(
      I18n i18n,
      EntityDataDefaultsStore defaultsStore,
      ExtensionRegistry extensionRegistry,
      EntityRegistry entityRegistry,
      ResourceStore resourceStore) {
    this.i18n = i18n;
    this.defaultsStore = defaultsStore;
    this.extensionRegistry = extensionRegistry;
    this.entityRegistry = entityRegistry;
    this.rootResourcesStore = resourceStore.with(DiscoverySupport.ROOT_RESOURCES_DIR);
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return DiscoveryConfiguration.class;
  }

  @Override
  public ImmutableApiCatalog.Builder process(
      ImmutableApiCatalog.Builder apiCatalogBuilder,
      URICustomizer uriCustomizer,
      ApiMediaType mediaType,
      List<ApiMediaType> alternateMediaTypes,
      Optional<Locale> language) {
    if (!DiscoverySupport.getDiscoveryDefaults(defaultsStore).isEnabled()) {
      return apiCatalogBuilder;
    }

    apiCatalogBuilder
        .addLinks(
            new ImmutableLink.Builder()
                .href(DiscoverySupport.getRootResourceUri(uriCustomizer, ApiCatalogLinkset.PATH))
                .rel(ApiCatalogLinkset.REL)
                .type(ApiCatalogLinkset.LINK_TYPE)
                .title(i18n.get("apiCatalogLink", language))
                .build())
        .addLinks(
            new ImmutableLink.Builder()
                .href(DiscoverySupport.getRootResourceUri(uriCustomizer, LlmsTxt.LLMS_TXT))
                .rel("describedby")
                .type(LlmsTxt.LINK_TYPE)
                .title(i18n.get("llmsTxtLink", language))
                .build());

    // the AI catalog is linked if it exists, i.e. if one of the APIs has an entry in it
    if (AiCatalogJson.hasCatalog(
        extensionRegistry,
        rootResourcesStore,
        DiscoverySupport.getApis(
            entityRegistry.getEntitiesForType(OgcApi.class).stream()
                .<ServiceData>map(OgcApi::getData)
                .toList()),
        uriCustomizer)) {
      apiCatalogBuilder.addLinks(
          new ImmutableLink.Builder()
              .href(DiscoverySupport.getRootResourceUri(uriCustomizer, AiCatalogJson.PATH))
              .rel(AiCatalogJson.REL)
              .type(AiCatalogJson.MEDIA_TYPE)
              .title(i18n.get("aiCatalogLink", language))
              .build());
    }

    return apiCatalogBuilder;
  }
}
