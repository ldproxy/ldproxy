/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.html.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.html.domain.HtmlConfiguration;
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore;
import de.ii.xtraplatform.services.domain.ServiceInjectableContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import java.util.Objects;

/**
 * Adds {@code X-Robots-Tag: noindex} to all responses of an API with {@code noIndexEnabled}, and to
 * the API overview if the default is {@code noIndexEnabled}. Unlike the meta tag in the HTML pages,
 * the header also covers JSON and all other formats.
 */
@Singleton
@AutoBind
public class NoIndexHeaderFilter implements ContainerResponseFilter {

  static final String X_ROBOTS_TAG = "X-Robots-Tag";
  static final String NOINDEX = "noindex";

  private final EntityDataDefaultsStore defaultsStore;

  @Inject
  public NoIndexHeaderFilter(EntityDataDefaultsStore defaultsStore) {
    this.defaultsStore = defaultsStore;
  }

  @Override
  public void filter(
      ContainerRequestContext requestContext, ContainerResponseContext responseContext) {
    if (responseContext.getHeaders().containsKey(X_ROBOTS_TAG)) {
      return;
    }

    Object service = requestContext.getProperty(ServiceInjectableContext.SERVICE_CONTEXT_KEY);
    boolean noIndex;

    if (service instanceof OgcApi api) {
      noIndex =
          api.getData()
              .getExtension(HtmlConfiguration.class)
              .map(HtmlConfiguration::getNoIndexEnabled)
              .map(Boolean.TRUE::equals)
              .orElse(false);
    } else if (isApiOverview(requestContext.getUriInfo().getPath())) {
      noIndex =
          Boolean.TRUE.equals(
              ApiCatalogProviderHtml.getHtmlConfigurationDefaults(defaultsStore)
                  .getNoIndexEnabled());
    } else {
      return;
    }

    if (noIndex) {
      responseContext.getHeaders().add(X_ROBOTS_TAG, NOINDEX);
    }
  }

  private static boolean isApiOverview(String path) {
    return Objects.isNull(path) || path.isEmpty() || "/".equals(path);
  }
}
