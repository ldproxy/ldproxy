/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/**
 * Encoder for the bitstreams of the glTF extension <a
 * href="https://github.com/KhronosGroup/glTF/tree/main/extensions/2.0/Vendor/EXT_meshopt_compression">EXT_meshopt_compression</a>.
 *
 * <p>This is a port of the encoders of <a
 * href="https://github.com/zeux/meshoptimizer">meshoptimizer</a> (vertex codec version 0, index
 * codec version 1), the output is identical to the output of the original. License of the original:
 *
 * <pre>
 * MIT License
 *
 * Copyright (c) 2016-2025 Arseny Kapoulkine
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 * </pre>
 */
final class MeshoptEncoder {

  private static final int VERTEX_HEADER = 0xa0;
  private static final int VERTEX_BLOCK_SIZE_BYTES = 8192;
  private static final int VERTEX_BLOCK_MAX_SIZE = 256;
  private static final int VERTEX_TAIL_MIN_SIZE = 32;
  private static final int GROUP_SIZE = 16;
  private static final int[] GROUP_BITS = {0, 2, 4, 8};

  private static final int TRIANGLES_HEADER = 0xe1;
  private static final int SEQUENCE_HEADER = 0xd1;
  private static final int SEQUENCE_TAIL_SIZE = 4;
  private static final int SEQUENCE_MAX_DELTA = 30;
  private static final int FIFO_SIZE = 16;
  private static final int FIFO_MASK = FIFO_SIZE - 1;
  private static final int MAX_VERTEX_FIFO_CODE = 13;
  private static final int FREE_INDEX = 15;
  private static final int[] CODE_AUX_TABLE = {
    0x00, 0x76, 0x87, 0x56, 0x67, 0x78, 0xa9, 0x86, 0x65, 0x89, 0x68, 0x98, 0x01, 0x69, 0, 0
  };
  private static final int CODE_AUX_TABLE_USED = 14;

  private MeshoptEncoder() {}

  /**
   * Encodes vertex attributes (mode {@code ATTRIBUTES}).
   *
   * @param data the attribute values
   * @param stride the number of bytes of each value, must be divisible by 4 and at most 256
   */
  static byte[] encodeAttributes(byte[] data, int stride) {
    if (stride <= 0 || stride > 256 || stride % 4 != 0 || data.length % stride != 0) {
      throw new IllegalArgumentException(
          String.format("Invalid stride %d for %d bytes of data.", stride, data.length));
    }

    int count = data.length / stride;
    int blockSize =
        Math.min((VERTEX_BLOCK_SIZE_BYTES / stride) & ~(GROUP_SIZE - 1), VERTEX_BLOCK_MAX_SIZE);
    byte[] first = Arrays.copyOf(data, stride);
    byte[] deltas = new byte[VERTEX_BLOCK_MAX_SIZE];
    ByteArrayOutputStream out = new ByteArrayOutputStream(data.length / 2 + VERTEX_TAIL_MIN_SIZE);

    out.write(VERTEX_HEADER);
    for (int offset = 0; offset < count; offset += blockSize) {
      int size = Math.min(blockSize, count - offset);
      int sizeAligned = (size + GROUP_SIZE - 1) & ~(GROUP_SIZE - 1);
      // each byte of the value is encoded separately as the difference to the previous value
      for (int k = 0; k < stride; k++) {
        Arrays.fill(deltas, (byte) 0);
        int position = offset * stride + k;
        byte previous = offset == 0 ? first[k] : data[position - stride];
        for (int i = 0; i < size; i++) {
          byte value = data[position + i * stride];
          byte delta = (byte) (value - previous);
          deltas[i] = (byte) ((delta << 1) ^ (delta >> 7));
          previous = value;
        }
        encodeBytes(out, deltas, sizeAligned);
      }
    }

    for (int i = stride; i < VERTEX_TAIL_MIN_SIZE; i++) {
      out.write(0);
    }
    out.write(first, 0, stride);

    return out.toByteArray();
  }

  private static void encodeBytes(ByteArrayOutputStream out, byte[] buffer, int size) {
    int groups = size / GROUP_SIZE;
    byte[] header = new byte[(groups + 3) / 4];
    int[] modes = new int[groups];
    int lastMode = -1;

    for (int group = 0; group < groups; group++) {
      int bestMode = GROUP_BITS.length - 1;
      int bestSize = GROUP_SIZE;
      for (int mode = 0; mode < GROUP_BITS.length - 1; mode++) {
        int groupSize = measureGroup(buffer, group * GROUP_SIZE, GROUP_BITS[mode]);
        if (groupSize < bestSize
            || groupSize == bestSize && mode == lastMode && bestMode != GROUP_BITS.length - 1) {
          bestMode = mode;
          bestSize = groupSize;
        }
      }
      header[group / 4] |= (byte) (bestMode << (group % 4 * 2));
      modes[group] = bestMode;
      lastMode = bestMode;
    }

    out.write(header, 0, header.length);
    for (int group = 0; group < groups; group++) {
      encodeGroup(out, buffer, group * GROUP_SIZE, GROUP_BITS[modes[group]]);
    }
  }

