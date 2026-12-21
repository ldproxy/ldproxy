/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.app;

import de.ii.ogcapi.common.domain.ApiDefinitionFormatExtension;
import de.ii.ogcapi.discovery.domain.DiscoveryConfiguration;
import de.ii.ogcapi.discovery.domain.DiscoveryLinkExtension;
import de.ii.ogcapi.discovery.domain.ImmutableDiscoveryConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.FoundationConfiguration;
import de.ii.ogcapi.foundation.domain.ImmutableFoundationConfiguration;
import de.ii.ogcapi.foundation.domain.ImmutableLink;
import de.ii.ogcapi.foundation.domain.Link;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.xtraplatform.blobs.domain.ResourceStore;
import de.ii.xtraplatform.entities.domain.EntityDataBuilder;
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore;
import de.ii.xtraplatform.services.domain.Service;
import de.ii.xtraplatform.services.domain.ServiceData;
import de.ii.xtraplatform.values.domain.Identifier;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/** Shared logic of the resources at the root of the deployment that describe all APIs. */
final class DiscoverySupport {

  /** Directory in the resource store with files that replace the generated root resources. */
  static final String ROOT_RESOURCES_DIR = "root-resources";

  static final String API_DEFINITION_PATH = "api";
  static final String SERVICE_DESC = "service-desc";
  static final String SERVICE_DOC = "service-doc";

  private DiscoverySupport() {}

  /** The enabled OGC APIs of the deployment with this building block, sorted by title. */
  static List<OgcApiDataV2> getApis(List<ServiceData> services) {
    return services.stream()
        .filter(OgcApiDataV2.class::isInstance)
        .map(OgcApiDataV2.class::cast)
        .filter(ServiceData::getEnabled)
        .filter(
            api ->
                api.getExtension(DiscoveryConfiguration.class)
                    .filter(ExtensionConfiguration::isEnabled)
                    .isPresent())
        .sorted(Comparator.comparing(ServiceData::getLabel))
        .toList();
  }

  static URI getLandingPageUri(URICustomizer rootUri, OgcApiDataV2 api) {
    try {
      return rootUri
          .copy()
          .clearParameters()
          .ensureLastPathSegments(api.getSubPath().toArray(new String[0]))
          .ensureNoTrailingSlash()
          .build();
    } catch (URISyntaxException e) {
      throw new IllegalStateException(
          String.format("Could not create landing page URI for API '%s'.", api.getId()), e);
    }
  }

  static String getRootResourceUri(URICustomizer rootUri, String path) {
    return rootUri.copy().clearParameters().ensureNoTrailingSlash().toString() + "/" + path;
  }

  /**
   * The links of an API for the root resources: the API definitions with the relation types
   * `service-desc` and `service-doc`, then the links of the enabled {@link
   * DiscoveryLinkExtension}s.
   */
  static List<Link> getApiLinks(
      ExtensionRegistry extensionRegistry, URI landingPageUri, OgcApiDataV2 api) {
    Stream<Link> apiDefinitions =
        extensionRegistry.getExtensionsForType(ApiDefinitionFormatExtension.class).stream()
            .filter(format -> format.isEnabledForApi(api))
            .filter(format -> format.getRel().isPresent())
            .sorted(Comparator.comparing(format -> format.getMediaType().parameter()))
            .map(
                format ->
                    new ImmutableLink.Builder()
                        .rel(format.getRel().get())
                        .href(
                            landingPageUri
                                + "/"
                                + API_DEFINITION_PATH
                                + "?f="
                                + format.getMediaType().parameter())
                        .type(format.getMediaType().type().toString())
                        .title(
                            String.format(
                                "%s (%s)",
                                SERVICE_DESC.equals(format.getRel().get())
                                    ? "API definition"
                                    : "API documentation",
                                format.getMediaType().type()))
                        .build());

    Stream<Link> otherLinks =
        extensionRegistry.getExtensionsForType(DiscoveryLinkExtension.class).stream()
            .filter(extension -> extension.isEnabledForApi(api))
            .flatMap(extension -> extension.getDiscoveryLinks(api, landingPageUri).stream());

    return Stream.concat(apiDefinitions, otherLinks).toList();
  }

  static <T extends ExtensionConfiguration> Optional<T> getDefaults(
      EntityDataDefaultsStore defaultsStore, Class<T> configurationType) {
    EntityDataBuilder<?> builder =
        defaultsStore.getBuilder(
            Identifier.from(
                EntityDataDefaultsStore.EVENT_TYPE,
                Service.TYPE,
                OgcApiDataV2.SERVICE_TYPE.toLowerCase(Locale.ROOT)));
    if (builder instanceof OgcApiDataV2.Builder) {
      OgcApiDataV2 defaults =
          ((OgcApiDataV2.Builder) builder.fillRequiredFieldsWithPlaceholders()).build();
      return defaults.getExtension(configurationType);
    }
    return Optional.empty();
  }

  static DiscoveryConfiguration getDiscoveryDefaults(EntityDataDefaultsStore defaultsStore) {
    return getDefaults(defaultsStore, DiscoveryConfiguration.class)
        .orElse(new ImmutableDiscoveryConfiguration.Builder().enabled(true).build());
  }

  /**
   * The resources exist if the building block is enabled in the defaults or for at least one API.
   */
  static boolean isAvailable(List<ServiceData> services, EntityDataDefaultsStore defaultsStore) {
    return getDiscoveryDefaults(defaultsStore).isEnabled() || !getApis(services).isEmpty();
  }

  static FoundationConfiguration getFoundationDefaults(EntityDataDefaultsStore defaultsStore) {
    return getDefaults(defaultsStore, FoundationConfiguration.class)
        .orElse(new ImmutableFoundationConfiguration.Builder().build());
  }

  /**
   * A file in the resource store that replaces the generated resource, served as is.
   *
   * @return the response, if the file exists
   */
  static Optional<Response> getCustomFile(
      ResourceStore rootResourcesStore, String path, String mediaType) {
    try {
      Optional<InputStream> content = rootResourcesStore.content(Path.of(path));
      if (content.isEmpty()) {
        return Optional.empty();
      }
      try (InputStream inputStream = content.get()) {
        return Optional.of(Response.ok(inputStream.readAllBytes(), mediaType).build());
      }
    } catch (IOException e) {
      throw new UncheckedIOException(
          String.format("Could not read '%s' from the resource store.", path), e);
    }
  }
}
