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
import de.ii.ogcapi.discovery.domain.AiCatalogEntry;
import de.ii.ogcapi.discovery.domain.DiscoveryConfiguration;
import de.ii.ogcapi.discovery.domain.DiscoveryLinkExtension;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.xtraplatform.blobs.domain.ResourceStore;
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore;
import de.ii.xtraplatform.services.domain.ServiceData;
import de.ii.xtraplatform.services.domain.ServiceRootResourceProvider;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The AI catalog of the deployment ({@code /.well-known/ai-catalog.json}, AI Catalog specification
 * v0.9): one entry per AI artifact of an API, e.g. the server card of an MCP server. Not available
 * if no API has such an artifact; a file {@code ai-catalog.json} in the resources {@code
 * root-resources} replaces it.
 */
@Singleton
@AutoBind
public class AiCatalogJson implements ServiceRootResourceProvider {

  public static final String PATH = WELL_KNOWN + "/ai-catalog.json";
  public static final String REL = "ai-catalog";
  public static final String MEDIA_TYPE = "application/ai-catalog+json";
  static final String CUSTOM_FILE = "ai-catalog.json";
  static final String SPEC_VERSION = "0.9";

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private final ExtensionRegistry extensionRegistry;
  private final EntityDataDefaultsStore defaultsStore;
  private final ResourceStore rootResourcesStore;

  @Inject
  public AiCatalogJson(
      ExtensionRegistry extensionRegistry,
      EntityDataDefaultsStore defaultsStore,
      ResourceStore resourceStore) {
    this.extensionRegistry = extensionRegistry;
    this.defaultsStore = defaultsStore;
    this.rootResourcesStore = resourceStore.with(DiscoverySupport.ROOT_RESOURCES_DIR);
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

    Optional<Response> custom =
        DiscoverySupport.getCustomFile(rootResourcesStore, CUSTOM_FILE, MEDIA_TYPE);
    if (custom.isPresent()) {
      return custom;
    }

    List<AiCatalogEntry> entries =
        getEntries(extensionRegistry, DiscoverySupport.getApis(services), rootUri);
    if (entries.isEmpty()) {
      return Optional.empty();
    }

    try {
      return Optional.of(
          Response.ok(
                  MAPPER
                      .writerWithDefaultPrettyPrinter()
                      .writeValueAsString(getCatalog(entries))
                      .getBytes(StandardCharsets.UTF_8),
                  MEDIA_TYPE)
              .build());
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Could not write the AI catalog.", e);
    }
  }

  static Map<String, Object> getCatalog(List<AiCatalogEntry> entries) {
    Map<String, Object> catalog = new LinkedHashMap<>();
    catalog.put("specVersion", SPEC_VERSION);
    catalog.put(
        "entries",
        entries.stream()
            .map(
                entry -> {
                  Map<String, Object> item = new LinkedHashMap<>();
                  item.put("identifier", entry.getIdentifier());
                  entry.getDisplayName().ifPresent(name -> item.put("displayName", name));
                  item.put("type", entry.getType());
                  item.put("url", entry.getUrl().toString());
                  return item;
                })
            .toList());
    return catalog;
  }

  // the generated entries of all APIs first, then the configured ones; an entry that several APIs
  // configure, e.g. in the defaults, is listed once
  static List<AiCatalogEntry> getEntries(
      ExtensionRegistry extensionRegistry, List<OgcApiDataV2> apis, URICustomizer rootUri) {
    return Stream.concat(
            apis.stream()
                .flatMap(
                    api ->
                        getGeneratedEntries(
                            extensionRegistry,
                            api,
                            DiscoverySupport.getLandingPageUri(rootUri, api))),
            apis.stream().flatMap(AiCatalogJson::getConfiguredEntries))
        .collect(
            Collectors.toMap(
                AiCatalogEntry::getIdentifier,
                Function.identity(),
                (first, second) -> first,
                LinkedHashMap::new))
        .values()
        .stream()
        .toList();
  }

  static List<AiCatalogEntry> getEntries(
      ExtensionRegistry extensionRegistry, OgcApiDataV2 api, URI landingPageUri) {
    return Stream.concat(
            getGeneratedEntries(extensionRegistry, api, landingPageUri), getConfiguredEntries(api))
        .toList();
  }

  private static Stream<AiCatalogEntry> getGeneratedEntries(
      ExtensionRegistry extensionRegistry, OgcApiDataV2 api, URI landingPageUri) {
    return extensionRegistry.getExtensionsForType(DiscoveryLinkExtension.class).stream()
        .filter(extension -> extension.isEnabledForApi(api))
        .flatMap(extension -> extension.getAiCatalogEntries(api, landingPageUri).stream());
  }

  private static Stream<AiCatalogEntry> getConfiguredEntries(OgcApiDataV2 api) {
    return api
        .getExtension(DiscoveryConfiguration.class)
        .filter(ExtensionConfiguration::isEnabled)
        .stream()
        .flatMap(discovery -> discovery.getAiCatalogEntries().stream());
  }

  /** The catalog exists if a file replaces it or if one of the APIs has an entry. */
  static boolean hasCatalog(
      ExtensionRegistry extensionRegistry,
      ResourceStore rootResourcesStore,
      List<OgcApiDataV2> apis,
      URICustomizer rootUri) {
    return hasCustomFile(rootResourcesStore)
        || !getEntries(extensionRegistry, apis, rootUri).isEmpty();
  }

  static boolean hasCustomFile(ResourceStore rootResourcesStore) {
    try {
      return rootResourcesStore.has(Path.of(CUSTOM_FILE));
    } catch (IOException e) {
      throw new UncheckedIOException(
          String.format("Could not read '%s' from the resource store.", CUSTOM_FILE), e);
    }
  }
}
