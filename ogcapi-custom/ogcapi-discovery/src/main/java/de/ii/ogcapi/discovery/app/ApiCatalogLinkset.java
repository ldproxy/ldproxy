/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.app;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.discovery.domain.DiscoveryLinkExtension;
import de.ii.ogcapi.foundation.domain.ApiCatalogEntry;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.Link;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore;
import de.ii.xtraplatform.services.domain.ServiceData;
import de.ii.xtraplatform.services.domain.ServiceRootResourceProvider;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The API catalog of the deployment as a linkset ({@code /.well-known/api-catalog}, RFC 9727). The
 * first entry lists the landing pages of all APIs as items, every further entry the links of one
 * API to its definition and documentation, or the links of a further service of an API, e.g. its
 * MCP server.
 */
@Singleton
@AutoBind
public class ApiCatalogLinkset implements ServiceRootResourceProvider {

  public static final String PATH = WELL_KNOWN + "/api-catalog";
  public static final String REL = "api-catalog";
  public static final String MEDIA_TYPE =
      "application/linkset+json; profile=\"https://www.rfc-editor.org/info/rfc9727\"";
  public static final String LINK_TYPE = "application/linkset+json";

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private final ExtensionRegistry extensionRegistry;
  private final EntityDataDefaultsStore defaultsStore;

  @Inject
  public ApiCatalogLinkset(
      ExtensionRegistry extensionRegistry, EntityDataDefaultsStore defaultsStore) {
    this.extensionRegistry = extensionRegistry;
    this.defaultsStore = defaultsStore;
  }

  @Override
  public String getPath() {
    return PATH;
  }

  @Override
  public Optional<Response> getResource(
      List<ServiceData> services, URICustomizer rootUri, Map<String, String> queryParameters) {
    if (!DiscoverySupport.isAvailable(services, defaultsStore)) {
      return Optional.empty();
    }

    String self = DiscoverySupport.getRootResourceUri(rootUri, PATH);

    try {
      byte[] content =
          MAPPER
              .writerWithDefaultPrettyPrinter()
              .writeValueAsString(
                  getLinkset(
                      services,
                      DiscoverySupport.getFoundationDefaults(defaultsStore)
                          .getApiCatalogAdditionalEntries(),
                      rootUri,
                      self))
              .getBytes(StandardCharsets.UTF_8);

      return Optional.of(
          Response.ok(content, MEDIA_TYPE)
              .links(jakarta.ws.rs.core.Link.fromUri(self).rel(REL).type(LINK_TYPE).build())
              .build());
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Could not write the API catalog.", e);
    }
  }

  Map<String, Object> getLinkset(
      List<ServiceData> services,
      List<ApiCatalogEntry> additionalEntries,
      URICustomizer rootUri,
      String self) {
    List<OgcApiDataV2> apis = DiscoverySupport.getApis(services);
    List<Map<String, Object>> linkset = new ArrayList<>();

    List<Map<String, Object>> items = new ArrayList<>();
    for (OgcApiDataV2 api : apis) {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("href", DiscoverySupport.getLandingPageUri(rootUri, api).toString());
      item.put("title", api.getLabel());
      items.add(item);
    }
    for (ApiCatalogEntry additionalEntry : additionalEntries) {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("href", additionalEntry.getLandingPageUri().toString());
      additionalEntry.getTitle().ifPresent(title -> item.put("title", title));
      items.add(item);
    }
    Map<String, Object> catalog = new LinkedHashMap<>();
    catalog.put("anchor", self);
    catalog.put("item", items);
    linkset.add(catalog);

    for (OgcApiDataV2 api : apis) {
      URI landingPage = DiscoverySupport.getLandingPageUri(rootUri, api);
      Map<String, Object> entry =
          getContext(
              landingPage.toString(),
              DiscoverySupport.getApiLinks(extensionRegistry, landingPage, api));
      if (entry.size() > 1) {
        linkset.add(entry);
      }

      extensionRegistry.getExtensionsForType(DiscoveryLinkExtension.class).stream()
          .filter(extension -> extension.isEnabledForApi(api))
          .flatMap(
              extension -> extension.getApiCatalogContexts(api, landingPage).entrySet().stream())
          .map(context -> getContext(context.getKey(), context.getValue()))
          .filter(context -> context.size() > 1)
          .forEach(linkset::add);
    }

    return Map.of("linkset", linkset);
  }

  /** A link context of the linkset: the anchor and the link targets by relation type. */
  private static Map<String, Object> getContext(String anchor, List<Link> links) {
    Map<String, Object> context = new LinkedHashMap<>();
    context.put("anchor", anchor);
    for (Link link : links) {
      @SuppressWarnings("unchecked")
      List<Map<String, Object>> targets =
          (List<Map<String, Object>>)
              context.computeIfAbsent(link.getRel(), rel -> new ArrayList<>());
      Map<String, Object> target = new LinkedHashMap<>();
      target.put("href", link.getHref());
      if (Objects.nonNull(link.getType())) {
        target.put("type", link.getType());
      }
      if (Objects.nonNull(link.getTitle())) {
        target.put("title", link.getTitle());
      }
      targets.add(target);
    }
    return context;
  }
}
