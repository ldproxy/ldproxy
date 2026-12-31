/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app;

import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiMediaTypeContent;
import de.ii.ogcapi.foundation.domain.FormatExtension;
import de.ii.ogcapi.foundation.domain.ImmutableApiMediaType;
import de.ii.ogcapi.foundation.domain.ImmutableApiMediaTypeContent;
import io.swagger.v3.oas.models.media.Schema;
import jakarta.ws.rs.core.MediaType;

/**
 * The server card, with its own media type and, for clients that only ask for {@code
 * application/json}, as plain JSON with the same content. A lower quality keeps the media type of
 * the server card for {@code Accept: *}{@code /*}.
 */
public final class FormatServerCard implements FormatExtension {

  public static final FormatServerCard CARD =
      new FormatServerCard(MediaType.valueOf(McpServerCard.MEDIA_TYPE), 1000);
  public static final FormatServerCard JSON =
      new FormatServerCard(MediaType.APPLICATION_JSON_TYPE, 900);

  private final ApiMediaType mediaType;
  private final ApiMediaTypeContent content;

  private FormatServerCard(MediaType type, int qs) {
    this.mediaType =
        new ImmutableApiMediaType.Builder()
            .type(type)
            .label("JSON")
            .parameter("json")
            .qs(qs)
            .build();
    this.content =
        new ImmutableApiMediaTypeContent.Builder()
            .schema(new Schema<>())
            .schemaRef("#/components/schemas/anyjson")
            .ogcApiMediaType(mediaType)
            .build();
  }

  @Override
  public ApiMediaType getMediaType() {
    return mediaType;
  }

  @Override
  public ApiMediaTypeContent getContent() {
    return content;
  }
}
