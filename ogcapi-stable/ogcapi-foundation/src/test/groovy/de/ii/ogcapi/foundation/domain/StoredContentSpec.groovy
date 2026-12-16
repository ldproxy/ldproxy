/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.domain

import de.ii.xtraplatform.blobs.domain.BlobReader
import spock.lang.Specification

import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.time.Instant

class StoredContentSpec extends Specification {

    static final byte[] BYTES = "0123456789".getBytes(StandardCharsets.UTF_8)

    BlobReader store(long bytes, long time) {
        Stub(BlobReader) {
            size(_ as Path) >> bytes
            lastModified(_ as Path) >> time
            content(_ as Path) >> { Optional.of(new ByteArrayInputStream(BYTES)) }
        }
    }

    static String read(def output) {
        def out = new ByteArrayOutputStream()
        output.write(out)
        out.toString(StandardCharsets.UTF_8)
    }

    def "a stored document has the size and time of the store and is read whole or in parts"() {
        when:
        StoredContent content = StoredContent.of(store(10, 1_781_165_928_919L), Path.of("a.txt")).orElseThrow()

        then:
        content.size == 10
        content.lastModified == Optional.of(Instant.ofEpochMilli(1_781_165_928_919L))
        read(content.whole()) == "0123456789"
        read(content.part(3, 4)) == "3456"
        read(content.part(8, 2)) == "89"
    }

    def "a document whose size the store does not know is not a stored document"() {
        expect:
        StoredContent.of(store(-1, -1), Path.of("a.txt")).isEmpty()
    }

    def "a store that does not know the time gives a document without time"() {
        expect:
        StoredContent.of(store(10, -1), Path.of("a.txt")).orElseThrow().lastModified.isEmpty()
    }

    def "the entity tag is strong and changes with the path, the size and the time"() {
        given:
        def tag = { String path, long size, long time ->
            StoredContent.of(store(size, time), Path.of(path)).orElseThrow().entityTag
        }

        expect:
        !tag("a.txt", 10, 1000).weak
        tag("a.txt", 10, 1000) == tag("a.txt", 10, 1000)
        tag("a.txt", 10, 1000) != tag("b.txt", 10, 1000)
        tag("a.txt", 10, 1000) != tag("a.txt", 11, 1000)
        tag("a.txt", 10, 1000) != tag("a.txt", 10, 2000)
    }
}
