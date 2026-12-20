/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.foundation.domain;

import com.google.common.base.Splitter;
import de.ii.ogcapi.foundation.domain.ImmutableApiCatalog.Builder;
import de.ii.xtraplatform.base.domain.auth.User;
import de.ii.xtraplatform.entities.domain.EntityDataBuilder;
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore;
import de.ii.xtraplatform.services.domain.Service;
import de.ii.xtraplatform.services.domain.ServiceData;
import de.ii.xtraplatform.services.domain.ServiceListingProvider;
import de.ii.xtraplatform.values.domain.Identifier;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.net.URISyntaxException;
import java.security.Principal;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public abstract class ApiCatalogProvider implements ServiceListingProvider, ApiExtension {

  protected final I18n i18n;
  protected final EntityDataDefaultsStore defaultsStore;
  protected final ExtensionRegistry extensionRegistry;
  private final ApiSecurityInfo apiSecurityInfo;

  public ApiCatalogProvider(
      I18n i18n,
      EntityDataDefaultsStore defaultsStore,
      ExtensionRegistry extensionRegistry,
      ApiSecurityInfo apiSecurityInfo) {
    this.i18n = i18n;
    this.defaultsStore = defaultsStore;
    this.extensionRegistry = extensionRegistry;
    this.apiSecurityInfo = apiSecurityInfo;
  }

  @Override
  public Response getServiceListing(
      List<ServiceData> apis,
      URICustomizer uriCustomizer,
      Map<String, String> queryParameters,
      Optional<Principal> user) {
    try {
      return getServiceListing(
          apis, uriCustomizer, queryParameters, user, Optional.of(Locale.ENGLISH));
    } catch (URISyntaxException e) {
      throw new IllegalStateException("Could not generate service overview.", e);
    }
  }

  public abstract Response getServiceListing(
      List<ServiceData> services,
      URICustomizer uriCustomizer,
      Map<String, String> queryParameters,
      Optional<Principal> user,
      Optional<Locale> language)
      throws URISyntaxException;

  public abstract ApiMediaType getApiMediaType();

  private FoundationConfiguration getFoundationConfigurationDefaults() {
    EntityDataBuilder<?> builder =
        defaultsStore.getBuilder(
            Identifier.from(
                EntityDataDefaultsStore.EVENT_TYPE,
                Service.TYPE,
                OgcApiDataV2.SERVICE_TYPE.toLowerCase(Locale.ROOT)));
    if (builder instanceof OgcApiDataV2.Builder) {
      OgcApiDataV2 defaults =
          ((OgcApiDataV2.Builder) builder.fillRequiredFieldsWithPlaceholders()).build();
      return defaults
          .getExtension(FoundationConfiguration.class)
          .orElse(new ImmutableFoundationConfiguration.Builder().build());
    }
    return new ImmutableFoundationConfiguration.Builder().build();
  }

  /** Adds the links of the API catalog as Link headers, unless disabled with includeLinkHeader. */
  protected Response.ResponseBuilder withLinkHeaders(
      Response.ResponseBuilder response, ApiCatalog apiCatalog) {
    if (!Objects.equals(getFoundationConfigurationDefaults().getIncludeLinkHeader(), false)) {
      apiCatalog.getLinks().stream()
          .filter(link -> !Objects.equals(link.getTemplated(), true))
          .sorted(Link.COMPARATOR_LINKS)
          .map(Link::getLink)
          .forEach(response::links);
    }
    return response;
  }

  protected URI getApiUrl(URICustomizer uriCustomizer, String apiId, Optional<Integer> apiVersion)
      throws URISyntaxException {
    return apiVersion.isPresent()
        ? uriCustomizer
            .copy()
            .clearParameters()
            .ensureLastPathSegments(apiId, "v" + apiVersion.get())
            .ensureNoTrailingSlash()
            .build()
        : uriCustomizer
            .copy()
            .clearParameters()
            .ensureLastPathSegment(apiId)
            .ensureNoTrailingSlash()
            .build();
  }

  protected URI getApiUrl(URICustomizer uriCustomizer, List<String> subPathToLandingPage)
      throws URISyntaxException {
    return uriCustomizer
        .copy()
        .clearParameters()
        .ensureLastPathSegments(subPathToLandingPage.toArray(new String[0]))
        .ensureNoTrailingSlash()
        .build();
  }

  protected ApiCatalog getCatalog(
      List<ServiceData> services,
      URICustomizer uriCustomizer,
      Optional<Locale> language,
      Map<String, String> queryParameters,
      Optional<Principal> principal)
      throws URISyntaxException {
    final DefaultLinksGenerator linksGenerator = new DefaultLinksGenerator();
    List<String> tags =
        Splitter.on(',')
            .omitEmptyStrings()
            .trimResults()
            .splitToList(queryParameters.getOrDefault("tags", ""));
    Optional<String> name =
        Optional.ofNullable(queryParameters.get("name")).filter(s -> !s.isBlank());
    Optional<User> user = principal.filter(User.class::isInstance).map(User.class::cast);

    Map<Boolean, List<ServiceData>> apisByDiscoverable =
        services.stream()
            .sorted(Comparator.comparing(ServiceData::getLabel))
            .collect(Collectors.partitioningBy(api -> isDiscoverable(api, user)));
    List<ServiceData> discoverableApis = apisByDiscoverable.get(true);
    List<OgcApiDataV2> restrictedApis =
        apisByDiscoverable.get(false).stream()
            .filter(OgcApiDataV2.class::isInstance)
            .map(OgcApiDataV2.class::cast)
            .toList();

    // checked before filtering, a filter without matches must not lead to a login
    if (user.isEmpty() && discoverableApis.isEmpty() && !restrictedApis.isEmpty()) {
      redirectToLoginOrDenyAccess(restrictedApis, uriCustomizer, queryParameters);
    }

    List<ServiceData> apis =
        discoverableApis.stream()
            .filter(api -> hasName(api, name, language))
            .filter(api -> hasTags(api, tags))
            .toList();

    ApiMediaType mediaType = getApiMediaType();
    List<ApiMediaType> alternateMediaTypes =
        extensionRegistry.getExtensionsForType(ApiCatalogProvider.class).stream()
            .filter(ApiCatalogProvider::isEnabled)
            .map(ApiCatalogProvider::getApiMediaType)
            .filter(candidate -> !candidate.label().equals(mediaType.label()))
            .collect(Collectors.toList());

    FoundationConfiguration config = getFoundationConfigurationDefaults();

    ImmutableApiCatalog.Builder builder =
        getCatalogBuilder(
            apis, language, linksGenerator, uriCustomizer, mediaType, alternateMediaTypes, config);

    if (Objects.nonNull(config.getGoogleSiteVerification())) {
      builder.googleSiteVerification(config.getGoogleSiteVerification());
    }

    for (ApiCatalogExtension extension :
        extensionRegistry.getExtensionsForType(ApiCatalogExtension.class)) {
      builder =
          extension.process(
              builder, uriCustomizer.copy(), mediaType, alternateMediaTypes, language);
    }

    getFoundationConfigurationDefaults().getApiCatalogAdditionalEntries().stream()
        .filter(entry -> tags.isEmpty() || entry.getTags().stream().anyMatch(tags::contains))
        .forEach(builder::addApis);

    return builder.build();
  }

  private Builder getCatalogBuilder(
      List<ServiceData> apis,
      Optional<Locale> language,
      DefaultLinksGenerator linksGenerator,
      URICustomizer uriCustomizer,
      ApiMediaType mediaType,
      List<ApiMediaType> alternateMediaTypes,
      FoundationConfiguration config)
      throws URISyntaxException {
    return new Builder()
        .title(
            Objects.requireNonNullElse(
                config.getApiCatalogLabel(), i18n.get("rootTitle", language)))
        .description(
            Objects.requireNonNullElse(
                config.getApiCatalogDescription(), i18n.get("rootDescription", language)))
        .catalogUri(uriCustomizer.copy().clearParameters().ensureNoTrailingSlash().build())
        .basePath(Objects.requireNonNullElse(uriCustomizer.getPath(), ""))
        .links(
            linksGenerator.generateLinks(
                uriCustomizer, mediaType, alternateMediaTypes, i18n, language))
        .apis(
            apis.stream()
                .map(
                    api -> {
                      try {
                        if (api instanceof OgcApiDataV2) {
                          return new ImmutableApiCatalogEntry.Builder()
                              .id(api.getId())
                              .title(api.getLabel())
                              .description(api.getDescription())
                              .landingPageUri(getApiUrl(uriCustomizer, api.getSubPath()))
                              .tags(((OgcApiDataV2) api).getTags().stream().sorted().toList())
                              .isDataset(((OgcApiDataV2) api).isDataset())
                              .build();
                        }
                        return new ImmutableApiCatalogEntry.Builder()
                            .id(api.getId())
                            .title(api.getLabel())
                            .description(api.getDescription())
                            .landingPageUri(
                                getApiUrl(uriCustomizer, api.getId(), api.getApiVersion()))
                            .build();
                      } catch (URISyntaxException e) {
                        throw new IllegalStateException(
                            String.format(
                                "Could not create landing page URI for API '%s'.", api.getId()),
                            e);
                      }
                    })
                .collect(Collectors.toList()));
  }

  private static boolean hasName(
      ServiceData api, Optional<String> name, Optional<Locale> language) {
    Locale locale = language.orElse(Locale.ENGLISH);
    return name.isEmpty()
        || api.getLabel().toLowerCase(locale).contains(name.get().toLowerCase(locale));
  }

  private static boolean hasTags(ServiceData api, List<String> tags) {
    return tags.isEmpty()
        || api instanceof OgcApiDataV2 apiData
            && apiData.getTags().stream().anyMatch(tags::contains);
  }

  private boolean isDiscoverable(ServiceData api, Optional<User> user) {
    return !(api instanceof OgcApiDataV2 apiData) || apiSecurityInfo.isDiscoverable(apiData, user);
  }

  // like a restricted API, the response is thrown, because the caller only passes on the entity
  private void redirectToLoginOrDenyAccess(
      List<OgcApiDataV2> restrictedApis,
      URICustomizer uriCustomizer,
      Map<String, String> queryParameters) {
    List<LoginRedirectHandler> redirectHandlers =
        extensionRegistry.getExtensionsForType(LoginRedirectHandler.class);

    for (OgcApiDataV2 apiData : restrictedApis) {
      for (LoginRedirectHandler handler : redirectHandlers) {
        if (handler.isEnabledFor(apiData, getApiMediaType())) {
          throw new WebApplicationException(
              handler.redirect(
                  apiData,
                  uriCustomizer.copy().clearParameters().ensureNoTrailingSlash(),
                  withQueryParameters(uriCustomizer, queryParameters),
                  getActiveScopes(restrictedApis)));
        }
      }
    }

    throw new NotAuthorizedException(ApiSecurity.AUTHENTICATION_CHALLENGE);
  }

  private static URICustomizer withQueryParameters(
      URICustomizer uriCustomizer, Map<String, String> queryParameters) {
    URICustomizer uri = uriCustomizer.copy();
    queryParameters.forEach(uri::addParameter);
    return uri;
  }

  private Set<String> getActiveScopes(List<OgcApiDataV2> apis) {
    return apis.stream()
        .flatMap(apiData -> apiSecurityInfo.getActiveScopes(apiData).keySet().stream())
        .collect(Collectors.toCollection(LinkedHashSet::new));
  }
}
