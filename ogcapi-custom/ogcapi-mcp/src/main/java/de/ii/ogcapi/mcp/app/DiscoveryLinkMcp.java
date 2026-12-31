/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.discovery.domain.AiCatalogEntry;
import de.ii.ogcapi.discovery.domain.DiscoveryLinkExtension;
import de.ii.ogcapi.discovery.domain.ImmutableAiCatalogEntry;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ImmutableLink;
import de.ii.ogcapi.foundation.domain.Link;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.mcp.domain.McpConfiguration;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.core.MediaType;
import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Link to the MCP server of an API in the API catalog of the deployment and in llms.txt, the MCP
 * server with a link to its server card in the API catalog, and the server card in the AI catalog.
 */
@Singleton
@AutoBind
public class DiscoveryLinkMcp implements DiscoveryLinkExtension {

  @Inject
  public DiscoveryLinkMcp() {}

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return McpConfiguration.class;
  }

  @Override
  public List<Link> getDiscoveryLinks(OgcApiDataV2 apiData, URI landingPageUri) {
    return List.of(
        new ImmutableLink.Builder()
            .rel("service")
            .href(McpServerCard.getEndpointUri(landingPageUri))
            .type(MediaType.APPLICATION_JSON)
            .title("MCP server (Streamable HTTP)")
            .build());
  }

  @Override
  public Map<String, List<Link>> getApiCatalogContexts(OgcApiDataV2 apiData, URI landingPageUri) {
    return Map.of(
        McpServerCard.getEndpointUri(landingPageUri),
        List.of(
            new ImmutableLink.Builder()
                .rel("service-meta")
                .href(McpServerCard.getCardUri(landingPageUri))
                .type(McpServerCard.MEDIA_TYPE)
                .title("MCP server card")
                .build()));
  }

  @Override
  public List<AiCatalogEntry> getAiCatalogEntries(OgcApiDataV2 apiData, URI landingPageUri) {
    return List.of(
        new ImmutableAiCatalogEntry.Builder()
            .identifier(McpServerCard.getCatalogIdentifier(apiData, landingPageUri))
            .displayName(apiData.getLabel())
            .type(McpServerCard.MEDIA_TYPE)
            .url(URI.create(McpServerCard.getCardUri(landingPageUri)))
            .build());
  }
}
