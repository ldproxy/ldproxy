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
 * The request header `Range` of a stored document. The subclass of a building block states the
 * building block; the header applies to the GET operation at the path of the document.
 */
public abstract class HeaderRange extends ApiExtensionCache implements ApiHeader {

  private final Schema<?> schema = new StringSchema().example("bytes=1000000-");
  private final SchemaValidator schemaValidator;
  private final String definitionPath;

  protected HeaderRange(SchemaValidator schemaValidator, String definitionPath) {
    super();
    this.schemaValidator = schemaValidator;
    this.definitionPath = definitionPath;
  }

  @Override
  public String getName() {
    return "Range";
  }

  @Override
  public String getDescription() {
    return "Requests a part of the document, one range of bytes, e.g. to resume an interrupted download: `bytes=first-last`, `bytes=first-` or `bytes=-length` (the last bytes). The response is 206 with the part, or 416 if the range is beyond the document. Several ranges are not supported, the response is then the whole document.";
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
