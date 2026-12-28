/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app

import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders
import de.ii.ogcapi.features.core.domain.FeaturesCoreValidation
import de.ii.ogcapi.features.gltf.domain.Metadata3dSchemaCache
import de.ii.ogcapi.foundation.domain.ExtensionRegistry
import de.ii.ogcapi.foundation.domain.OgcApi
import de.ii.xtraplatform.crs.domain.CrsTransformerFactory
import de.ii.xtraplatform.entities.domain.ValidationResult.MODE
import de.ii.xtraplatform.services.domain.ServicesContext
import de.ii.xtraplatform.values.domain.ValueStore
import spock.lang.Specification

class FeaturesFormatGltfBinarySpec extends Specification {

    def "the CRS support is not used during startup, it may not be available yet"() {
        given:
        CrsTransformerFactory crsTransformerFactory = Mock()
        def format = new FeaturesFormatGltfBinary(
                Stub(FeaturesCoreProviders),
                Stub(ValueStore),
                Stub(FeaturesCoreValidation),
                crsTransformerFactory,
                Stub(ServicesContext) { getUri() >> URI.create("http://localhost:7080") },
                Stub(Metadata3dSchemaCache),
                Stub(ExtensionRegistry))

        when:
        def result = format.onStartup(Stub(OgcApi), MODE.NONE)

        then:
        result.isSuccess()
        0 * crsTransformerFactory._
    }
}
