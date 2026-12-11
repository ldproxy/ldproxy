/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.domain;

import com.google.common.io.ByteStreams;
import de.ii.xtraplatform.base.domain.ETag;
import de.ii.xtraplatform.blobs.domain.BlobReader;
import jakarta.ws.rs.core.EntityTag;
import jakarta.ws.rs.core.StreamingOutput;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import org.immutables.value.Value;

/**
 * A document in a store, with its size and time, read only when it is sent: as a whole or in parts,
 * see `ByteRanges`.
 */
@Value.Immutable
public interface StoredContent {

  /** Opens the stored document. */
  @FunctionalInterface
  interface Source {
    InputStream open() throws IOException;
  }

  @Value.Parameter
  Path getPath();

  @Value.Parameter
  long getSize();

  @Value.Parameter
  Optional<Instant> getLastModified();

  @Value.Parameter
  Source getSource();

  /**
   * The document at a path of a store.
   *
   * @param store the store
   * @param path the path of the document in the store
   * @return the document, empty when the store does not know its size
   * @throws IOException when the store cannot be read
   */
  static Optional<StoredContent> of(BlobReader store, Path path) throws IOException {
    long size = store.size(path);
    if (size < 0) {
      return Optional.empty();
    }
    // a store that cannot tell the time answers -1
    long lastModified = store.lastModified(path);
    return Optional.of(
        ImmutableStoredContent.of(
            path,
            size,
            lastModified > 0 ? Optional.of(Instant.ofEpochMilli(lastModified)) : Optional.empty(),
            () -> store.content(path).orElseThrow(() -> new NoSuchFileException(path.toString()))));
  }

  /**
   * A strong entity tag without reading the document: a stored document is written as a whole, so
   * its path, size and time identify it.
   *
   * @return the entity tag
   */
  @Value.Lazy
  default EntityTag getEntityTag() {
    return ETag.incremental()
        .put(getPath().toString())
        .put(Long.toString(getSize()))
        .put(getLastModified().map(instant -> Long.toString(instant.toEpochMilli())).orElse(""))
        .build(ETag.Type.STRONG);
  }

  /**
   * @return the whole document
   */
  default StreamingOutput whole() {
    return output -> {
      try (InputStream in = getSource().open()) {
        in.transferTo(output);
      }
    };
  }

  /**
   * @param first the first byte, counted from 0
   * @param length the number of bytes
   * @return the part of the document
   */
  default StreamingOutput part(long first, long length) {
    return output -> {
      try (InputStream in = getSource().open()) {
        in.skipNBytes(first);
        ByteStreams.copy(ByteStreams.limit(in, length), output);
      }
    };
  }
}
