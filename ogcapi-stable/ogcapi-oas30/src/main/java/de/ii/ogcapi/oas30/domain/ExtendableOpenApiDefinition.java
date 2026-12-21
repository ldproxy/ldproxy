/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.oas30.domain;

import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.xtraplatform.web.domain.URICustomizer;
import io.swagger.v3.oas.models.OpenAPI;
import jakarta.ws.rs.core.Response;

/** The OpenAPI definition of an API, built from the definitions of its building blocks. */
public interface ExtendableOpenApiDefinition {

  /**
   * @param type "yaml" for YAML, otherwise JSON
   * @param requestUriCustomizer the URI of the request
   * @param apiData the API
   * @return the response with the serialized definition
   */
  Response getOpenApi(String type, URICustomizer requestUriCustomizer, OgcApiDataV2 apiData);

  /**
   * @param requestUriCustomizer the URI of the request, it determines the server URL
   * @param apiData the API
   * @return the definition as a model, e.g. for other representations of the definition
   */
  OpenAPI getOpenApiModel(URICustomizer requestUriCustomizer, OgcApiDataV2 apiData);
}
