/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.markdown.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.common.domain.LandingPage;
import de.ii.ogcapi.common.domain.LandingPageFormatExtension;
import de.ii.ogcapi.common.domain.OgcApiExtent;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.MarkdownSupport;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.markdown.domain.MarkdownConfiguration;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * @title Markdown
 */
@Singleton
@AutoBind
public class LandingPageFormatMarkdown implements LandingPageFormatExtension {

  static final int MAX_COLLECTIONS = 50;

  private final I18n i18n;
  private final ExtensionRegistry extensionRegistry;

  @Inject
  public LandingPageFormatMarkdown(I18n i18n, ExtensionRegistry extensionRegistry) {
    this.i18n = i18n;
    this.extensionRegistry = extensionRegistry;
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
      LandingPage apiLandingPage, OgcApi api, ApiRequestContext requestContext) {
    OgcApiDataV2 apiData = api.getData();
    Map<String, Set<Integer>> standards = MarkdownSupport.getStandards(extensionRegistry, apiData);
    Map<String, Object> extensions = apiLandingPage.getExtensions();
    MarkdownWriter markdown = new MarkdownWriter(i18n, requestContext.getLanguage());

    markdown
        .heading(1, apiLandingPage.getTitle().orElse(apiData.getId()))
        .description(apiLandingPage.getDescription());
    if (!standards.isEmpty()) {
      markdown.paragraph(
          markdown.text("markdownStandards")
              + ": "
              + MarkdownSupport.formatStandards(standards)
              + ".");
    }
    MarkdownWriter.stringExtension(extensions, "license")
        .ifPresent(license -> markdown.property("licenseTitle", license));
    MarkdownWriter.stringExtension(extensions, "attribution")
        .ifPresent(
            attribution ->
                markdown.property("attributionTitle", MarkdownSupport.toMarkdown(attribution)));
    markdown.extent(
        Optional.ofNullable(extensions.get("extent"))
            .filter(OgcApiExtent.class::isInstance)
            .map(OgcApiExtent.class::cast));
    Optional.ofNullable(extensions.get("itemCount"))
        .filter(Long.class::isInstance)
        .ifPresent(count -> markdown.property("itemCountTitle", count.toString()));

    markdown.links(apiLandingPage.getLinks());
    appendCollections(markdown, apiData, requestContext.getApiUri());
    appendUsage(markdown, standards, apiLandingPage);

    return markdown.toString();
  }

  private static void appendCollections(
      MarkdownWriter markdown, OgcApiDataV2 apiData, String apiUri) {
    List<FeatureTypeConfigurationOgcApi> collections =
        apiData.getCollections().values().stream()
            .filter(FeatureTypeConfigurationOgcApi::getEnabled)
            .toList();
    if (collections.isEmpty()) {
      return;
    }

    markdown.heading(2, markdown.text("collectionsTitle"));
    collections.stream()
        .limit(MAX_COLLECTIONS)
        .forEach(
            collection ->
                markdown.item(
                    MarkdownSupport.link(
                            collection.getLabel(), apiUri + "/collections/" + collection.getId())
                        + collection
                            .getDescription()
                            .map(MarkdownSupport::toMarkdown)
                            .map(MarkdownSupport::firstSentence)
                            .filter(sentence -> !sentence.isBlank())
                            .map(sentence -> ": " + sentence)
                            .orElse("")));
    if (collections.size() > MAX_COLLECTIONS) {
      markdown.link(
          markdown.text("collectionsTitle") + " (" + collections.size() + ")",
          apiUri + "/collections");
    }
  }

  /** Hints how to use the API, only for what the API implements. */
  private static void appendUsage(
      MarkdownWriter markdown, Map<String, Set<Integer>> standards, LandingPage apiLandingPage) {
    markdown.heading(2, markdown.text("markdownUsageTitle"));
    markdown.item(markdown.text("markdownUsageFormats"));
    if (MarkdownSupport.implementsPart(standards, "Features", 1)) {
      markdown.item(markdown.text("markdownUsageItems"));
      markdown.item(
          MarkdownSupport.implementsPart(standards, "Features", 3)
              ? markdown.text("markdownUsageQueryables")
                  + " "
                  + markdown.text("markdownUsageFilter")
              : markdown.text("markdownUsageQueryables"));
    }
    if (MarkdownSupport.implementsPart(standards, "Features", 2)) {
      markdown.item(markdown.text("markdownUsageCrs"));
    }
    if (apiLandingPage.getLinks().stream().anyMatch(link -> "search".equals(link.getRel()))) {
      markdown.item(markdown.text("markdownUsageSearch"));
    }
  }
}
