/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.markdown.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.collections.domain.CollectionFormatExtension;
import de.ii.ogcapi.collections.domain.OgcApiCollection;
import de.ii.ogcapi.collections.queryables.domain.QueryablesConfiguration;
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.MarkdownSupport;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.markdown.domain.MarkdownConfiguration;
import de.ii.xtraplatform.features.domain.FeatureSchema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @title Markdown
 */
@Singleton
@AutoBind
public class CollectionFormatMarkdown implements CollectionFormatExtension {

  private final I18n i18n;
  private final FeaturesCoreProviders providers;

  @Inject
  public CollectionFormatMarkdown(I18n i18n, FeaturesCoreProviders providers) {
    this.i18n = i18n;
    this.providers = providers;
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return MarkdownConfiguration.class;
  }

  @Override
  public ApiMediaType getMediaType() {
    return ApiMediaType.MARKDOWN_MEDIA_TYPE;
  }

  @Override
  public ApiMediaTypeContent getContent() {
    return MarkdownWriter.CONTENT;
  }

  @Override
  public boolean isEnabledByDefault() {
    return false;
  }

  @Override
  public Object getEntity(
      OgcApiCollection collection, OgcApi api, ApiRequestContext requestContext) {
    MarkdownWriter markdown = new MarkdownWriter(i18n, requestContext.getLanguage());
    Map<String, Object> extensions = collection.getExtensions();

    markdown
        .heading(1, collection.getTitle().orElse(collection.getId()))
        .description(collection.getDescription());
    markdown.property("markdownCollectionId", "`" + collection.getId() + "`");
    collection.getItemType().ifPresent(itemType -> markdown.property("itemTypeTitle", itemType));
    collection
        .getItemCount()
        .ifPresent(count -> markdown.property("itemCountTitle", String.valueOf(count)));
    markdown.extent(collection.getExtent());
    if (!collection.getCrs().isEmpty()) {
      markdown.property("crsTitle", String.join(", ", collection.getCrs()));
    }
    collection
        .getStorageCrs()
        .ifPresent(storageCrs -> markdown.property("storageCrsTitle", storageCrs));
    listOrStringExtension(extensions, "defaultSortOrder")
        .ifPresent(sortOrder -> markdown.property("markdownDefaultSortOrder", sortOrder));
    MarkdownWriter.stringExtension(extensions, "license")
        .ifPresent(license -> markdown.property("licenseTitle", license));
    MarkdownWriter.stringExtension(extensions, "attribution")
        .ifPresent(
            attribution ->
                markdown.property("attributionTitle", MarkdownSupport.toMarkdown(attribution)));
    markdown.links(collection.getLinks());
    appendQueryables(markdown, api.getData(), collection.getId());

    return markdown.toString();
  }

  /** The queryables of the collection, if the building block QUERYABLES is enabled for it. */
  private void appendQueryables(
      MarkdownWriter markdown, OgcApiDataV2 apiData, String collectionId) {
    Optional<FeatureTypeConfigurationOgcApi> collectionData =
        Optional.ofNullable(apiData.getCollections().get(collectionId));
    Optional<QueryablesConfiguration> queryablesConfiguration =
        apiData
            .getExtension(QueryablesConfiguration.class, collectionId)
            .filter(ExtensionConfiguration::isEnabled);
    if (collectionData.isEmpty() || queryablesConfiguration.isEmpty()) {
      return;
    }

    Map<String, FeatureSchema> queryables =
        queryablesConfiguration.get().getQueryables(apiData, collectionData.get(), providers);
    if (queryables.isEmpty()) {
      return;
    }

    markdown
        .heading(2, markdown.text("queryablesTitle"))
        .table(
            List.of(
                markdown.text("markdownName"),
                markdown.text("markdownType"),
                markdown.text("markdownDescription")),
            queryables.entrySet().stream()
                .map(
                    queryable ->
                        List.of(
                            "`" + queryable.getKey() + "`",
                            QueryablesMarkdown.typeOf(queryable.getValue()),
                            QueryablesMarkdown.descriptionOf(markdown, queryable.getValue())))
                .toList());
  }

  private static Optional<String> listOrStringExtension(
      Map<String, Object> extensions, String key) {
    Object value = extensions.get(key);
    if (value instanceof Collection<?> values) {
      return values.isEmpty()
          ? Optional.empty()
          : Optional.of(values.stream().map(String::valueOf).collect(Collectors.joining(", ")));
    }
    return MarkdownWriter.stringExtension(extensions, key);
  }
}
