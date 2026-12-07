/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.geometry.simplification.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.features.core.domain.FeatureQueryParameter;
import de.ii.ogcapi.features.core.domain.FeaturesCoreConfiguration;
import de.ii.ogcapi.foundation.domain.ConformanceClass;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExternalDocumentation;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.OgcApiQueryParameterBase;
import de.ii.ogcapi.foundation.domain.QueryParameterSet;
import de.ii.ogcapi.foundation.domain.SchemaValidator;
import de.ii.ogcapi.foundation.domain.SpecificationMaturity;
import de.ii.ogcapi.foundation.domain.TypedQueryParameter;
import de.ii.xtraplatform.crs.domain.CrsInfo;
import de.ii.xtraplatform.crs.domain.EpsgCrs;
import de.ii.xtraplatform.crs.domain.OgcCrs;
import de.ii.xtraplatform.features.domain.ImmutableFeatureQuery.Builder;
import io.swagger.v3.oas.models.media.NumberSchema;
import io.swagger.v3.oas.models.media.Schema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import javax.measure.IncommensurableException;
import javax.measure.UnconvertibleException;
import javax.measure.Unit;
import org.osgeo.proj.Units;

/**
 * @title zoom-level
 * @endpoints Features, Feature
 * @langEn All geometries are simplified for the zoom level from the widely used tiling scheme in
 *     web mapping (WebMercatorQuad). The map scale of zoom level 0 is roughly 1:560 million. The
 *     scale doubles for every zoom level (e.g. zoom level 12 is 1:136495).
 * @langDe Alle Geometrien werden für die Zoomstufe aus dem im Webmapping weit verbreiteten
 *     Kachelschema (WebMercatorQuad) vereinfacht. Der Kartenmaßstab der Zoomstufe 0 beträgt etwa
 *     1:560 Millionen. Der Maßstab verdoppelt sich für jede Zoomstufe (z.B. Zoomstufe 12 ist
 *     1:136495).
 */
