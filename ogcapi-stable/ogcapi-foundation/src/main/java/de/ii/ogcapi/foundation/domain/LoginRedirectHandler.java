/*
 * Copyright 2023 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.domain;

import com.github.azahnen.dagger.annotations.AutoMultiBind;
import de.ii.xtraplatform.auth.domain.SplitCookie;
import de.ii.xtraplatform.web.domain.LoginHandler;
import de.ii.xtraplatform.web.domain.URICustomizer;
import io.dropwizard.auth.oauth.OAuthCredentialAuthFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.ResponseBuilder;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.apache.hc.core5.net.URIBuilder;

@AutoMultiBind
public interface LoginRedirectHandler extends ApiExtension {
  boolean isEnabledFor(OgcApiDataV2 data, ApiMediaType mediaType);

  Optional<String> getLoginProvider(OgcApiDataV2 data);

  default Optional<Response> redirect(ApiRequestContext requestContext, Set<String> activeScopes) {
    OgcApiDataV2 data = requestContext.getApi().getData();
    if (isEnabledFor(data, requestContext.getMediaType())) {
      return Optional.of(
          redirect(
              data,
              requestContext.getBaseUriCustomizer(),
              requestContext.getUriCustomizer(),
              activeScopes));
    }
    return Optional.empty();
  }

  /**
   * @param baseUri the URI the login path is appended to
   * @param returnUri the URI the user returns to after the login
   */
  default Response redirect(
      OgcApiDataV2 data, URICustomizer baseUri, URICustomizer returnUri, Set<String> activeScopes) {
    URI loginUri = getLoginUri(data, baseUri, returnUri, activeScopes);
    List<String> authCookies =
        SplitCookie.deleteToken(loginUri.getHost(), "https".equals(loginUri.getScheme()));

    ResponseBuilder response = Response.seeOther(loginUri);
    authCookies.forEach(cookie -> response.header("Set-Cookie", cookie));

    return response.build();
  }

  default URI getLoginUri(
      OgcApiDataV2 data, URICustomizer baseUri, URICustomizer returnUri, Set<String> activeScopes) {
    URIBuilder uriBuilder =
        baseUri
            .copy()
            .appendPath(LoginHandler.PATH_LOGIN)
            .addParameter(
                LoginHandler.PARAM_LOGIN_REDIRECT_URI,
                returnUri
                    .copy()
                    .removeParameter(OAuthCredentialAuthFilter.OAUTH_ACCESS_TOKEN_PARAM)
                    .toString());

    if (!activeScopes.isEmpty()) {
      uriBuilder.addParameter(LoginHandler.PARAM_LOGIN_SCOPES, String.join(" ", activeScopes));
    }

    // TODO: the parameter is currently ignored since only one provider is supported
    Optional<String> loginProvider = getLoginProvider(data);
    if (loginProvider.isPresent()) {
      uriBuilder.addParameter("provider_id", loginProvider.get());
    }

    return URI.create(uriBuilder.optimize().toString());
  }
}
