/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.domain;

import com.google.common.collect.ImmutableList;
import de.ii.xtraplatform.crs.domain.BoundingBox;
import de.ii.xtraplatform.entities.domain.ChangingValue;
import de.ii.xtraplatform.features.domain.ExtentClusters;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.immutables.value.Value;

/** The clusters in the spatial extent of a collection. Every feature is inside one of them. */
@Value.Immutable
public interface ChangingSpatialExtentClusters extends ChangingValue<List<BoundingBox>> {

  @Override
  List<BoundingBox> getValue();

  int getMaxClusters();

  static ChangingSpatialExtentClusters of(List<BoundingBox> clusters, int maxClusters) {
    return new ImmutableChangingSpatialExtentClusters.Builder()
        .value(clusters)
        .maxClusters(maxClusters)
        .build();
  }

  /**
   * @param clusters the clusters of the collections
   * @param extents the spatial extents of the collections without clusters
   * @return the clusters of all collections, at most the largest maximum number of a collection;
   *     empty, if there are no clusters or if an extent crosses the antimeridian
   */
  static List<BoundingBox> combine(
      List<ChangingSpatialExtentClusters> clusters, List<BoundingBox> extents) {
    int maxClusters =
        clusters.stream().mapToInt(ChangingSpatialExtentClusters::getMaxClusters).max().orElse(0);

    if (maxClusters < 2 || extents.stream().anyMatch(bbox -> bbox.getXmin() > bbox.getXmax())) {
      return List.of();
    }

    return ExtentClusters.of(
        Stream.concat(clusters.stream().flatMap(c -> c.getValue().stream()), extents.stream())
            .toList(),
        maxClusters);
  }

  @Override
  default Optional<ChangingValue<List<BoundingBox>>> updateWith(
      ChangingValue<List<BoundingBox>> delta) {
    List<BoundingBox> added =
        delta.getValue().stream()
            .filter(bbox -> getValue().stream().noneMatch(cluster -> contains(cluster, bbox)))
            .toList();

    if (added.isEmpty()) {
      return Optional.empty();
    }

    return Optional.of(
        of(
            ExtentClusters.of(
                ImmutableList.<BoundingBox>builder().addAll(getValue()).addAll(added).build(),
                getMaxClusters()),
            getMaxClusters()));
  }

  private static boolean contains(BoundingBox cluster, BoundingBox bbox) {
    return cluster.getEpsgCrs().equals(bbox.getEpsgCrs())
        && cluster.getXmin() <= bbox.getXmin()
        && cluster.getYmin() <= bbox.getYmin()
        && cluster.getXmax() >= bbox.getXmax()
        && cluster.getYmax() >= bbox.getYmax()
        && (!cluster.is3d()
            || !bbox.is3d()
            || cluster.getZmin() <= bbox.getZmin() && cluster.getZmax() >= bbox.getZmax());
  }
}