@Singleton
@AutoBind
public class QueryParameterZoomLevelFeatures extends OgcApiQueryParameterBase
    implements FeatureQueryParameter, TypedQueryParameter<Double>, ConformanceClass {

  private static final double SCALE_DENOMINATOR_LEVEL_0 = 559_082_264.028_717;
  private static final double SEMI_MAJOR_AXIS_WGS84 = 6_378_137.0;
  static final double METRES_PER_DEGREE = Math.PI / 180 * SEMI_MAJOR_AXIS_WGS84;

  private final SchemaValidator schemaValidator;
  private final CrsInfo crsInfo;

  @Inject
  QueryParameterZoomLevelFeatures(SchemaValidator schemaValidator, CrsInfo crsInfo) {
    this.schemaValidator = schemaValidator;
    this.crsInfo = crsInfo;
  }

  @Override
  public int getPriority() {
    // wait for parsed results of crs
    return 2;
  }

  @Override
  public String getName() {
    return "zoom-level";
  }

  @Override
  public Double parse(
      String value,
      Map<String, Object> typedValues,
      OgcApi api,
      Optional<FeatureTypeConfigurationOgcApi> optionalCollectionData) {
    if (Objects.isNull(value)) {
      // no default value
      return null;
    }

    try {
      return Double.parseDouble(value);
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException(
          String.format(
              "Invalid value for query parameter '%s'. The value must be a number. Found: %s.",
              getName(), value),
          e);
    }
  }

  @Override
  public void applyTo(
      Builder queryBuilder,
      QueryParameterSet parameters,
      OgcApiDataV2 apiData,
      FeatureTypeConfigurationOgcApi collectionData) {
    parameters
        .getValue(this)
        .ifPresent(
            level -> {
              EpsgCrs crs =
                  parameters.getTypedValues().containsKey("crs")
                      ? (EpsgCrs) parameters.getTypedValues().get("crs")
                      : OgcCrs.CRS84;
              double pixel = pixelSize(level);

              // the coordinates are rounded to the configured precision and, if enabled, to the
              // precision of the zoom level, whichever is coarser
              Map<String, Integer> configured =
                  collectionData
                      .getExtension(FeaturesCoreConfiguration.class)
                      .map(FeaturesCoreConfiguration::getCoordinatePrecision)
                      .orElse(Map.of());
              List<Integer> precision =
                  configured.isEmpty() ? List.of() : crsInfo.getPrecisionList(crs, configured);
              List<Integer> wgs84Precision =
                  configured.isEmpty()
                      ? List.of()
                      : crsInfo.getPrecisionList(OgcCrs.CRS84h, configured);
              if (collectionData
                  .getExtension(GeometrySimplificationConfiguration.class)
                  .filter(GeometrySimplificationConfiguration::usesZoomLevelPrecision)
                  .isPresent()) {
                Map<String, Integer> zoomLevelPrecision = precision(pixel / 4);
                List<Integer> zoomLevel = crsInfo.getPrecisionList(crs, zoomLevelPrecision);
                List<Integer> wgs84ZoomLevel =
                    crsInfo.getPrecisionList(OgcCrs.CRS84h, zoomLevelPrecision);
                queryBuilder.geometryPrecision(zoomLevel);
                queryBuilder.wgs84GeometryPrecision(wgs84ZoomLevel);
                precision = coarser(zoomLevel, precision);
                wgs84Precision = coarser(wgs84ZoomLevel, wgs84Precision);
              }

              // simplification and rounding together stay within one pixel; the rounding of the
              // geometry in WGS 84, if there is one, is included
              double roundingError =
                  Math.max(
                      roundingError(precision, metresPerUnit(crsInfo.getAxisUnits(crs))),
                      roundingError(
                          wgs84Precision, metresPerUnit(crsInfo.getAxisUnits(OgcCrs.CRS84h))));
              double tolerance =
                  Math.max(0.0, Math.min(defaultTolerance(level), pixel - roundingError));
              double maxAllowableOffset = tolerance / metresPerUnit(crsInfo.getUnit(crs));
              queryBuilder.maxAllowableOffset(maxAllowableOffset);

              if (LOGGER.isTraceEnabled()) {
                LOGGER.trace(
                    "Zoom level: {}; epsilon: {}; rounding error: {} m",
                    level,
                    maxAllowableOffset,
                    roundingError);
              }
            });
  }

  // one standardized pixel (0.28 mm) at the scale of the zoom level in WebMercatorQuad, in metres
  static double pixelSize(double level) {
    return SCALE_DENOMINATOR_LEVEL_0 * 0.000_28 / Math.pow(2, level);
  }

  // the tolerance of the simplification without rounding, in metres (7/8 of a pixel)
  static double defaultTolerance(double level) {
    return 0.875 * pixelSize(level);
  }

  // the decimal places per unit, so that rounding moves a position by at most the given distance
  // in metres; 0 for no rounding
  static Map<String, Integer> precision(double maxRoundingErrorInMeters) {
    return Map.of(
        "metre",
        decimals(maxRoundingErrorInMeters, 1.0),
        "degree",
        decimals(maxRoundingErrorInMeters, METRES_PER_DEGREE));
  }

  // rounding to d decimal places moves a position by up to 0.5 * 10^-d units on each axis
  static int decimals(double maxRoundingErrorInMeters, double metresPerUnit) {
    return Math.max(
        0,
        (int) Math.ceil(Math.log10(0.5 * Math.sqrt(2) * metresPerUnit / maxRoundingErrorInMeters)));
  }

  // the largest horizontal distance in metres by which rounding moves a position
  static double roundingError(List<Integer> precision, List<Double> metresPerUnit) {
    double sum = 0.0;
    for (int i = 0; i < Math.min(2, Math.min(precision.size(), metresPerUnit.size())); i++) {
      if (precision.get(i) > 0) {
        double error = 0.5 * Math.pow(10, -precision.get(i)) * metresPerUnit.get(i);
        sum += error * error;
      }
    }
    return Math.sqrt(sum);
  }

  private static List<Double> metresPerUnit(List<Unit<?>> axisUnits) {
    return axisUnits.stream().map(QueryParameterZoomLevelFeatures::metresPerUnit).toList();
  }

  // the length of a unit in metres; for an angle on the equator of the WGS 84 ellipsoid
  private static double metresPerUnit(Unit<?> unit) {
    try {
      if (unit.isCompatible(Units.METRE)) {
        return unit.getConverterToAny(Units.METRE).convert(1.0);
      }
      if (unit.isCompatible(Units.RADIAN)) {
        return unit.getConverterToAny(Units.RADIAN).convert(1.0) * SEMI_MAJOR_AXIS_WGS84;
      }
    } catch (IncommensurableException | UnconvertibleException e) {
      // fall through
    }
    if (LOGGER.isWarnEnabled()) {
      LOGGER.warn(
          "Unit '{}' is neither a length nor an angle, the zoom level tolerance assumes metres.",
          unit);
    }
    return 1.0;
  }

  // per axis the smaller number of decimal places; 0 means that the coordinates are not rounded
  static List<Integer> coarser(List<Integer> precision, List<Integer> other) {
    List<Integer> coarser = new ArrayList<>();
    for (int i = 0; i < Math.max(precision.size(), other.size()); i++) {
      int a = i < precision.size() ? precision.get(i) : 0;
      int b = i < other.size() ? other.get(i) : 0;
      coarser.add(a == 0 ? b : b == 0 ? a : Math.min(a, b));
    }
    return coarser;
  }

  @Override
  public String getDescription() {
    return "This option can be used to simplify geometries for the zoom level from the widely used tiling scheme in web mapping (WebMercatorQuad). The map scale of zoom level 0 is roughly 1:560 million. The scale doubles for every zoom level (e.g. zoom level 12 is 1:136495).";
  }

  @Override
  public boolean matchesPath(String definitionPath) {
    return "/collections/{collectionId}/items".equals(definitionPath)
        || "/collections/{collectionId}/items/{featureId}".equals(definitionPath);
  }

  private final Schema<?> schema =
      new NumberSchema()
          .minimum(BigDecimal.valueOf(0))
          .maximum(BigDecimal.valueOf(24))
          .example(12.5);

  @Override
  public Schema<?> getSchema(OgcApiDataV2 apiData) {
    return schema;
  }

  @Override
  public Schema<?> getSchema(OgcApiDataV2 apiData, String collectionId) {
    return schema;
  }

  @Override
  public SchemaValidator getSchemaValidator() {
    return schemaValidator;
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return GeometrySimplificationConfiguration.class;
  }

  @Override
  public Optional<SpecificationMaturity> getSpecificationMaturity() {
    return GeometrySimplificationBuildingBlock.MATURITY;
  }

  @Override
  public Optional<ExternalDocumentation> getSpecificationRef() {
    return GeometrySimplificationBuildingBlock.SPEC;
  }

  @Override
  public List<String> getConformanceClassUris(OgcApiDataV2 apiData) {
    return List.of(
        "http://www.opengis.net/spec/ogcapi-features-7/0.0/conf/zoom-level",
        "http://www.opengis.net/spec/ogcapi-features-7/0.0/conf/zoom-level-features");
  }
}
