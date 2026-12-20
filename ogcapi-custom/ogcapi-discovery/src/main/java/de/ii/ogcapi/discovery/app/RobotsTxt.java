/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.discovery.domain.DiscoveryConfiguration;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.xtraplatform.blobs.domain.ResourceStore;
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore;
import de.ii.xtraplatform.services.domain.ServiceData;
import de.ii.xtraplatform.services.domain.ServiceRootResourceProvider;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code robots.txt} at the root of the deployment. Crawlers may retrieve everything except the
 * paths that an API excludes with {@code robotsTxtDisallow}. A file {@code robots.txt} in the
 * resource store directory {@code root-resources} replaces the generated one.
 */
@Singleton
@AutoBind
public class RobotsTxt implements ServiceRootResourceProvider {

  static final String MEDIA_TYPE = "text/plain; charset=utf-8";

  private final EntityDataDefaultsStore defaultsStore;
  private final ResourceStore rootResourcesStore;

  @Inject
  public RobotsTxt(EntityDataDefaultsStore defaultsStore, ResourceStore resourceStore) {
    this.defaultsStore = defaultsStore;
    this.rootResourcesStore = resourceStore.with(DiscoverySupport.ROOT_RESOURCES_DIR);
  }

  @Override
  public String getPath() {
    return ROBOTS_TXT;
  }

  @Override
  public Optional<Response> getResource(
      List<ServiceData> services, URICustomizer rootUri, Map<String, String> queryParameters) {
    if (!DiscoverySupport.isAvailable(services, defaultsStore)) {
      return Optional.empty();
    }

    Optional<Response> custom =
        DiscoverySupport.getCustomFile(rootResourcesStore, ROBOTS_TXT, MEDIA_TYPE);
    if (custom.isPresent()) {
      return custom;
    }

    return Optional.of(
        Response.ok(
                getRobotsTxt(
                    DiscoverySupport.getApis(services),
                    rootUri,
                    DiscoverySupport.getDiscoveryDefaults(defaultsStore)
                        .getRobotsTxtContentSignal()),
                MEDIA_TYPE)
            .build());
  }

  static String getRobotsTxt(List<OgcApiDataV2> apis, URICustomizer rootUri, String contentSignal) {
    StringBuilder robotsTxt = new StringBuilder("User-agent: *\n");

    if (Objects.nonNull(contentSignal) && !contentSignal.isBlank()) {
      robotsTxt.append("Content-Signal: ").append(contentSignal.trim()).append('\n');
    }

    List<String> disallow =
        apis.stream()
            .flatMap(
                api -> {
                  String apiPath = DiscoverySupport.getLandingPageUri(rootUri, api).getPath();
                  return api
                      .getExtension(DiscoveryConfiguration.class)
                      .map(DiscoveryConfiguration::getRobotsTxtDisallow)
                      .orElse(List.of())
                      .stream()
                      .filter(path -> !path.isBlank())
                      .map(path -> apiPath + (path.startsWith("/") ? "" : "/") + path.trim());
                })
            .distinct()
            .toList();

    if (disallow.isEmpty()) {
      robotsTxt.append("Disallow:\n");
    } else {
      disallow.forEach(path -> robotsTxt.append("Disallow: ").append(path).append('\n'));
    }

    return robotsTxt.toString();
  }
}
