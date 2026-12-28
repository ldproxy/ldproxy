/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.tiles3d.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import de.ii.ogcapi.common.domain.QueryParameterProfile;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ApiMetadata;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.DefaultLinksGenerator;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.FormatExtension;
import de.ii.ogcapi.foundation.domain.HeaderCaching;
import de.ii.ogcapi.foundation.domain.HeaderContentDisposition;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.Link;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.Profile;
import de.ii.ogcapi.foundation.domain.QueryHandler;
import de.ii.ogcapi.foundation.domain.QueryInput;
import de.ii.ogcapi.html.domain.HtmlConfiguration;
import de.ii.ogcapi.tiles3d.domain.Format3dTilesTileset;
import de.ii.ogcapi.tiles3d.domain.QueriesHandler3dTiles;
import de.ii.ogcapi.tiles3d.domain.Tile3dProviders;
import de.ii.ogcapi.tiles3d.domain.Tiles3dConfiguration;
import de.ii.xtraplatform.base.domain.ETag;
import de.ii.xtraplatform.base.domain.LogContext;
import de.ii.xtraplatform.blobs.domain.Blob;
import de.ii.xtraplatform.tiles3d.domain.ImmutableTile3dGenerationParameters;
import de.ii.xtraplatform.tiles3d.domain.ImmutableTile3dQuery;
import de.ii.xtraplatform.tiles3d.domain.Tile3dAccess;
import de.ii.xtraplatform.tiles3d.domain.Tile3dGenerationParameters;
import de.ii.xtraplatform.tiles3d.domain.Tile3dProvider;
import de.ii.xtraplatform.tiles3d.domain.Tile3dQuery;
import de.ii.xtraplatform.tiles3d.domain.spec.Tileset3d;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.InternalServerErrorException;
import jakarta.ws.rs.NotAcceptableException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.EntityTag;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Variant;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

@Singleton
@AutoBind
public class QueriesHandler3dTilesImpl implements QueriesHandler3dTiles {

  private static final String QUERY_PARAMETER_FORMAT = "f";

  private final ExtensionRegistry extensionRegistry;
  private final I18n i18n;
  private final Tile3dProviders tile3dProviders;
  private final Map<Query, QueryHandler<? extends QueryInput>> queryHandlers;

  @Inject
  public QueriesHandler3dTilesImpl(
      ExtensionRegistry extensionRegistry, I18n i18n, Tile3dProviders tile3dProviders) {
    this.extensionRegistry = extensionRegistry;
    this.i18n = i18n;
    this.tile3dProviders = tile3dProviders;
    this.queryHandlers =
        ImmutableMap.of(
            Query.TILESET,
            QueryHandler.with(QueryInputTileset.class, this::getTilesetResponse),
            Query.FILE,
            QueryHandler.with(QueryInputFile.class, this::getFileResponse));
  }

  @Override
  public Map<Query, QueryHandler<? extends QueryInput>> getQueryHandlers() {
    return queryHandlers;
  }

  public static void checkCollectionId(OgcApiDataV2 apiData, String collectionId) {
    if (!apiData.isCollectionEnabled(collectionId)) {
      throw new NotFoundException(
          MessageFormat.format("The collection ''{0}'' does not exist in this API.", collectionId));
    }
  }

  private Response getTilesetResponse(
      QueryInputTileset queryInput, ApiRequestContext requestContext) {

    final OgcApi api = requestContext.getApi();
    final OgcApiDataV2 apiData = api.getData();
    final Optional<String> collectionId = queryInput.getCollectionId();
    final Optional<FeatureTypeConfigurationOgcApi> collectionData =
        collectionId.flatMap(apiData::getCollectionData);

    if (collectionId.isPresent()) {
      checkCollectionId(api.getData(), collectionId.get());
    }

    Optional<Profile3dTiles> version = getVersion(queryInput, requestContext);
    ApiMediaType mediaType =
        version.map(Profile3dTiles::getMediaType).orElseGet(requestContext::getMediaType);
    Format3dTilesTileset outputFormat =
        getFormat3dTilesTileset(requestContext, mediaType, collectionId);

    Tileset3d tileset3d =
        tile3dProviders
            .getTileset3dMetadataOrThrow(apiData, collectionData)
            .withCopyright(api.getData().getMetadata().flatMap(ApiMetadata::getAttribution))
            .withUris(
                requestContext
                    .getUriCustomizer()
                    .copy()
                    .clearParameters()
                    .ensureTrailingSlash()
                    .toString());

    // the glTF schema is a resource of the collection, there is none for the dataset
    if (collectionId.isPresent()
        && tile3dProviders.getTile3dProvider(apiData, Tile3dProvider::seeding).isPresent()) {
      tileset3d =
          tileset3d.withSchemaUri(
              requestContext
                  .getUriCustomizer()
                  .copy()
                  .clearParameters()
                  .removeLastPathSegments(1)
                  .ensureLastPathSegments("gltf", "schema")
                  .toString());
    }

    Date lastModified = getLastModified(queryInput);
    @SuppressWarnings("UnstableApiUsage")
    EntityTag etag =
        shouldProvideEntityTag(apiData, collectionId, outputFormat)
            ? ETag.from(tileset3d, Tileset3d.FUNNEL, outputFormat.getMediaType().label())
            : null;
    Response.ResponseBuilder response = evaluatePreconditions(requestContext, lastModified, etag);
    if (Objects.nonNull(response)) {
      return response.build();
    }

    List<Link> links = getTilesetLinks(requestContext, collectionId, version);

    return prepareSuccessResponse(
            requestContext,
            queryInput.getIncludeLinkHeader() ? links : ImmutableList.of(),
            HeaderCaching.of(lastModified, etag, queryInput),
            null,
            HeaderContentDisposition.of(
                String.format(
                    "%s.tileset.%s",
                    collectionId.orElse(apiData.getId()), mediaType.fileExtension())),
            i18n.getLanguages(),
            mediaType.type())
        .entity(outputFormat.getEntity(tileset3d, links, collectionId, api, requestContext))
        .build();
  }

