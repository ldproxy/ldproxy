/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.html.domain

import com.github.mustachejava.DefaultMustacheFactory
import de.ii.ogcapi.foundation.domain.ImmutableLink
import spock.lang.Specification

class OgcApiViewSpec extends Specification {

    static def link(String rel, String href, String type = null) {
        def builder = new ImmutableLink.Builder().rel(rel).href(href)
        if (type != null) {
            builder.type(type)
        }
        return builder.build()
    }

    def 'the head of a page links to the catalogs of the deployment'() {
        given:
        def view = Spy(OgcApiView, constructorArgs: ['services.mustache'])
        view.rawLinks() >> [
                link('self', 'https://example.com/'),
                link('api-catalog', 'https://example.com/.well-known/api-catalog', 'application/linkset+json'),
                link('alternate', 'https://example.com/?f=json', 'application/json'),
                link('ai-catalog', 'https://example.com/.well-known/ai-catalog.json')]

        when:
        def template = new DefaultMustacheFactory().compile(new StringReader('{{#headLinks}}<link rel="{{rel}}" href="{{href}}"{{#type}} type="{{.}}"{{/type}}/>\n{{/headLinks}}'), 'head')
        def head = new StringWriter()
        template.execute(head, view).flush()

        then:
        view.getHeadLinks()*.rel == ['api-catalog', 'ai-catalog']
        head.toString() == '<link rel="api-catalog" href="https://example.com/.well-known/api-catalog" type="application/linkset+json"/>\n' +
                '<link rel="ai-catalog" href="https://example.com/.well-known/ai-catalog.json"/>\n'
    }
}
