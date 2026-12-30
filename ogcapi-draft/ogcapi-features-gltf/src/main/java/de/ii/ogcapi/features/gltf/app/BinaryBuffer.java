/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app;

import com.google.common.collect.ImmutableMap;
import de.ii.xtraplatform.tiles3d.domain.spec.Buffer;
import de.ii.xtraplatform.tiles3d.domain.spec.BufferView;
import de.ii.xtraplatform.tiles3d.domain.spec.ImmutableBuffer;
import de.ii.xtraplatform.tiles3d.domain.spec.ImmutableBufferView;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

/**
 * Collects the data of the buffer views of a glTF model. The data is either written as is or
 * compressed with the glTF extension {@code EXT_meshopt_compression}.
 */
final class BinaryBuffer {

  static final String EXT_MESHOPT_COMPRESSION = "EXT_meshopt_compression";

  // EXT_structural_metadata requires that the data is aligned to 8 bytes
  private static final int ALIGNMENT = 8;
  private static final int BUFFER = 0;
  // the layout of the uncompressed data, the buffer does not have any data
  private static final int BUFFER_UNCOMPRESSED = 1;

  enum Mode {
    ATTRIBUTES,
    TRIANGLES,
    INDICES
  }

  private final boolean compress;
  private final List<ByteArrayOutputStream> data = new ArrayList<>();
  private final List<BufferView> bufferViews = new ArrayList<>();
  private int length;
  private int lengthUncompressed;

  BinaryBuffer(boolean compress) {
    this.compress = compress;
  }

  /** Adds data that is never compressed. */
  int add(ByteArrayOutputStream content, OptionalInt target) {
    return add(content, OptionalInt.empty(), target);
  }

  /** Adds data of the mesh, {@code stride} is the size of each index or each attribute value. */
  int addMeshData(ByteArrayOutputStream content, int stride, OptionalInt target, Mode mode) {
    // the stride may only be declared for attributes
    OptionalInt declaredStride =
        mode == Mode.ATTRIBUTES ? OptionalInt.of(stride) : OptionalInt.empty();
    if (!compress || content.size() == 0) {
      return add(content, declaredStride, target);
    }

    byte[] uncompressed = content.toByteArray();
    byte[] compressed =
        switch (mode) {
          case ATTRIBUTES -> MeshoptEncoder.encodeAttributes(uncompressed, stride);
          case TRIANGLES -> MeshoptEncoder.encodeTriangles(toIndices(uncompressed, stride));
          case INDICES -> MeshoptEncoder.encodeIndices(toIndices(uncompressed, stride));
        };

    ImmutableBufferView.Builder bufferView =
        ImmutableBufferView.builder()
            .buffer(BUFFER_UNCOMPRESSED)
            .byteOffset(lengthUncompressed)
            .byteLength(uncompressed.length)
            .putExtensions(
                EXT_MESHOPT_COMPRESSION,
                ImmutableMap.of(
                    "buffer",
                    BUFFER,
                    "byteOffset",
                    length,
                    "byteLength",
                    compressed.length,
                    "byteStride",
                    stride,
                    "count",
                    uncompressed.length / stride,
                    "mode",
                    mode.name()));
    declaredStride.ifPresent(bufferView::byteStride);
    target.ifPresent(bufferView::target);
    lengthUncompressed = align(lengthUncompressed + uncompressed.length);

    ByteArrayOutputStream compressedContent = new ByteArrayOutputStream(align(compressed.length));
    compressedContent.writeBytes(compressed);
    return add(bufferView.build(), compressedContent);
  }

  boolean isEmpty() {
    return length == 0;
  }

  boolean isCompressed() {
    return lengthUncompressed > 0;
  }

  List<BufferView> getBufferViews() {
    return bufferViews;
  }

  List<Buffer> getBuffers() {
    Buffer buffer = ImmutableBuffer.builder().byteLength(length).build();
    return isCompressed()
        ? List.of(
            buffer,
            ImmutableBuffer.builder()
                .byteLength(lengthUncompressed)
                .putExtensions(EXT_MESHOPT_COMPRESSION, ImmutableMap.of("fallback", true))
                .build())
        : List.of(buffer);
  }

  List<ByteArrayOutputStream> getData() {
    return data;
  }

  private int add(ByteArrayOutputStream content, OptionalInt stride, OptionalInt target) {
    ImmutableBufferView.Builder bufferView =
        ImmutableBufferView.builder().buffer(BUFFER).byteOffset(length).byteLength(content.size());
    stride.ifPresent(bufferView::byteStride);
    target.ifPresent(bufferView::target);
    return add(bufferView.build(), content);
  }

  private int add(BufferView bufferView, ByteArrayOutputStream content) {
    while (content.size() % ALIGNMENT != 0) {
      content.write(0);
    }
    length += content.size();
    data.add(content);
    bufferViews.add(bufferView);
    return bufferViews.size() - 1;
  }

  private static int align(int size) {
    return (size + ALIGNMENT - 1) / ALIGNMENT * ALIGNMENT;
  }

  private static int[] toIndices(byte[] bytes, int stride) {
    ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
    int[] indices = new int[bytes.length / stride];
    for (int i = 0; i < indices.length; i++) {
      indices[i] = stride == 2 ? Short.toUnsignedInt(buffer.getShort()) : buffer.getInt();
    }
    return indices;
  }
}