  /** The version of the tileset in the response, empty for HTML. */
  private Optional<Profile3dTiles> getVersion(
      QueryInputTileset queryInput, ApiRequestContext requestContext) {
    if (!isVersioned(requestContext.getMediaType())) {
      return Optional.empty();
    }

    Optional<String> collectionId = queryInput.getCollectionId();
    List<Profile3dTiles> available =
        Profile3dTiles.getAvailable(
            extensionRegistry, requestContext.getApi().getData(), collectionId);
    boolean hasFormatParameter =
        requestContext.getQueryParameterSet().getTypedValues().containsKey(QUERY_PARAMETER_FORMAT);

    return Optional.of(
        Profile3dTiles.negotiate(
                queryInput.getProfiles(),
                getDefaultVersion(requestContext, collectionId),
                available,
                profile -> hasFormatParameter || isAccepted(requestContext, profile))
            .orElseThrow(() -> notAcceptable(requestContext)));
  }

  private String getDefaultVersion(
      ApiRequestContext requestContext, Optional<String> collectionId) {
    OgcApiDataV2 apiData = requestContext.getApi().getData();
    return collectionId
        .map(id -> apiData.getExtension(Tiles3dConfiguration.class, id))
        .orElseGet(() -> apiData.getExtension(Tiles3dConfiguration.class))
        .map(cfg -> cfg.getDefaultProfiles().get(ProfileSet3dTiles.ID))
        .orElse(Profile3dTilesV1.ID);
  }

  private static boolean isVersioned(ApiMediaType mediaType) {
    return Format3dTilesTilesetJson.MEDIA_TYPE.type().equals(mediaType.type())
        || Format3dTilesTilesetGltf.MEDIA_TYPE.type().equals(mediaType.type());
  }

  private static boolean isAccepted(ApiRequestContext requestContext, Profile3dTiles profile) {
    return requestContext
        .getRequest()
        .map(
            request ->
                Objects.nonNull(
                    request.selectVariant(
                        Variant.mediaTypes(profile.getMediaType().type()).build())))
        .orElse(true);
  }

  private List<Link> getTilesetLinks(
      ApiRequestContext requestContext,
      Optional<String> collectionId,
      Optional<Profile3dTiles> version) {
    List<Profile3dTiles> available =
        Profile3dTiles.getAvailable(
            extensionRegistry, requestContext.getApi().getData(), collectionId);
    Map<ApiMediaType, List<Profile>> alternateVersions = new LinkedHashMap<>();
    available.stream()
        .filter(profile -> !version.filter(profile::equals).isPresent())
        .forEach(profile -> alternateVersions.put(profile.getMediaType(), List.of(profile)));
    List<ApiMediaType> alternateMediaTypes =
        Stream.concat(
                requestContext.getAlternateMediaTypes().stream()
                    .filter(mediaType -> !isVersioned(mediaType)),
                alternateVersions.keySet().stream())
            .toList();

    URICustomizer uriCustomizer = requestContext.getUriCustomizer().copy();
    // without the parameter the link would refer to the default version
    version
        .filter(profile -> !profile.getId().equals(getDefaultVersion(requestContext, collectionId)))
        .ifPresent(
            profile -> uriCustomizer.setParameter(QueryParameterProfile.PROFILE, profile.getId()));

    return new DefaultLinksGenerator()
        .generateLinks(
            uriCustomizer,
            version.map(Profile3dTiles::getMediaType).orElseGet(requestContext::getMediaType),
            alternateMediaTypes,
            version.<List<Profile>>map(List::of).orElse(List.of()),
            alternateVersions,
            i18n,
            requestContext.getLanguage());
  }

