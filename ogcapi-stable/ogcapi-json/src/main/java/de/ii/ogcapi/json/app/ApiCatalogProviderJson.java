/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.json.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.foundation.domain.ApiCatalog;
import de.ii.ogcapi.foundation.domain.ApiCatalogProvider;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiSecurityInfo;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore;
import de.ii.xtraplatform.services.domain.ServiceData;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URISyntaxException;
import java.security.Principal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Singleton
@AutoBind
public class ApiCatalogProviderJson extends ApiCatalogProvider {

  @Inject
  public ApiCatalogProviderJson(
      I18n i18n,
      EntityDataDefaultsStore defaultsStore,
      ExtensionRegistry extensionRegistry,
      ApiSecurityInfo apiSecurityInfo) {
    super(i18n, defaultsStore, extensionRegistry, apiSecurityInfo);
  }

  @Override
  public ApiMediaType getApiMediaType() {
    return ApiMediaType.JSON_MEDIA_TYPE;
  }

  @Override
  public MediaType getMediaType() {
    return getApiMediaType().type();
  }

  // TODO: add locale parameter in ServiceListing.getServiceListing() in xtraplatform
  @Override
  public Response getServiceListing(
      List<ServiceData> apis,
      URICustomizer uriCustomizer,
      Map<String, String> queryParameters,
      Optional<Principal> user,
      Optional<Locale> language)
      throws URISyntaxException {
    ApiCatalog apiCatalog = getCatalog(apis, uriCustomizer, language, queryParameters, user);

    return withLinkHeaders(Response.ok(), apiCatalog).entity(apiCatalog).build();
  }
}
