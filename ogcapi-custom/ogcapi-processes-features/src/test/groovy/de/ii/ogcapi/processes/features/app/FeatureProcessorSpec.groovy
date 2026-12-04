/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.processes.features.app

import de.ii.ogcapi.processes.features.domain.ImmutableProcessesFeaturesConfiguration
import spock.lang.Specification

class FeatureProcessorSpec extends Specification {

    def "without a maximum the number of features is not limited"() {
        given:
        def configuration = new ProcessesFeaturesBuildingBlock().getDefaultConfiguration()

        when:
        def maximum = FeatureProcessor.maximumFeatures(configuration)
        FeatureProcessor.checkMaximum(Long.MAX_VALUE, maximum)

        then:
        maximum == OptionalInt.empty()
        noExceptionThrown()
    }

    def "a selection with more features than the maximum fails"() {
        given:
        def configuration = new ImmutableProcessesFeaturesConfiguration.Builder().maximumFeaturesScanned(10).build()
        def maximum = FeatureProcessor.maximumFeatures(configuration)

        when:
        FeatureProcessor.checkMaximum(10, maximum)

        then:
        noExceptionThrown()

        when:
        FeatureProcessor.checkMaximum(11, maximum)

        then:
        def e = thrown(IllegalArgumentException)
        e.message.startsWith("The selection has more than 10 features")
    }
}