  private static int measureGroup(byte[] buffer, int offset, int bits) {
    int sentinel = (1 << bits) - 1;
    int exceptions = 0;
    for (int i = 0; i < GROUP_SIZE; i++) {
      int value = buffer[offset + i] & 0xff;
      if (bits == 0 && value != 0) {
        return Integer.MAX_VALUE;
      } else if (bits != 0 && value >= sentinel) {
        exceptions++;
      }
    }
    return GROUP_SIZE * bits / 8 + exceptions;
  }

  private static void encodeGroup(ByteArrayOutputStream out, byte[] buffer, int offset, int bits) {
    if (bits == 0) {
      return;
    }
    if (bits == 8) {
      out.write(buffer, offset, GROUP_SIZE);
      return;
    }

    // a fixed number of bits for each value, followed by the values that do not fit
    int sentinel = (1 << bits) - 1;
    int valuesPerByte = 8 / bits;
    for (int i = 0; i < GROUP_SIZE; i += valuesPerByte) {
      int packed = 0;
      for (int k = 0; k < valuesPerByte; k++) {
        packed = packed << bits | Math.min(buffer[offset + i + k] & 0xff, sentinel);
      }
      out.write(packed);
    }
    for (int i = 0; i < GROUP_SIZE; i++) {
      if ((buffer[offset + i] & 0xff) >= sentinel) {
        out.write(buffer[offset + i]);
      }
    }
  }

  /** Encodes a sequence of indices that is not a list of triangles (mode {@code INDICES}). */
  static byte[] encodeIndices(int... indices) {
    ByteArrayOutputStream out = new ByteArrayOutputStream(indices.length + indices.length / 4 + 8);
    int[] last = new int[2];
    int current = 0;

    out.write(SEQUENCE_HEADER);
    for (int index : indices) {
      // switch to the other baseline, if the difference is too large
      if (Math.abs(index - last[current]) >= SEQUENCE_MAX_DELTA) {
        current ^= 1;
      }
      writeVarInt(out, zigzag(index - last[current]) << 1 | current);
      last[current] = index;
    }
    for (int i = 0; i < SEQUENCE_TAIL_SIZE; i++) {
      out.write(0);
    }

    return out.toByteArray();
  }

  /**
   * Encodes a list of triangles (mode {@code TRIANGLES}). The first vertex of a triangle may
   * change, the orientation of the triangle does not change.
   */
  static byte[] encodeTriangles(int... indices) {
    if (indices.length % 3 != 0) {
      throw new IllegalArgumentException(
          String.format(
              "The number of indices must be a multiple of 3. Found: %d", indices.length));
    }

    return new TriangleEncoder(indices.length).encode(indices);
  }

  private static int zigzag(int value) {
    return value << 1 ^ value >> 31;
  }

  private static void writeVarInt(ByteArrayOutputStream out, int value) {
    int remaining = value;
    while ((remaining & ~0x7f) != 0) {
      out.write(remaining & 0x7f | 0x80);
      remaining >>>= 7;
    }
    out.write(remaining);
  }

  private static final class TriangleEncoder {

    private final ByteArrayOutputStream codes;
    private final ByteArrayOutputStream data;
    private final int[] edgeFifo = new int[2 * FIFO_SIZE];
    private final int[] vertexFifo = new int[FIFO_SIZE];
    private int edgeOffset;
    private int vertexOffset;
    // the next vertex, if vertices are numbered in the order of their first use
    private int next;
    // the last index that was written explicitly
    private int last;

    TriangleEncoder(int indexCount) {
      this.codes = new ByteArrayOutputStream(indexCount / 3 + 1);
      this.data = new ByteArrayOutputStream(indexCount / 3 + CODE_AUX_TABLE.length);
      Arrays.fill(edgeFifo, -1);
      Arrays.fill(vertexFifo, -1);
    }