  private Format3dTilesTileset getFormat3dTilesTileset(
      ApiRequestContext requestContext, ApiMediaType mediaType, Optional<String> collectionId) {
    return requestContext
        .getApi()
        .getOutputFormat(Format3dTilesTileset.class, mediaType, collectionId)
        .orElseThrow(() -> notAcceptable(requestContext));
  }

  private static NotAcceptableException notAcceptable(ApiRequestContext requestContext) {
    return new NotAcceptableException(
        MessageFormat.format(
            "The requested media type ''{0}'' is not supported for this resource.",
            requestContext.getMediaType()));
  }

  private Response getFileResponse(QueryInputFile queryInput, ApiRequestContext requestContext) {
    final OgcApiDataV2 apiData = requestContext.getApi().getData();
    final Optional<String> collectionId = queryInput.getCollectionId();
    final Optional<FeatureTypeConfigurationOgcApi> collectionData =
        collectionId.flatMap(apiData::getCollectionData);

    if (collectionId.isPresent()) {
      checkCollectionId(apiData, collectionId.get());
    }

    Tile3dAccess tile3dAccess =
        tile3dProviders.getTile3dProviderOrThrow(apiData, collectionData, Tile3dProvider::access);
    boolean needsGenParams =
        tile3dProviders
            .getTile3dProvider(apiData, collectionData, Tile3dProvider::seeding)
            .isPresent();
    boolean version2Subtree =
        Tiles3dVersion2.isSubtree(queryInput.getPath())
            && Tiles3dVersion2.isAvailable(tile3dProviders, apiData, collectionData);
    String filePath =
        version2Subtree
            ? Tiles3dVersion2.toVersion1Subtree(queryInput.getPath())
            : queryInput.getPath();

    String tileset3dId =
        collectionData.isPresent()
            ? tile3dProviders.getTileset3dId(collectionData.get()).orElseThrow()
            : tile3dProviders.getTileset3dId(apiData).orElseThrow();

    Optional<Tile3dGenerationParameters> generationParameters =
        needsGenParams
            ? Optional.of(
                new ImmutableTile3dGenerationParameters.Builder()
                    .clipBoundingBox(requestContext.getApi().getSpatialExtent(collectionId))
                    .apiId(apiData.getId())
                    .collectionId(collectionId.orElse("UNKNOWN"))
                    .build())
            : Optional.empty();

    try {
      Optional<Blob> tileResult =
          tile3dAccess.getFile(getContentQuery(tileset3dId, filePath, generationParameters));

      if (tileResult.isEmpty()) {
        throw new NotFoundException();
      }

      Date lastModified = new Date(tileResult.get().lastModified());
      EntityTag eTag = tileResult.get().eTag();
      Response.ResponseBuilder response = evaluatePreconditions(requestContext, lastModified, eTag);
      if (Objects.nonNull(response)) {
        return response.build();
      }

      byte[] content = tileResult.get().content();
      byte[] result = version2Subtree ? Tiles3dVersion2.deriveSubtree(content) : content;
      String contentType =
          version2Subtree ? Tiles3dVersion2.SUBTREE_MEDIA_TYPE : tileResult.get().contentType();

      List<Link> links = getLinks(requestContext, i18n);

      return prepareSuccessResponse(
              requestContext,
              queryInput.getIncludeLinkHeader() ? links : ImmutableList.of(),
              HeaderCaching.of(lastModified, eTag, queryInput),
              null,
              null,
              i18n.getLanguages(),
              MediaType.valueOf(contentType))
          .entity(result)
          .build();
    } catch (IOException e) {
      LogContext.errorAsDebug(
          LOGGER, e, "Could not retrieve 3D tile content for collection ''{0}''.", collectionId);
      throw new InternalServerErrorException("Could not retrieve 3D tiles file");
    }
  }

  private Tile3dQuery getContentQuery(
      String tileset3dId,
      String filePath,
      Optional<Tile3dGenerationParameters> generationParameters) {
    return ImmutableTile3dQuery.builder()
        .tileset(tileset3dId)
        .fileName(filePath)
        .level(-1)
        .col(-1)
        .row(-1)
        .generationParameters(generationParameters)
        .build();
  }

  private boolean shouldProvideEntityTag(
      OgcApiDataV2 apiData, Optional<String> collectionId, FormatExtension outputFormat) {
    return !MediaType.TEXT_HTML_TYPE.equals(outputFormat.getMediaType().type())
        || (collectionId.isPresent()
                ? apiData.getExtension(HtmlConfiguration.class, collectionId.get())
                : apiData.getExtension(HtmlConfiguration.class))
            .map(HtmlConfiguration::getSendEtags)
            .orElse(false);
  }
}
