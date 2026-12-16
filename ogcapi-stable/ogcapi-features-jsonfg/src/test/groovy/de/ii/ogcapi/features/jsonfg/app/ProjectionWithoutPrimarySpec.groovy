/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.jsonfg.app

import com.google.common.collect.ImmutableList
import com.google.common.collect.ImmutableMap
import de.ii.ogcapi.features.geojson.app.GeoJsonWriterGeometry
import de.ii.ogcapi.features.geojson.app.GeoJsonWriterProperties
import de.ii.ogcapi.features.geojson.app.GeoJsonWriterSkeleton
import de.ii.ogcapi.features.geojson.domain.FeatureEncoderGeoJson
import de.ii.ogcapi.features.geojson.domain.ImmutableFeatureTransformationContextGeoJson
import de.ii.ogcapi.features.geojson.domain.ImmutableGeoJsonConfiguration
import de.ii.ogcapi.features.geojson.domain.ModifiableStateGeoJson
import de.ii.ogcapi.features.jsonfg.domain.ImmutableJsonFgConfiguration
import de.ii.ogcapi.foundation.app.OgcApiEntity
import de.ii.ogcapi.foundation.domain.*
import de.ii.xtraplatform.crs.domain.OgcCrs
import de.ii.xtraplatform.features.domain.FeatureSchema
import de.ii.xtraplatform.features.domain.ImmutableFeatureQuery
import de.ii.xtraplatform.features.domain.ImmutableFeatureSchema
import de.ii.xtraplatform.features.domain.SchemaBase.Role
import de.ii.xtraplatform.features.domain.SchemaBase.Type
import de.ii.xtraplatform.features.domain.SchemaMapping
import de.ii.xtraplatform.features.domain.transform.DefaultRolesResolver
import de.ii.xtraplatform.features.domain.transform.WithoutProperties
import de.ii.xtraplatform.geometries.domain.Geometry
import de.ii.xtraplatform.geometries.domain.GeometryType
import de.ii.xtraplatform.geometries.domain.Point
import groovy.json.JsonSlurper
import spock.lang.Specification

/**
 * If the primary geometry or the primary date of a feature type is not selected, no other geometry
 * or date of the response takes its place.
 */
class ProjectionWithoutPrimarySpec extends Specification {

    static final Map<String, Object> VALUES = [
            id         : "1",
            begin      : "2020-01-01",
            end        : "2021-01-01",
            published  : "2022-01-01",
            area       : Point.of(1d, 2d, OgcCrs.CRS84),
            line       : Point.of(3d, 4d, OgcCrs.CRS84)]

    static ImmutableFeatureSchema.Builder property(String name, Type type, Role role) {
        def builder = new ImmutableFeatureSchema.Builder().addPath(name).sourcePath(name).type(type)
        if (type == Type.GEOMETRY) {
            builder.geometryType(GeometryType.POINT)
        }
        return role ? builder.role(role) : builder
    }

    static FeatureSchema schema(Map<String, Role> roles) {
        def builder = new ImmutableFeatureSchema.Builder().name("xyz").sourcePath("/xyz").type(Type.OBJECT)
        VALUES.each { name, value ->
            def type = value instanceof Geometry ? Type.GEOMETRY : name == "id" ? Type.STRING : Type.DATE
            builder.putProperties2(name, property(name, type, name == "id" ? Role.ID : roles[name]))
        }
        // at startup, the feature provider sets the roles that are not configured
        def types = [xyz: builder.build()]
        def resolver = new DefaultRolesResolver()
        return resolver.needsResolving(types) ? resolver.resolve(types).xyz : types.xyz
    }