    byte[] encode(int... indices) {
      codes.write(TRIANGLES_HEADER);
      for (int i = 0; i < indices.length; i += 3) {
        int a = indices[i];
        int b = indices[i + 1];
        int c = indices[i + 2];
        int edge = findEdge(a, b, c);

        if (edge >= 0 && edge >> 2 < FREE_INDEX) {
          switch (edge & 3) {
            case 0 -> encodeWithEdge(edge >> 2, a, b, c);
            case 1 -> encodeWithEdge(edge >> 2, b, c, a);
            default -> encodeWithEdge(edge >> 2, c, a, b);
          }
        } else if (b == next) {
          encodeWithoutEdge(b, c, a);
        } else if (c == next) {
          encodeWithoutEdge(c, a, b);
        } else {
          encodeWithoutEdge(a, b, c);
        }
      }
      for (int code : CODE_AUX_TABLE) {
        data.write(code);
      }
      codes.writeBytes(data.toByteArray());

      return codes.toByteArray();
    }

    private void encodeWithEdge(int edge, int a, int b, int c) {
      int position = findVertex(c);
      int code;
      if (position >= 1 && position < MAX_VERTEX_FIFO_CODE) {
        code = position;
      } else if (c == next) {
        next++;
        code = 0;
      } else if (c + 1 == last) {
        code = 13;
        last = c;
      } else if (c == last + 1) {
        code = 14;
        last = c;
      } else {
        code = FREE_INDEX;
      }

      codes.write(edge << 4 | code);
      if (code == FREE_INDEX) {
        writeIndex(c);
      }
      if (code == 0 || code >= MAX_VERTEX_FIFO_CODE) {
        pushVertex(c);
      }
      pushEdge(c, b);
      pushEdge(a, c);
    }

    private void encodeWithoutEdge(int a, int b, int c) {
      boolean reset = a == 0 && b == 1 && c == 2 && next > 0;
      if (reset) {
        next = 0;
        Arrays.fill(vertexFifo, -1);
      }

      int positionB = findVertex(b);
      int positionC = findVertex(c);
      int codeA = a == next ? 0 : FREE_INDEX;
      if (codeA == 0) {
        next++;
      }
      int codeB = getVertexCode(b, positionB);
      int codeC = getVertexCode(c, positionC);

      int codeAux = codeB << 4 | codeC;
      int codeAuxIndex = findCodeAux(codeAux);
      if (codeA == 0 && codeAuxIndex >= 0 && !reset) {
        codes.write(FREE_INDEX << 4 | codeAuxIndex);
      } else {
        codes.write(FREE_INDEX << 4 | 14 | codeA);
        data.write(codeAux);
      }

      if (codeA == FREE_INDEX) {
        writeIndex(a);
      }
      if (codeB == FREE_INDEX) {
        writeIndex(b);
      }
      if (codeC == FREE_INDEX) {
        writeIndex(c);
      }

      pushVertex(a);
      if (codeB == 0 || codeB == FREE_INDEX) {
        pushVertex(b);
      }
      if (codeC == 0 || codeC == FREE_INDEX) {
        pushVertex(c);
      }
      pushEdge(b, a);
      pushEdge(c, b);
      pushEdge(a, c);
    }

    private int getVertexCode(int vertex, int position) {
      if (position >= 0 && position < 14) {
        return position + 1;
      }
      if (vertex == next) {
        next++;
        return 0;
      }
      return FREE_INDEX;
    }

    private void writeIndex(int index) {
      writeVarInt(data, zigzag(index - last));
      last = index;
    }

    private int findEdge(int a, int b, int c) {
      for (int i = 0; i < FIFO_SIZE; i++) {
        int index = 2 * ((edgeOffset - 1 - i) & FIFO_MASK);
        int e0 = edgeFifo[index];
        int e1 = edgeFifo[index + 1];
        if (e0 == a && e1 == b) {
          return i << 2;
        }
        if (e0 == b && e1 == c) {
          return i << 2 | 1;
        }
        if (e0 == c && e1 == a) {
          return i << 2 | 2;
        }
      }
      return -1;
    }

    private int findVertex(int vertex) {
      for (int i = 0; i < FIFO_SIZE; i++) {
        if (vertexFifo[(vertexOffset - 1 - i) & FIFO_MASK] == vertex) {
          return i;
        }
      }
      return -1;
    }

    private static int findCodeAux(int codeAux) {
      for (int i = 0; i < CODE_AUX_TABLE_USED; i++) {
        if (CODE_AUX_TABLE[i] == codeAux) {
          return i;
        }
      }
      return -1;
    }

    private void pushEdge(int a, int b) {
      edgeFifo[2 * edgeOffset] = a;
      edgeFifo[2 * edgeOffset + 1] = b;
      edgeOffset = (edgeOffset + 1) & FIFO_MASK;
    }

    private void pushVertex(int vertex) {
      vertexFifo[vertexOffset] = vertex;
      vertexOffset = (vertexOffset + 1) & FIFO_MASK;
    }
  }
}
