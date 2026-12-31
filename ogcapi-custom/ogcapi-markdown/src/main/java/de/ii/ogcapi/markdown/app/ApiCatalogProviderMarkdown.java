/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.markdown.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.discovery.domain.ApiOverviewMarkdown;
import de.ii.ogcapi.foundation.domain.ApiCatalog;
import de.ii.ogcapi.foundation.domain.ApiCatalogEntry;
import de.ii.ogcapi.foundation.domain.ApiCatalogProvider;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiSecurityInfo;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.markdown.domain.MarkdownConfiguration;
import de.ii.xtraplatform.entities.domain.EntityDataBuilder;
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore;
import de.ii.xtraplatform.services.domain.Service;
import de.ii.xtraplatform.services.domain.ServiceData;
import de.ii.xtraplatform.values.domain.Identifier;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URISyntaxException;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The API overview in Markdown, the same text as /llms.txt, but with the APIs of the API catalog:
 * those that the user may see, after the filters of the request.
 */
@Singleton
@AutoBind
public class ApiCatalogProviderMarkdown extends ApiCatalogProvider {

  private final ApiOverviewMarkdown apiOverviewMarkdown;

  @Inject
  public ApiCatalogProviderMarkdown(
      I18n i18n,
      EntityDataDefaultsStore defaultsStore,
      ExtensionRegistry extensionRegistry,
      ApiSecurityInfo apiSecurityInfo,
      ApiOverviewMarkdown apiOverviewMarkdown) {
    super(i18n, defaultsStore, extensionRegistry, apiSecurityInfo);
    this.apiOverviewMarkdown = apiOverviewMarkdown;
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return MarkdownConfiguration.class;
  }

  @Override
  public ApiMediaType getApiMediaType() {
    return ApiMediaType.MARKDOWN_MEDIA_TYPE;
  }

  @Override
  public MediaType getMediaType() {
    return getApiMediaType().type();
  }

  @Override
  public String getFormatParameter() {
    return getApiMediaType().parameter();
  }

  /** Markdown is offered on the API overview if the building block is enabled in the defaults. */
  @Override
  public boolean isEnabled() {
    EntityDataBuilder<?> builder =
        defaultsStore.getBuilder(
            Identifier.from(
                EntityDataDefaultsStore.EVENT_TYPE,
                Service.TYPE,
                OgcApiDataV2.SERVICE_TYPE.toLowerCase(Locale.ROOT)));
    if (builder instanceof OgcApiDataV2.Builder) {
      OgcApiDataV2 defaults =
          ((OgcApiDataV2.Builder) builder.fillRequiredFieldsWithPlaceholders()).build();
      return defaults
          .getExtension(MarkdownConfiguration.class)
          .filter(ExtensionConfiguration::isEnabled)
          .isPresent();
    }
    return false;
  }

  @Override
  public Response getServiceListing(
      List<ServiceData> services,
      URICustomizer uriCustomizer,
      Map<String, String> queryParameters,
      Optional<Principal> user,
      Optional<Locale> language)
      throws URISyntaxException {
    ApiCatalog apiCatalog = getCatalog(services, uriCustomizer, language, queryParameters, user);

    Map<String, OgcApiDataV2> apisById =
        services.stream()
            .filter(OgcApiDataV2.class::isInstance)
            .map(OgcApiDataV2.class::cast)
            .collect(Collectors.toMap(ServiceData::getId, Function.identity(), (a, b) -> a));
    List<OgcApiDataV2> apis = new ArrayList<>();
    List<ApiCatalogEntry> additionalEntries = new ArrayList<>();
    for (ApiCatalogEntry entry : apiCatalog.getApis()) {
      OgcApiDataV2 api = apisById.get(entry.getId());
      if (api != null) {
        apis.add(api);
      } else {
        additionalEntries.add(entry);
      }
    }

    String markdown =
        apiOverviewMarkdown.getMarkdown(
            apiCatalog.getTitle().orElse(""),
            apiCatalog.getDescription().orElse(""),
            apis,
            additionalEntries,
            uriCustomizer);

    return withLinkHeaders(Response.ok(), apiCatalog).entity(markdown).build();
  }
}
