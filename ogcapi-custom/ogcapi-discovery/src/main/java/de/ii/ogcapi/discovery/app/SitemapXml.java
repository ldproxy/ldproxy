/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import com.google.common.escape.Escaper;
import com.google.common.xml.XmlEscapers;
import de.ii.ogcapi.collections.domain.CollectionsConfiguration;
import de.ii.ogcapi.discovery.domain.DiscoveryLinkExtension;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.html.domain.HtmlConfiguration;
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
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * {@code sitemap.xml} at the root of the deployment with the HTML pages that search engines may
 * index: the API overview, and the landing page, the collections, each collection and the pages of
 * the enabled {@link DiscoveryLinkExtension}s (stored queries, processes) of every API that does
 * not set {@code noIndexEnabled}. There is no sitemap if no API may be indexed. A file {@code
 * sitemap.xml} in the resource store directory {@code root-resources} replaces the generated one.
 */
@Singleton
@AutoBind
public class SitemapXml implements ServiceRootResourceProvider {

  static final String MEDIA_TYPE = "application/xml; charset=utf-8";

  private static final String COLLECTIONS = "collections";
  private static final Escaper ESCAPER = XmlEscapers.xmlContentEscaper();

  private final ExtensionRegistry extensionRegistry;
  private final EntityDataDefaultsStore defaultsStore;
  private final ResourceStore rootResourcesStore;

  @Inject
  public SitemapXml(
      ExtensionRegistry extensionRegistry,
      EntityDataDefaultsStore defaultsStore,
      ResourceStore resourceStore) {
    this.extensionRegistry = extensionRegistry;
    this.defaultsStore = defaultsStore;
    this.rootResourcesStore = resourceStore.with(DiscoverySupport.ROOT_RESOURCES_DIR);
  }

  @Override
  public String getPath() {
    return SITEMAP_XML;
  }

  @Override
  public Optional<Response> getResource(
      List<ServiceData> services, URICustomizer rootUri, Map<String, String> queryParameters) {
    if (!DiscoverySupport.isAvailable(services, defaultsStore)) {
      return Optional.empty();
    }

    Optional<Response> custom =
        DiscoverySupport.getCustomFile(rootResourcesStore, SITEMAP_XML, MEDIA_TYPE);
    if (custom.isPresent()) {
      return custom;
    }

    return getSitemapXml(
            DiscoverySupport.getApis(services),
            rootUri,
            isOverviewIndexable(defaultsStore),
            this::getSitemapPaths)
        .map(sitemap -> Response.ok(sitemap, MEDIA_TYPE).build());
  }

  private List<String> getSitemapPaths(OgcApiDataV2 api) {
    return extensionRegistry.getExtensionsForType(DiscoveryLinkExtension.class).stream()
        .filter(extension -> extension.isEnabledForApi(api))
        .flatMap(extension -> extension.getSitemapPaths(api).stream())
        .toList();
  }

  /** Whether a sitemap exists, either the file in the resource store or a generated one. */
  static boolean hasSitemap(List<OgcApiDataV2> apis, ResourceStore rootResourcesStore) {
    try {
      if (rootResourcesStore.has(Path.of(SITEMAP_XML))) {
        return true;
      }
    } catch (IOException e) {
      throw new UncheckedIOException(
          String.format("Could not read '%s' from the resource store.", SITEMAP_XML), e);
    }
    return apis.stream().anyMatch(SitemapXml::isIndexable);
  }

  /**
   * @return the sitemap, if at least one API may be indexed
   */
  // the length depends on the number of APIs and collections, a presized buffer would be a guess
  @SuppressWarnings("PMD.InsufficientStringBufferDeclaration")
  static Optional<String> getSitemapXml(
      List<OgcApiDataV2> apis,
      URICustomizer rootUri,
      boolean overviewIndexable,
      Function<OgcApiDataV2, List<String>> sitemapPaths) {
    List<String> urls = getUrls(apis, rootUri, overviewIndexable, sitemapPaths);
    if (urls.isEmpty()) {
      return Optional.empty();
    }

    StringBuilder sitemap =
        new StringBuilder(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
    urls.forEach(
        url -> sitemap.append("  <url><loc>").append(ESCAPER.escape(url)).append("</loc></url>\n"));
    sitemap.append("</urlset>\n");

    return Optional.of(sitemap.toString());
  }

  private static List<String> getUrls(
      List<OgcApiDataV2> apis,
      URICustomizer rootUri,
      boolean overviewIndexable,
      Function<OgcApiDataV2, List<String>> sitemapPaths) {
    List<OgcApiDataV2> indexableApis = apis.stream().filter(SitemapXml::isIndexable).toList();
    if (indexableApis.isEmpty()) {
      return List.of();
    }

    List<String> urls = new ArrayList<>();
    if (overviewIndexable) {
      urls.add(rootUri.copy().clearParameters().ensureTrailingSlash().toString());
    }
    indexableApis.forEach(
        api -> {
          String landingPage = DiscoverySupport.getLandingPageUri(rootUri, api).toString();
          urls.add(landingPage);

          List<String> collectionIds = getCollectionIds(api);
          if (!collectionIds.isEmpty()) {
            urls.add(landingPage + "/" + COLLECTIONS);
            collectionIds.forEach(
                collectionId -> urls.add(landingPage + "/" + COLLECTIONS + "/" + collectionId));
          }

          sitemapPaths.apply(api).forEach(path -> urls.add(landingPage + "/" + path));
        });

    return urls;
  }

  /** An API may be indexed if it has HTML pages and does not set {@code noIndexEnabled}. */
  static boolean isIndexable(OgcApiDataV2 api) {
    return isIndexable(api.getExtension(HtmlConfiguration.class));
  }

  private static boolean isIndexable(Optional<HtmlConfiguration> htmlConfiguration) {
    return htmlConfiguration
        .filter(ExtensionConfiguration::isEnabled)
        .filter(html -> !Boolean.TRUE.equals(html.getNoIndexEnabled()))
        .isPresent();
  }

  private static List<String> getCollectionIds(OgcApiDataV2 api) {
    if (api.getExtension(CollectionsConfiguration.class)
        .filter(ExtensionConfiguration::isEnabled)
        .isEmpty()) {
      return List.of();
    }

    return api.getCollections().values().stream()
        .filter(FeatureTypeConfigurationOgcApi::getEnabled)
        .map(FeatureTypeConfigurationOgcApi::getId)
        .sorted(Comparator.naturalOrder())
        .toList();
  }

  private static boolean isOverviewIndexable(EntityDataDefaultsStore defaultsStore) {
    return isIndexable(DiscoverySupport.getDefaults(defaultsStore, HtmlConfiguration.class));
  }
}
