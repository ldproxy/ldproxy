/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** The semantic surface types with the codes and labels that are used in the glTF metadata. */
enum SurfaceType {
  ROOF(0, "roof"),
  GROUND(1, "ground"),
  WALL(2, "wall"),
  CLOSURE(3, "closure"),
  OUTER_CEILING(4, "outer ceiling"),
  OUTER_FLOOR(5, "outer floor"),
  WINDOW(6, "window"),
  DOOR(7, "door"),
  INTERIOR_WALL(8, "interior wall"),
  CEILING(9, "ceiling"),
  FLOOR(10, "floor"),
  UNKNOWN(255, "unknown");

  private final byte code;
  private final String label;
  private final String normalizedLabel;

  SurfaceType(int code, String label) {
    this.code = (byte) code;
    this.label = label;
    this.normalizedLabel = normalize(label);
  }

  byte getCode() {
    return code;
  }

  String getLabel() {
    return label;
  }

  /**
   * Accepts the labels ("outer ceiling") as well as variants of the class names in CityGML
   * ("OuterCeilingSurface", "outerceiling") and 3DCityDB ("OuterBuildingCeilingSurface").
   */
  static SurfaceType of(Optional<String> type) {
    String name = type.map(SurfaceType::normalize).orElse(UNKNOWN.normalizedLabel);

    return Arrays.stream(values())
        .filter(surfaceType -> surfaceType.normalizedLabel.equals(name))
        .findFirst()
        .orElse(UNKNOWN);
  }

  private static String normalize(String type) {
    return type.toLowerCase(Locale.ROOT).replaceAll("[ _]|building|surface$", "");
  }
}
