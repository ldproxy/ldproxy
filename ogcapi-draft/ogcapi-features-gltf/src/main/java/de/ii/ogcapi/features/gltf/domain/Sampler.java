/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.domain;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.google.common.hash.Funnel;
import org.immutables.value.Value;

@Value.Immutable
@Value.Style(deepImmutablesDetection = true)
@JsonDeserialize(builder = ImmutableSampler.Builder.class)
public interface Sampler {

  @SuppressWarnings("UnstableApiUsage")
  Funnel<Sampler> FUNNEL =
      (from, into) -> {
        into.putInt(from.getMagFilter());
        into.putInt(from.getMinFilter());
        into.putInt(from.getWrapS());
        into.putInt(from.getWrapT());
      };

  int getMagFilter();

  int getMinFilter();

  int getWrapS();

  int getWrapT();
}
