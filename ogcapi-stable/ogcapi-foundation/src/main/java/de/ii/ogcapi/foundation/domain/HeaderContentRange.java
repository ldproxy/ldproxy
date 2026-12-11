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
import java.util.Set;

/**
 * The response header `Content-Range` of a part of a stored document. The subclass of a building
 * block states the building block; the header applies to the GET operation at the path of the
 * document.
 */
public abstract class HeaderContentRange extends ApiExtensionCache implements ApiHeader {

  private final Schema<?> schema = new StringSchema().example("bytes 0-1023/473571996");
  private final SchemaValidator schemaValidator;
  private final String definitionPath;

  protected HeaderContentRange(SchemaValidator schemaValidator, String definitionPath) {
    super();
    this.schemaValidator = schemaValidator;
    this.definitionPath = definitionPath;
  }

  @Override
  public String getName() {
    return "Content-Range";
  }

  @Override
  public String getDescription() {
    return "The range of bytes in the response and the size of the whole document, e.g. `bytes 0-1023/473571996`.";
  }

  @Override
  public boolean isResponseHeader() {
    return true;
  }

  @Override
  public Set<String> getResponseStatusCodes() {
    return Set.of(ApiOperation.STATUS_206);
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
