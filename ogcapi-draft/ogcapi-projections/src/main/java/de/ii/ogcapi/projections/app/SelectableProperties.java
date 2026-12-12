/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.projections.app;

import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.xtraplatform.features.domain.FeatureSchema;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * The values of the parameters "properties" and "exclude-properties": the name of a property or a
 * path to a property in an object, separated by dots. The name of an object selects the whole
 * object.
 */
final class SelectableProperties {

  private SelectableProperties() {}

  /**
   * The selected properties or, if no property is selected, the feature id property: an empty list
   * of fields in a feature query selects all properties, while the feature id is always included.
   */
  static List<String> orOnlyId(
      List<String> selected,
      FeaturesCoreProviders providers,
      OgcApiDataV2 apiData,
      String collectionId) {
    if (!selected.isEmpty()) {
      return selected;
    }
    return Optional.ofNullable(apiData.getCollections().get(collectionId))
        .flatMap(collectionData -> providers.getFeatureSchema(apiData, collectionData))
        .flatMap(FeatureSchema::getIdProperty)
        .map(FeatureSchema::getFullPathAsString)
        .map(List::of)
        .orElse(selected);
  }

  /**
   * The properties that remain, if the excluded properties are removed; a property is also removed,
   * if an enclosing object is excluded.
   */
  static List<String> remaining(Collection<String> properties, Collection<String> excluded) {
    return properties.stream().filter(property -> !isIncluded(property, excluded)).toList();
  }

  // a property is included in the list by its path or by the path of an enclosing object
  private static boolean isIncluded(String property, Collection<String> paths) {
    return paths.stream()
        .anyMatch(path -> property.equals(path) || property.startsWith(path + "."));
  }
}
