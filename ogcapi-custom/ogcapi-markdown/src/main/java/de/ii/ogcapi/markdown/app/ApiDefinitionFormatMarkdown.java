/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.markdown.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.common.domain.ApiDefinitionFormatExtension;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.markdown.domain.MarkdownConfiguration;
import de.ii.ogcapi.oas30.domain.ExtendableOpenApiDefinition;
import de.ii.ogcapi.oas30.domain.Oas30Configuration;
import io.swagger.v3.oas.models.OpenAPI;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.core.Response;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @title Markdown
 */
@Singleton
@AutoBind
public class ApiDefinitionFormatMarkdown implements ApiDefinitionFormatExtension {

  private final I18n i18n;
  private final ExtendableOpenApiDefinition openApiDefinition;

  @Inject
  public ApiDefinitionFormatMarkdown(I18n i18n, ExtendableOpenApiDefinition openApiDefinition) {
    this.i18n = i18n;
    this.openApiDefinition = openApiDefinition;
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return MarkdownConfiguration.class;
  }

  /** The summary needs the OpenAPI definition, so OAS30 has to be enabled as well. */
  @Override
  public boolean isEnabledForApi(OgcApiDataV2 apiData) {
    return ApiDefinitionFormatExtension.super.isEnabledForApi(apiData)
        && apiData
            .getExtension(Oas30Configuration.class)
            .filter(ExtensionConfiguration::isEnabled)
            .isPresent();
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
  public Response getResponse(OgcApiDataV2 apiData, ApiRequestContext requestContext) {
    OpenAPI openApi =
        openApiDefinition.getOpenApiModel(requestContext.getUriCustomizer().copy(), apiData);
    Map<String, String> collectionLabels =
        apiData.getCollections().values().stream()
            .filter(FeatureTypeConfigurationOgcApi::getEnabled)
            .collect(
                Collectors.toUnmodifiableMap(
                    FeatureTypeConfigurationOgcApi::getId,
                    FeatureTypeConfigurationOgcApi::getLabel));
    Map<String, String> fullDefinitions = new LinkedHashMap<>();
    fullDefinitions.put("JSON", requestContext.getApiUri() + "/api?f=json");
    fullDefinitions.put("YAML", requestContext.getApiUri() + "/api?f=yaml");

    MarkdownWriter markdown = new MarkdownWriter(i18n, requestContext.getLanguage());
    new ApiDefinitionMarkdown(openApi, collectionLabels)
        .write(markdown, apiData.getLabel(), fullDefinitions);

    return Response.ok(markdown.toString(), getMediaType().type()).build();
  }
}
