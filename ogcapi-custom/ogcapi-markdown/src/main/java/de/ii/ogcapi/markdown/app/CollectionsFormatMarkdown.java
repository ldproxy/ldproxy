/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.markdown.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.collections.domain.Collections;
import de.ii.ogcapi.collections.domain.CollectionsFormatExtension;
import de.ii.ogcapi.collections.domain.OgcApiCollection;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.MarkdownSupport;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.markdown.domain.MarkdownConfiguration;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * @title Markdown
 */
@Singleton
@AutoBind
public class CollectionsFormatMarkdown implements CollectionsFormatExtension {

  private final I18n i18n;

  @Inject
  public CollectionsFormatMarkdown(I18n i18n) {
    this.i18n = i18n;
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
  public Object getEntity(Collections collections, OgcApi api, ApiRequestContext requestContext) {
    MarkdownWriter markdown = new MarkdownWriter(i18n, requestContext.getLanguage());

    markdown
        .heading(1, collections.getTitle().orElse(markdown.text("collectionsTitle")))
        .description(collections.getDescription());
    MarkdownWriter.stringExtension(collections.getExtensions(), "license")
        .ifPresent(license -> markdown.property("licenseTitle", license));
    MarkdownWriter.stringExtension(collections.getExtensions(), "attribution")
        .ifPresent(
            attribution ->
                markdown.property("attributionTitle", MarkdownSupport.toMarkdown(attribution)));
    if (!collections.getCrs().isEmpty()) {
      markdown.property("crsTitle", String.join(", ", collections.getCrs()));
    }

    for (OgcApiCollection collection : collections.getCollections()) {
      appendCollection(markdown, collection, requestContext.getApiUri());
    }
    markdown.links(collections.getLinks());

    return markdown.toString();
  }

  /** A collection with its first sentence, item type, item count and extent. */
  private static void appendCollection(
      MarkdownWriter markdown, OgcApiCollection collection, String apiUri) {
    markdown.heading(2, collection.getTitle().orElse(collection.getId()));
    markdown.paragraph(
        MarkdownSupport.link(collection.getId(), apiUri + "/collections/" + collection.getId())
            + collection
                .getDescription()
                .map(MarkdownSupport::toMarkdown)
                .map(MarkdownSupport::firstSentence)
                .filter(sentence -> !sentence.isBlank())
                .map(sentence -> ": " + sentence)
                .orElse(""));
    collection.getItemType().ifPresent(itemType -> markdown.property("itemTypeTitle", itemType));
    collection
        .getItemCount()
        .ifPresent(count -> markdown.property("itemCountTitle", String.valueOf(count)));
    markdown.extent(collection.getExtent());
    markdown.endList();
  }
}