    Map<String, Object> encode(FeatureSchema schema, List<String> fields) {
        def outputStream = new ByteArrayOutputStream()
        def encoding = ImmutableFeatureTransformationContextGeoJson.builder()
                .crsTransformer(Optional.empty())
                .defaultCrs(OgcCrs.CRS84)
                .addProfiles(new ProfileJsonFg(null) {
                    @Override
                    String getId() {
                        return "jsonfg"
                    }
                })
                .api(new OgcApiEntity(null, null, null, new AppContextTest(), null, new CacheTest(), null))
                .apiData(new ImmutableOgcApiDataV2.Builder()
                        .id("s")
                        .serviceType("OGC_API")
                        .addExtensions(new ImmutableJsonFgConfiguration.Builder().enabled(true).build())
                        .build())
                .featureSchemas(ImmutableMap.of("xyz", Optional.of(schema)))
                .outputStream(outputStream)
                .links(ImmutableList.of())
                .isFeatureCollection(false)
                .ogcApiRequest(Stub(ApiRequestContext) { getQueryParameterSet() >> QueryParameterSet.of() })
                .limit(10)
                .offset(0)
                .state(ModifiableStateGeoJson.create())
                .putGeoJsonConfigs("xyz", new ImmutableGeoJsonConfiguration.Builder().enabled(true).build())
                .build()
        def encoder = new FeatureEncoderGeoJson(encoding, ImmutableList.of(new GeoJsonWriterSkeleton(),
                new GeoJsonWriterGeometry(), new JsonFgWriterTime(), new GeoJsonWriterProperties()))

        // the response only has the selected properties
        def selected = schema.accept(new WithoutProperties(fields, false))
        def context = encoder.createContext()
                .setQuery(ImmutableFeatureQuery.builder().type("xyz").fields(fields).build())
                .setMappings([xyz: SchemaMapping.of(selected)])
                .setType("xyz")
                .setIsUseTargetPaths(true)

        encoder.onStart(context)
        context.pathTracker().track([])
        encoder.onFeatureStart(context)
        selected.getProperties().each { FeatureSchema property ->
            context.pathTracker().track([property.getName()])
            def value = VALUES[property.getName()]
            if (value instanceof Geometry) {
                context.setGeometry(value)
                encoder.onGeometry(context)
            } else {
                context.setValue(value as String)
                context.setValueType(property.getType())
                encoder.onValue(context)
            }
        }
        context.pathTracker().track([])
        encoder.onFeatureEnd(context)
        encoder.onEnd(context)

        return new JsonSlurper().parse(outputStream.toByteArray()) as Map<String, Object>
    }

    static final Map<String, Role> INTERVAL = [area: Role.PRIMARY_GEOMETRY, begin: Role.PRIMARY_INTERVAL_START, end: Role.PRIMARY_INTERVAL_END]
    static final Map<String, Role> INSTANT = [area: Role.PRIMARY_GEOMETRY, published: Role.PRIMARY_INSTANT]

    def 'geometries: #fields'() {
        when:
        def feature = encode(schema(INTERVAL), fields)

        then:
        feature.geometry?.coordinates == geometry
        feature['properties']?.line?.coordinates == line
        !feature['properties']?.containsKey("area")

        where:
        fields           || geometry | line
        ["*"]            || [1, 2]   | [3, 4]
        ["area", "line"] || [1, 2]   | [3, 4]
        ["area"]         || [1, 2]   | null
        ["line"]         || null     | [3, 4]
        ["published"]    || null     | null
    }

    def 'time: #roles.keySet() #fields'() {
        when:
        def feature = encode(schema(roles), fields)

        then:
        feature.time == time
        fields == ["*"] || feature['properties'].keySet() == fields as Set

        where:
        roles    | fields                         || time
        INTERVAL | ["*"]                          || [interval: ["2020-01-01", "2021-01-01"]]
        INTERVAL | ["begin", "end"]               || [interval: ["2020-01-01", "2021-01-01"]]
        INTERVAL | ["published"]                  || null
        INSTANT  | ["*"]                          || [date: "2022-01-01"]
        INSTANT  | ["published"]                  || [date: "2022-01-01"]
        INSTANT  | ["begin"]                      || null
        // without a role, the first date is the default
        [:]      | ["*"]                          || [date: "2020-01-01"]
        [:]      | ["begin", "published"]         || [date: "2020-01-01"]
        [:]      | ["published"]                  || null
    }
}
