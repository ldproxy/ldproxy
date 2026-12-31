/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.markdown.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.common.domain.ConformanceDeclaration;
import de.ii.ogcapi.common.domain.ConformanceDeclarationFormatExtension;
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
import java.util.Map;
import java.util.Set;

/**
 * @title Markdown
 */
@Singleton
@AutoBind
public class ConformanceDeclarationFormatMarkdown implements ConformanceDeclarationFormatExtension {

  private final I18n i18n;

  @Inject
  public ConformanceDeclarationFormatMarkdown(I18n i18n) {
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
  public Object getEntity(
      ConformanceDeclaration conformanceDeclaration, OgcApi api, ApiRequestContext requestContext) {
    MarkdownWriter markdown = new MarkdownWriter(i18n, requestContext.getLanguage());
    Map<String, Set<Integer>> standards = MarkdownSupport.newStandards();
    conformanceDeclaration
        .getConformsTo()
        .forEach(uri -> MarkdownSupport.addStandardOfConformanceClass(standards, uri));

    markdown
        .heading(
            1,
            conformanceDeclaration.getTitle().orElse(markdown.text("conformanceDeclarationTitle")))
        .description(conformanceDeclaration.getDescription());
    if (!standards.isEmpty()) {
      markdown.paragraph(
          markdown.text("markdownStandards")
              + ": "
              + MarkdownSupport.formatStandards(standards)
              + ".");
    }
    markdown.heading(2, markdown.text("markdownConformanceClasses"));
    conformanceDeclaration.getConformsTo().stream()
        .sorted()
        .forEach(uri -> markdown.item("<" + uri + ">"));
    markdown.links(conformanceDeclaration.getLinks());

    return markdown.toString();
  }
}
