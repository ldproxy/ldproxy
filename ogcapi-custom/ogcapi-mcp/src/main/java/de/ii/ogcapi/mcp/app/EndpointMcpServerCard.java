/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app;

import static de.ii.ogcapi.foundation.domain.ApiSecurity.GROUP_DISCOVER_READ;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.azahnen.dagger.annotations.AutoBind;
import com.google.common.collect.ImmutableList;
import de.ii.ogcapi.foundation.domain.ApiEndpointDefinition;
import de.ii.ogcapi.foundation.domain.ApiOperation;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.Caching;
import de.ii.ogcapi.foundation.domain.Endpoint;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.FormatExtension;
import de.ii.ogcapi.foundation.domain.ImmutableApiEndpointDefinition;
import de.ii.ogcapi.foundation.domain.ImmutableOgcApiResourceAuxiliary;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameter;
import de.ii.ogcapi.mcp.domain.McpConfiguration;
import de.ii.ogcapi.mcp.domain.McpServer;
import de.ii.xtraplatform.base.domain.ETag;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.EntityTag;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * @title MCP Server Card
 * @path mcp/server-card
 * @langEn The server card of the MCP server (MCP extension `io.modelcontextprotocol/server-card`):
 *     identity and connection details for clients that discover the server before they connect.
 * @langDe Die Server-Card des MCP-Servers (MCP-Erweiterung `io.modelcontextprotocol/server-card`):
 *     Identität und Verbindungsangaben für Clients, die den Server vor dem Verbinden ermitteln.
 */
@Singleton
@AutoBind
public class EndpointMcpServerCard extends Endpoint {

  private static final List<String> TAGS = ImmutableList.of("MCP");
  // recommended by the server card specification, unless the API configures the caching
  private static final String DEFAULT_CACHE_CONTROL = "public, max-age=3600";
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private final McpServer mcpServer;

  @Inject
  public EndpointMcpServerCard(McpServer mcpServer, ExtensionRegistry extensionRegistry) {
    super(extensionRegistry);
    this.mcpServer = mcpServer;
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return McpConfiguration.class;
  }

  @Override
  public List<? extends FormatExtension> getResourceFormats() {
    return List.of(FormatServerCard.CARD, FormatServerCard.JSON);
  }

  @Override
  protected ApiEndpointDefinition computeDefinition(OgcApiDataV2 apiData) {
    ImmutableApiEndpointDefinition.Builder definitionBuilder =
        new ImmutableApiEndpointDefinition.Builder()
            .apiEntrypoint("mcp")
            .sortPriority(ApiEndpointDefinition.SORT_PRIORITY_CONFORMANCE);
    String path = "/mcp/" + McpServerCard.PATH;
    List<OgcApiQueryParameter> queryParameters =
        getQueryParameters(extensionRegistry, apiData, path);
    String operationSummary = "MCP server card";
    Optional<String> operationDescription =
        Optional.of(
            "Identity and connection details of the MCP server for clients that discover the"
                + " server before they connect.");
    ImmutableOgcApiResourceAuxiliary.Builder resourceBuilder =
        new ImmutableOgcApiResourceAuxiliary.Builder().path(path);
    ApiOperation.getResource(
            apiData,
            path,
            false,
            queryParameters,
            ImmutableList.of(),
            getResponseContent(apiData),
            operationSummary,
            operationDescription,
            Optional.empty(),
            getOperationId("getMcpServerCard"),
            GROUP_DISCOVER_READ,
            TAGS,
            McpBuildingBlock.MATURITY,
            McpBuildingBlock.SPEC)
        .ifPresent(operation -> resourceBuilder.putOperations("GET", operation));
    definitionBuilder.putResources(path, resourceBuilder.build());

    return definitionBuilder.build();
  }

  @Path("/" + McpServerCard.PATH)
  @GET
  public Response getServerCard(@Context OgcApi api, @Context ApiRequestContext requestContext) {
    OgcApiDataV2 apiData = api.getData();
    byte[] content;
    try {
      content =
          MAPPER
              .writerWithDefaultPrettyPrinter()
              .writeValueAsBytes(
                  McpServerCard.of(
                      apiData,
                      URI.create(requestContext.getApiUri()),
                      mcpServer.getProtocolVersions()));
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Could not write the MCP server card.", e);
    }

    EntityTag etag = ETag.from(content);
    Response.ResponseBuilder notModified =
        requestContext
            .getRequest()
            .map(request -> request.evaluatePreconditions(etag))
            .orElse(null);
    if (Objects.nonNull(notModified)) {
      return notModified.build();
    }

    return Response.ok(content, requestContext.getMediaType().type())
        .tag(etag)
        .header(
            HttpHeaders.CACHE_CONTROL,
            apiData.getDefaultCaching().map(Caching::getCacheControl).orElse(DEFAULT_CACHE_CONTROL))
        .build();
  }
}
