/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.custom.extensions.app

import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders
import de.ii.ogcapi.features.custom.extensions.domain.GeometryHelperWKT
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.ogcapi.foundation.domain.SchemaValidator
import de.ii.xtraplatform.cql.app.CqlImpl
import de.ii.xtraplatform.cql.domain.Cql
import de.ii.xtraplatform.cql.domain.Cql2Expression
import de.ii.xtraplatform.features.domain.FeatureSchema
import de.ii.xtraplatform.features.domain.ImmutableFeatureSchema
import de.ii.xtraplatform.features.domain.SchemaBase
import de.ii.xtraplatform.features.domain.SchemaConstraints
import de.ii.xtraplatform.features.domain.ImmutableSchemaConstraints
import de.ii.xtraplatform.web.domain.Http
import spock.lang.Specification

class QueryParameterIntersectsSpec extends Specification {

    static final Cql CQL = new CqlImpl()

    def 'the filter is the same as the CQL2 filter: #wkt'() {
        expect:
        parse(wkt, false) == CQL.read("S_INTERSECTS(\"geom\",${wkt}) OR \"geom\" IS NULL".toString(), Cql.Format.TEXT)

        and:
        parse(wkt, true) == CQL.read("S_INTERSECTS(\"geom\",${wkt})".toString(), Cql.Format.TEXT)

        where:
        wkt << [
                'POINT(7 50)',
                'MULTIPOINT(7 50,8 51)',
                'LINESTRING(7 50,8 51)',
                'MULTILINESTRING((7 50,8 51),(1 2,3 4))',
                'POLYGON((7 50,8 50,8 51,7 50))',
                'MULTIPOLYGON(((7 50,8 50,8 51,7 50)))'
        ]
    }

    def 'text after the geometry never becomes part of the filter: #suffix'() {
        when:
        Cql2Expression filter = null
        try {
            filter = parse('POINT(7 50)' + suffix, false)
        } catch (IllegalArgumentException ignored) {
            // rejected by the WKT decoder
        }

        then:
        filter == null || filter == parse('POINT(7 50)', false)

        where:
        suffix << [
                ") OR (1=1",
                ") OR query_to_xml('select 1',true,true,'') IS NULL OR S_INTERSECTS(\"geom\",POINT(7 50)",
                ") OR \"secret\" = 'a' OR (1=1"
        ]
    }

    def 'an invalid geometry is rejected'() {
        when:
        parse('POINT(7 50', false)

        then:
        thrown(IllegalArgumentException)
    }

    private Cql2Expression parse(String value, boolean required) {
        FeaturesCoreProviders providers = Stub()
        providers.getQueryablesSchema(_, _) >> Optional.of(schema(required))

        return new QueryParameterIntersects(providers, Stub(GeometryHelperWKT), Stub(Http), Stub(SchemaValidator))
                .parse(value, [:], Stub(OgcApi), Optional.of(Stub(FeatureTypeConfigurationOgcApi)))
    }

    private static FeatureSchema schema(boolean required) {
        SchemaConstraints constraints = new ImmutableSchemaConstraints.Builder().required(required).build()
        return new ImmutableFeatureSchema.Builder()
                .name('test')
                .sourcePath('/test')
                .type(SchemaBase.Type.OBJECT)
                .putProperties2('geom', new ImmutableFeatureSchema.Builder()
                        .sourcePath('geom')
                        .type(SchemaBase.Type.GEOMETRY)
                        .role(SchemaBase.Role.PRIMARY_GEOMETRY)
                        .constraints(constraints))
                .build()
    }
}
