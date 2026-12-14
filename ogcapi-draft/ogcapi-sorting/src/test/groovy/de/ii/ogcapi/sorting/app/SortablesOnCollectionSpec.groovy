/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.sorting.app

import de.ii.ogcapi.collections.domain.ImmutableOgcApiCollection
import de.ii.ogcapi.collections.queryables.domain.QueryablesConfiguration.PathSeparator
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi
import de.ii.ogcapi.foundation.domain.I18n
import de.ii.ogcapi.foundation.domain.ImmutableFeatureTypeConfigurationOgcApi
import de.ii.ogcapi.sorting.domain.ImmutableSortingConfiguration
import de.ii.xtraplatform.web.domain.URICustomizer
import spock.lang.Specification

class SortablesOnCollectionSpec extends Specification {

    def 'the default sort order is published in the collection'() {
        given: 'a collection with a default sort order'
        def collectionData = collection(['-pop_max', 'name'])

        when: 'the collection resource is built'
        def collection = process(collectionData, nested)

        then: 'the collection declares the default sort order'
        collection.getExtensions().get('defaultSortOrder') == ['-pop_max', 'name']

        where:
        nested << [false, true]
    }

    def 'no default sort order is published without one'() {
        given: 'a collection without a default sort order'
        def collectionData = collection([])

        when: 'the collection resource is built'
        def collection = process(collectionData, false)

        then: 'the collection has no member defaultSortOrder'
        !collection.getExtensions().containsKey('defaultSortOrder')
    }

    ImmutableOgcApiCollection process(FeatureTypeConfigurationOgcApi collectionData, boolean nested) {
        I18n i18n = Stub()
        def builder = new ImmutableOgcApiCollection.Builder().id(collectionData.getId())
        return new SortablesOnCollection(i18n)
                .process(builder, collectionData, null,
                        new URICustomizer('http://localhost/api/collections/test'), nested,
                        null, [], Optional.empty())
                .build()
    }

    static FeatureTypeConfigurationOgcApi collection(List<String> defaultSortby) {
        return new ImmutableFeatureTypeConfigurationOgcApi.Builder()
                .id('test')
                .label('test')
                .enabled(true)
                .addExtensions(new ImmutableSortingConfiguration.Builder()
                        .enabled(true)
                        .pathSeparator(PathSeparator.DOT)
                        .defaultSortby(defaultSortby)
                        .build())
                .build()
    }
}
