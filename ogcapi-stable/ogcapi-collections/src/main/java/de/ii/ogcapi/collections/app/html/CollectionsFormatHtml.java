/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.collections.app.html;

import com.github.azahnen.dagger.annotations.AutoBind;
import com.google.common.collect.ImmutableList;
import de.ii.ogcapi.collections.domain.CollectionExtension;
import de.ii.ogcapi.collections.domain.Collections;
import de.ii.ogcapi.collections.domain.CollectionsConfiguration;
import de.ii.ogcapi.collections.domain.CollectionsFormatExtension;
import de.ii.ogcapi.collections.domain.OgcApiCollection;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.ConformanceClass;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.FormatExtension;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.html.domain.FormatHtml;
import de.ii.ogcapi.html.domain.HtmlConfiguration;
import de.ii.ogcapi.html.domain.NavigationDTO;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @title HTML
 */
@Singleton
@AutoBind
public class CollectionsFormatHtml
    implements CollectionsFormatExtension, ConformanceClass, FormatHtml {

  private final I18n i18n;
  private final ExtensionRegistry extensionRegistry;

  @Inject
  public CollectionsFormatHtml(I18n i18n, ExtensionRegistry extensionRegistry) {
    this.i18n = i18n;
    this.extensionRegistry = extensionRegistry;
  }

  @Override
  public ApiMediaType getMediaType() {
    return ApiMediaType.HTML_MEDIA_TYPE;
  }

  @Override
  public ApiMediaTypeContent getContent() {
    return FormatExtension.HTML_CONTENT;
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return CollectionsConfiguration.class;
  }

  @Override
  public List<String> getConformanceClassUris(OgcApiDataV2 apiData) {
    if (!CollectionExtension.areNestedCollectionsIdentical(extensionRegistry, apiData)) {
      return ImmutableList.of();
    }
    return ImmutableList.of("https://www.opengis.net/spec/ogcapi-common-2/1.0/conf/html");
  }

  private boolean isNoIndexEnabledForApi(OgcApiDataV2 apiData) {
    return apiData
        .getExtension(HtmlConfiguration.class)
        .map(HtmlConfiguration::getNoIndexEnabled)
        .orElse(true);
  }

  private boolean showCollectionDescriptionsInOverview(OgcApiDataV2 apiData) {
    return apiData
        .getExtension(HtmlConfiguration.class)
        .map(HtmlConfiguration::getCollectionDescriptionsInOverview)
        .orElse(false);
  }

  private boolean suppressEmptyCollectionsInOverview(OgcApiDataV2 apiData) {
    return apiData
        .getExtension(HtmlConfiguration.class)
        .map(HtmlConfiguration::getSuppressEmptyCollectionsInOverview)
        .orElse(false);
  }

  @Override
  public Object getEntity(Collections collections, OgcApi api, ApiRequestContext requestContext) {

    String rootTitle = i18n.get("root", requestContext.getLanguage());
    String collectionsTitle = i18n.get("collectionsTitle", requestContext.getLanguage());

    URICustomizer resourceUri = requestContext.getUriCustomizer().copy().clearParameters();
    final List<NavigationDTO> breadCrumbs =
        new ImmutableList.Builder<NavigationDTO>()
            .add(
                new NavigationDTO(
                    rootTitle,
                    homeUrl(api.getData())
                        .orElse(
                            resourceUri
                                .copy()
                                .removeLastPathSegments(api.getData().getSubPath().size() + 1)
                                .toString())))
            .add(
                new NavigationDTO(
                    api.getData().getLabel(),
                    resourceUri.copy().removeLastPathSegments(1).toString()))
            .add(new NavigationDTO(collectionsTitle))
            .build();

    HtmlConfiguration htmlConfig = api.getData().getExtension(HtmlConfiguration.class).orElse(null);

    List<String> globalCrsList = collections.getCrs();
    if (globalCrsList.isEmpty()) {
      globalCrsList =
          collections.getCollections().stream()
              .map(OgcApiCollection::getCrs)
              .flatMap(Collection::stream)
              .distinct()
              .filter(
                  crs ->
                      collections.getCollections().stream()
                          .allMatch(c -> c.getCrs().isEmpty() || c.getCrs().contains(crs)))
              .toList();
    }

    return new ImmutableOgcApiCollectionsView.Builder()
        .apiData(api.getData())
        .breadCrumbs(breadCrumbs)
        .htmlConfig(htmlConfig)
        .noIndex(isNoIndexEnabledForApi(api.getData()))
        .basePath(requestContext.getBasePath())
        .apiPath(requestContext.getApiPath())
        .rawLinks(collections.getLinks())
        .title(collections.getTitle().get())
        .description(collections.getDescription().get())
        .i18n(i18n)
        .language(requestContext.getLanguage())
        .rawCollections(
            suppressEmptyCollectionsInOverview(api.getData())
                ? collections.getCollections().stream()
                    .filter(c -> c.getItemCount().map(count -> count > 0).orElse(true))
                    .collect(Collectors.toList())
                : collections.getCollections())
        .spatialExtent(api.getSpatialExtent())
        .showCollectionDescriptions(showCollectionDescriptionsInOverview(api.getData()))
        .crs(globalCrsList)
        .dataSourceUrl(Optional.empty())
        .uriCustomizer(requestContext.getUriCustomizer().copy())
        .user(requestContext.getUser())
        .build();
  }
}
