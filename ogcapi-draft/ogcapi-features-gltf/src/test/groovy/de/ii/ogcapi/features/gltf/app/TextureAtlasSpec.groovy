/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app

import spock.lang.Specification

import javax.imageio.ImageIO
import java.awt.image.BufferedImage

class TextureAtlasSpec extends Specification {

    static final int RED = 0xd02020
    static final int GREEN = 0x20a020
    static final int BLUE = 0x2020c0
    static final int YELLOW = 0xc0c020

    def "the position in an image is mapped to the same color in the atlas"() {
        when:
        def atlas = TextureAtlas.of([a: image(64, 40), b: image(30, 90), c: image(1, 1)], 4096).get()
        def result = read(atlas)

        then: "the size is known and a multiple of the size of JPEG blocks"
        [result.width, result.height] == [atlas.getWidth(), atlas.getHeight()]
        atlas.getWidth() % 16 == 0
        atlas.getHeight() % 16 == 0

        and: "the origin of the positions is the lower left corner of the image"
        similar(color(atlas, result, id, u, v), expected)

        where:
        id  | u     | v     || expected
        "a" | 0.01d | 0.99d || RED
        "a" | 0.99d | 0.99d || GREEN
        "a" | 0.01d | 0.01d || BLUE
        "a" | 0.99d | 0.01d || YELLOW
        "b" | 0.25d | 0.75d || RED
        "b" | 0.75d | 0.75d || GREEN
        "b" | 0.25d | 0.25d || BLUE
        "b" | 1.5d  | -1d   || YELLOW
        "x" | 0.5d  | 0.5d  || TextureAtlas.NEUTRAL_COLOR
        ""  | 0d    | 0d    || TextureAtlas.NEUTRAL_COLOR
        "a" | Double.NaN | 0d || TextureAtlas.NEUTRAL_COLOR
    }

    def "the resolution is reduced, if the images do not fit"() {
        given:
        def images = (1..count).collectEntries { ["i" + it, image(width, height)] }

        when:
        def atlas = TextureAtlas.of(images, maxSize).get()
        def result = read(atlas)

        then:
        atlas.getWidth() <= maxSize
        atlas.getHeight() <= maxSize
        images.keySet().every { similar(color(atlas, result, it, 0.25d, 0.75d), RED) }
        images.keySet().every { similar(color(atlas, result, it, 0.75d, 0.25d), YELLOW) }

        where:
        count | width | height | maxSize
        1     | 600   | 20     | 256
        1     | 600   | 600    | 300
        20    | 200   | 100    | 256
        7     | 50    | 400    | 512
    }

    def "invalid images are ignored"() {
        given:
        def valid = image(20, 20)
        def truncated = Arrays.copyOf(image(200, 200), 100)

        expect:
        TextureAtlas.of([:], 4096).isEmpty()
        TextureAtlas.of([a: "no image".bytes, b: new byte[0]], 4096).isEmpty()
        TextureAtlas.of([a: valid], 0).isEmpty()

        when:
        def atlas = TextureAtlas.of([a: "no image".bytes, b: truncated, c: valid], 4096).get()

        then:
        similar(color(atlas, read(atlas), "a", 0.25d, 0.75d), TextureAtlas.NEUTRAL_COLOR)
        similar(color(atlas, read(atlas), "c", 0.25d, 0.75d), RED)
    }

    /** a PNG image with four colors */
    static byte[] image(int width, int height) {
        def image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, y * 2 < height ? (x * 2 < width ? RED : GREEN) : (x * 2 < width ? BLUE : YELLOW))
            }
        }
        def out = new ByteArrayOutputStream()
        ImageIO.write(image, "png", out)
        out.toByteArray()
    }

    static BufferedImage read(TextureAtlas atlas) {
        ImageIO.read(new ByteArrayInputStream(atlas.getContent()))
    }

    static int color(TextureAtlas atlas, BufferedImage result, String id, double u, double v) {
        def position = atlas.getPosition(id, u, v)
        result.getRGB(
                Math.min(result.width - 1, (int) (position[0] * result.width)),
                Math.min(result.height - 1, (int) (position[1] * result.height)))
    }

    static boolean similar(int color, int expected) {
        [16, 8, 0].every { Math.abs((color >> it & 0xff) - (expected >> it & 0xff)) < 24 }
    }
}
