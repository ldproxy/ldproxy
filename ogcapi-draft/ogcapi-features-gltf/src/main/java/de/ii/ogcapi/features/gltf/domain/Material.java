/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.domain;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.google.common.hash.Funnel;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import org.immutables.value.Value;

@Value.Immutable
@Value.Style(deepImmutablesDetection = true)
@JsonDeserialize(builder = ImmutableMaterial.Builder.class)
public interface Material {

  @SuppressWarnings("UnstableApiUsage")
  Funnel<Material> FUNNEL =
      (from, into) -> {
        PbrMetallicRoughness.FUNNEL.funnel(from.getPbrMetallicRoughness(), into);
        from.getName().ifPresent(v -> into.putString(v, StandardCharsets.UTF_8));
        from.getDoubleSided().ifPresent(into::putBoolean);
        from.getExtensions().keySet().forEach(v -> into.putString(v, StandardCharsets.UTF_8));
      };

  PbrMetallicRoughness getPbrMetallicRoughness();

  Optional<String> getName();

  Optional<Boolean> getDoubleSided();

  /** Extensions may be empty objects, they must not be dropped. */
  @JsonInclude(value = JsonInclude.Include.NON_EMPTY, content = JsonInclude.Include.ALWAYS)
  Map<String, Object> getExtensions();
}
