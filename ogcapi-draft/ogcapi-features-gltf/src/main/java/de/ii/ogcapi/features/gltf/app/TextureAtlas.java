/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app;

import de.ii.xtraplatform.base.domain.LogContext;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Combines images into a single JPEG image. The images are placed in rows. If they do not fit into
 * the maximum size, their resolution is reduced.
 *
 * <p>The upper left corner has a neutral color for the surfaces without a texture.
 */
final class TextureAtlas {

  static final String MEDIA_TYPE = "image/jpeg";

  // 0.5 in the linear color space, the color of surfaces in models without textures
  static final int NEUTRAL_COLOR = 0xbcbcbc;

  private static final Logger LOGGER = LoggerFactory.getLogger(TextureAtlas.class);
  // the size of the blocks in a JPEG image with chroma subsampling, no block has pixels of two
  // images
  private static final int BLOCK = 16;
  // the pixels at the edges are repeated, because renderers interpolate between pixels and JPEG
  // decoders interpolate the colors at the edges of the blocks
  private static final int MARGIN = 2;
  private static final double SCALE_STEP = 0.95;
  private static final float QUALITY = 0.85f;

  private final Map<String, Entry> entries;
  private final int width;
  private final int height;
  private final byte[] content;

  private TextureAtlas(Map<String, Entry> entries, int width, int height, byte[] content) {
    this.entries = entries;
    this.width = width;
    this.height = height;
    this.content = content;
  }

  /**
   * @param images the encoded images
   * @param maxSize the maximum width and height of the atlas
   * @return the atlas, empty if there is no valid image
   */
  static Optional<TextureAtlas> of(Map<String, byte[]> images, int maxSize) {
    List<Entry> entries = new ArrayList<>();
    images.forEach((id, image) -> readSize(id, image).ifPresent(entries::add));

    if (entries.isEmpty() || maxSize < 2 * BLOCK) {
      return Optional.empty();
    }

    int[] size = arrange(entries, maxSize);
    BufferedImage atlas = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB);
    fill(atlas);

    Map<String, Entry> drawn = new HashMap<>();
    for (Entry entry : entries) {
      if (draw(atlas, entry, images.get(entry.id))) {
        drawn.put(entry.id, entry);
      }
    }

