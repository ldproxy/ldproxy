/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.domain;

import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;

/**
 * The request header `If-Range` of a stored document. The subclass of a building block states the
 * building block; the header applies to the GET operation at the path of the document.
 */
public abstract class HeaderIfRange extends ApiExtensionCache implements ApiHeader {

  private final Schema<?> schema =
      new StringSchema().example("\"f35b007595c55a34daf4659eec8b1df8\"");
  private final SchemaValidator schemaValidator;
  private final String definitionPath;

  protected HeaderIfRange(SchemaValidator schemaValidator, String definitionPath) {
    super();
    this.schemaValidator = schemaValidator;
    this.definitionPath = definitionPath;
  }

  @Override
  public String getName() {
    return "If-Range";
  }

  @Override
  public String getDescription() {
    return "Together with `Range`: the entity tag or the time of the document of which the client has a part. If the document has changed since, the response is the whole document.";
  }

  @Override
  public boolean isRequestHeader() {
    return true;
  }

  @Override
  public Schema<?> getSchema(OgcApiDataV2 apiData) {
    return schema;
  }

  @Override
  public SchemaValidator getSchemaValidator() {
    return schemaValidator;
  }

  @Override
  public boolean isApplicable(OgcApiDataV2 apiData, String definitionPath, HttpMethods method) {
    return computeIfAbsent(
        this.getClass().getCanonicalName() + apiData.hashCode() + definitionPath + method.name(),
        () ->
            method == HttpMethods.GET
                && this.definitionPath.equals(definitionPath)
                && isEnabledForApi(apiData));
  }
}
