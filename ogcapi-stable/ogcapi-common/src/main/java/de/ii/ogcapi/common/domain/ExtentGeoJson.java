/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.common.domain;

import de.ii.xtraplatform.crs.domain.BoundingBox;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** GeoJSON for a map with the clusters in a spatial extent. */
final class ExtentGeoJson {

  /** Clusters smaller than this part of the overall extent are not visible as a polygon. */
  private static final double MIN_RELATIVE_SIZE = 0.01;

  private ExtentGeoJson() {}

  /**
   * @param bboxes the overall bounding box, followed by the bounding boxes of the clusters
   * @return a feature collection with the outline of the overall bounding box as a line and the
   *     clusters as polygons, or as points, if they are too small
   */
  static String of(List<BoundingBox> bboxes) {
    BoundingBox overall = bboxes.get(0);
    double minSize = size(overall) * MIN_RELATIVE_SIZE;

    return Stream.concat(
            Stream.of(geometry("LineString", ring(overall))),
            bboxes.stream()
                .skip(1)
                .map(
                    bbox ->
                        size(bbox) < minSize
                            ? geometry("Point", center(bbox))
                            : geometry("Polygon", "[" + ring(bbox) + "]")))
        .map(geometry -> "{\"type\":\"Feature\",\"properties\":{},\"geometry\":" + geometry + "}")
        .collect(Collectors.joining(",", "{\"type\":\"FeatureCollection\",\"features\":[", "]}"));
  }

  private static String geometry(String type, String coordinates) {
    return "{\"type\":\"" + type + "\",\"coordinates\":" + coordinates + "}";
  }

  private static String ring(BoundingBox bbox) {
    return Stream.of(
            position(bbox.getXmin(), bbox.getYmin()),
            position(bbox.getXmax(), bbox.getYmin()),
            position(bbox.getXmax(), bbox.getYmax()),
            position(bbox.getXmin(), bbox.getYmax()),
            position(bbox.getXmin(), bbox.getYmin()))
        .collect(Collectors.joining(",", "[", "]"));
  }

  private static String center(BoundingBox bbox) {
    return position((bbox.getXmin() + bbox.getXmax()) / 2, (bbox.getYmin() + bbox.getYmax()) / 2);
  }

  private static String position(double lon, double lat) {
    return String.format(Locale.US, "[%.7f,%.7f]", lon, lat);
  }

  private static double size(BoundingBox bbox) {
    return Math.max(bbox.getXmax() - bbox.getXmin(), bbox.getYmax() - bbox.getYmin());
  }
}