    return drawn.isEmpty()
        ? Optional.empty()
        : Optional.of(new TextureAtlas(drawn, size[0], size[1], encode(atlas)));
  }

  int getWidth() {
    return width;
  }

  int getHeight() {
    return height;
  }

  byte[] getContent() {
    return content;
  }

  /**
   * @param id the image
   * @return true, if the image is in the atlas
   */
  boolean contains(String id) {
    return entries.containsKey(id);
  }

  /**
   * @param id the image
   * @param u the position from left to right in the image, between 0 and 1
   * @param v the position from the bottom to the top of the image, between 0 and 1
   * @return the position in the atlas, from left to right and from top to bottom; the neutral
   *     color, if the image is not in the atlas
   */
  double[] getPosition(String id, double u, double v) {
    Entry entry = entries.get(id);

    if (entry == null || !Double.isFinite(u) || !Double.isFinite(v)) {
      return new double[] {BLOCK / 2d / width, BLOCK / 2d / height};
    }

    return new double[] {
      (entry.x + clamp(u) * entry.width) / width, (entry.y + (1 - clamp(v)) * entry.height) / height
    };
  }

  private static double clamp(double value) {
    return Math.max(0d, Math.min(1d, value));
  }

  private static Optional<Entry> readSize(String id, byte[] image) {
    try (ImageInputStream input = createInput(image)) {
      ImageReader reader = getReader(input);
      try {
        reader.setInput(input, true, true);
        return Optional.of(new Entry(id, reader.getWidth(0), reader.getHeight(0)));
      } finally {
        reader.dispose();
      }
    } catch (IOException e) {
      logInvalid(id, e);
      return Optional.empty();
    }
  }

  private static ImageInputStream createInput(byte[] image) {
    return new MemoryCacheImageInputStream(new ByteArrayInputStream(image));
  }

  private static ImageReader getReader(ImageInputStream input) throws IOException {
    Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
    if (!readers.hasNext()) {
      throw new IOException("The image format is not supported.");
    }
    return readers.next();
  }

  private static void logInvalid(String id, Exception e) {
    LogContext.errorAsDebug(LOGGER, e, "The texture image '{}' is ignored", id);
  }

  /** Reduces the resolution of the images until they fit into the maximum size. */
  private static int[] arrange(List<Entry> entries, int maxSize) {
    double pixels =
        entries.stream().mapToDouble(entry -> (double) entry.fullWidth * entry.fullHeight).sum();
    double scale = Math.min(1d, maxSize / Math.sqrt(pixels));

    while (true) {
      for (Entry entry : entries) {
        entry.resize(scale, maxSize);
      }
      entries.sort(
          Comparator.comparingInt((Entry entry) -> entry.height)
              .thenComparingInt(entry -> entry.width)
              .reversed()
              .thenComparing(entry -> entry.id));

      Optional<int[]> size = place(entries, maxSize);
      if (size.isPresent()) {
        return size.get();
      }
      if (entries.stream().allMatch(entry -> entry.width == 1 && entry.height == 1)) {
        // too many images, ignore the remaining images
        entries.subList(1, entries.size()).clear();
      }
      scale *= SCALE_STEP;
    }
  }

  private static Optional<int[]> place(List<Entry> entries, int maxSize) {
    double cells =
        entries.stream()
            .mapToDouble(entry -> (double) cell(entry.width) * cell(entry.height))
            .sum();
    int widest = entries.stream().mapToInt(entry -> cell(entry.width)).max().orElseThrow();
    int limit = maxSize / BLOCK * BLOCK;
    // as wide as high, if possible
    int rowWidth = Math.min(limit, Math.max(widest + BLOCK, cell((int) Math.sqrt(cells))));

    int x = BLOCK;
    int y = 0;
    int rowHeight = BLOCK;
    int width = BLOCK;
    for (Entry entry : entries) {
      int cellWidth = cell(entry.width);
      if (x + cellWidth > rowWidth) {
        x = 0;
        y += rowHeight;
        rowHeight = 0;
      }
      entry.x = x + MARGIN;
      entry.y = y + MARGIN;
      x += cellWidth;
      rowHeight = Math.max(rowHeight, cell(entry.height));
      width = Math.max(width, x);
      if (x > limit || y + rowHeight > limit) {
        return Optional.empty();
      }
    }

    return Optional.of(new int[] {width, y + rowHeight});
  }

  private static int cell(int size) {
    return (size + 2 * MARGIN + BLOCK - 1) / BLOCK * BLOCK;
  }

  private static void fill(BufferedImage atlas) {
    int[] row = new int[atlas.getWidth()];
    Arrays.fill(row, NEUTRAL_COLOR);
    for (int y = 0; y < atlas.getHeight(); y++) {
      atlas.setRGB(0, y, row.length, 1, row, 0, row.length);
    }
  }

  // the image readers also throw runtime exceptions, if an image is damaged
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private static boolean draw(BufferedImage atlas, Entry entry, byte[] image) {
    try {
      BufferedImage source = read(entry, image);
      int[] pixels = scale(source, entry.width, entry.height);

      // up to the end of the cell, the pixels at the edges are repeated
      int cellWidth = cell(entry.width);
      int[] row = new int[cellWidth];
      for (int y = 0; y < cell(entry.height); y++) {
        int sourceY = Math.max(0, Math.min(entry.height - 1, y - MARGIN));
        for (int x = 0; x < cellWidth; x++) {
          int sourceX = Math.max(0, Math.min(entry.width - 1, x - MARGIN));
          row[x] = pixels[sourceY * entry.width + sourceX];
        }
        atlas.setRGB(entry.x - MARGIN, entry.y - MARGIN + y, cellWidth, 1, row, 0, cellWidth);
      }
      return true;
    } catch (IOException | RuntimeException e) {
      logInvalid(entry.id, e);
      return false;
    }
  }

  /** Skips pixels of large images, so that they are never completely in memory. */
  private static BufferedImage read(Entry entry, byte[] image) throws IOException {
    try (ImageInputStream input = createInput(image)) {
      ImageReader reader = getReader(input);
      try {
        reader.setInput(input, true, true);
        ImageReadParam param = reader.getDefaultReadParam();
        // at least two pixels for each pixel in the atlas
        int step =
            Math.max(
                1, Math.min(entry.fullWidth / entry.width, entry.fullHeight / entry.height) / 2);
        param.setSourceSubsampling(step, step, 0, 0);
        return reader.read(0, param);
      } finally {
        reader.dispose();
      }
    }
  }

  /** The color of a pixel is the mean color of the area that it covers in the source. */
  private static int[] scale(BufferedImage source, int width, int height) {
    int sourceWidth = source.getWidth();
    int sourceHeight = source.getHeight();
    int[] pixels = source.getRGB(0, 0, sourceWidth, sourceHeight, null, 0, sourceWidth);
    if (sourceWidth == width && sourceHeight == height) {
      return pixels;
    }

    int[] scaled = new int[width * height];
    for (int y = 0; y < height; y++) {
      int y0 = (int) ((long) y * sourceHeight / height);
      int y1 = Math.max(y0 + 1, (int) ((long) (y + 1) * sourceHeight / height));
      for (int x = 0; x < width; x++) {
        int x0 = (int) ((long) x * sourceWidth / width);
        int x1 = Math.max(x0 + 1, (int) ((long) (x + 1) * sourceWidth / width));
        scaled[y * width + x] = getMeanColor(pixels, sourceWidth, x0, x1, y0, y1);
      }
    }
    return scaled;
  }

  private static int getMeanColor(int[] pixels, int rowLength, int x0, int x1, int y0, int y1) {
    long red = 0;
    long green = 0;
    long blue = 0;
    for (int y = y0; y < y1; y++) {
      for (int x = x0; x < x1; x++) {
        int color = pixels[y * rowLength + x];
        red += color >> 16 & 0xff;
        green += color >> 8 & 0xff;
        blue += color & 0xff;
      }
    }
    long count = (long) (x1 - x0) * (y1 - y0);
    return (int) (red / count << 16 | green / count << 8 | blue / count);
  }

  private static byte[] encode(BufferedImage atlas) {
    ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    try (MemoryCacheImageOutputStream imageOutput = new MemoryCacheImageOutputStream(output)) {
      ImageWriteParam param = writer.getDefaultWriteParam();
      param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
      param.setCompressionQuality(QUALITY);
      writer.setOutput(imageOutput);
      writer.write(null, new IIOImage(atlas, null, null), param);
    } catch (IOException e) {
      throw new IllegalStateException("The texture image could not be written.", e);
    } finally {
      writer.dispose();
    }
    return output.toByteArray();
  }

  /** The size of an image and its position in the atlas. */
  private static final class Entry {

    private final String id;
    private final int fullWidth;
    private final int fullHeight;
    private int x;
    private int y;
    private int width;
    private int height;

    private Entry(String id, int fullWidth, int fullHeight) {
      this.id = id;
      this.fullWidth = fullWidth;
      this.fullHeight = fullHeight;
    }

    private void resize(double scale, int maxSize) {
      // there must be space for the margin and the neutral color next to the image
      double maxEdge = maxSize / BLOCK * BLOCK - BLOCK - 2d * MARGIN;
      double effectiveScale = Math.min(scale, Math.min(maxEdge / fullWidth, maxEdge / fullHeight));
      this.width = Math.max(1, (int) (fullWidth * effectiveScale));
      this.height = Math.max(1, (int) (fullHeight * effectiveScale));
    }
  }
}
