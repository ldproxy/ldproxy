/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.core.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.collections.domain.CollectionExtension;
import de.ii.ogcapi.collections.domain.ImmutableOgcApiCollection;
import de.ii.ogcapi.collections.domain.ImmutableOgcApiCollection.Builder;
import de.ii.ogcapi.common.domain.OgcApiExtent;
import de.ii.ogcapi.common.domain.OgcApiExtentSpatial;
import de.ii.ogcapi.features.core.domain.FeatureFormatExtension;
import de.ii.ogcapi.features.core.domain.FeaturesCoreConfiguration;
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders;
import de.ii.ogcapi.foundation.domain.ApiMediaType;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.FormatExtension;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.ImmutableLink;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.Profile;
import de.ii.ogcapi.foundation.domain.ProfileSet;
import de.ii.ogcapi.foundation.domain.TemporalExtent;
import de.ii.xtraplatform.crs.domain.BoundingBox;
import de.ii.xtraplatform.crs.domain.CrsInfo;
import de.ii.xtraplatform.crs.domain.CrsTransformerFactory;
import de.ii.xtraplatform.crs.domain.EpsgCrs;
import de.ii.xtraplatform.features.domain.FeatureCrs;
import de.ii.xtraplatform.features.domain.FeatureProvider;
import de.ii.xtraplatform.features.domain.FeatureSchema;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Singleton
@AutoBind
// the class assembles the collection information from many parts of the API and the provider
@SuppressWarnings("PMD.CouplingBetweenObjects")
public class CollectionExtensionFeatures implements CollectionExtension {

  private final I18n i18n;
  private final ExtensionRegistry extensionRegistry;
  private final FeaturesCoreProviders providers;
  private final StorageCrsBbox storageCrsBbox;

  @Inject
  public CollectionExtensionFeatures(
      ExtensionRegistry extensionRegistry,
      I18n i18n,
      FeaturesCoreProviders providers,
      CrsTransformerFactory crsTransformerFactory,
      CrsInfo crsInfo) {
    this.extensionRegistry = extensionRegistry;
    this.i18n = i18n;
    this.providers = providers;
    this.storageCrsBbox = new StorageCrsBbox(crsTransformerFactory, crsInfo);
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return FeaturesCoreConfiguration.class;
  }

  @Override
  public ImmutableOgcApiCollection.Builder process(
      Builder collection,
      FeatureTypeConfigurationOgcApi featureType,
      OgcApi api,
      URICustomizer uriCustomizer,
      boolean isNested,
      ApiMediaType mediaType,
      List<ApiMediaType> alternateMediaTypes,
      Optional<Locale> language) {

    final OgcApiDataV2 apiData = api.getData();
    final String collectionId = featureType.getId();

    if (!isEnabledForApi(apiData, collectionId)) {
      return collection;
    }

    collection
        .title(featureType.getLabel())
        .description(featureType.getDescription())
        .itemType(
            featureType
                .getExtension(FeaturesCoreConfiguration.class)
                .filter(ExtensionConfiguration::isEnabled)
                .flatMap(FeaturesCoreConfiguration::getItemType)
                .map(Enum::toString)
                .orElse(FeaturesCoreConfiguration.ItemType.unknown.toString()));

    api.getItemCount(collectionId)
        .filter(count -> count >= 0)
        .ifPresent(count -> collection.putExtensions("itemCount", count));

    URICustomizer uriBuilder = uriCustomizer.copy().ensureNoTrailingSlash().clearParameters();

    if (isNested) {
      // also add an untyped a self link in the Collections resource, otherwise the standard links
      // are already there
      collection.addLinks(
          new ImmutableLink.Builder()
              .href(
                  uriBuilder
                      .copy()
                      .ensureLastPathSegments("collections", collectionId)
                      .removeParameters("f")
                      .toString())
              .rel("self")
              .title(
                  i18n.get("selfLinkCollection", language)
                      .replace("{{collection}}", featureType.getLabel()))
              .build());
    }

    List<ApiMediaType> featureMediaTypes =
        extensionRegistry.getExtensionsForType(FeatureFormatExtension.class).stream()
            .filter(f -> f.isEnabledForApi(apiData, collectionId))
            .filter(f -> !f.isInternal())
            .map(FormatExtension::getMediaType)
            .filter(type -> !"*".equals(type.parameter()))
            .toList();

    List<ProfileSet> profileSets =
        extensionRegistry.getExtensionsForType(ProfileSet.class).stream()
            .filter(
                profileSet ->
                    profileSet.isEnabledForApi(apiData, collectionId)
                        && profileSet.includeAlternateLinks())
            .toList();

    featureMediaTypes.forEach(
        mtype -> {
          List<Profile> profiles =
              profileSets.stream()
                  .filter(profileSet -> profileSet.getMediaType().equals(mtype.type()))
                  .flatMap(
                      profileSet ->
                          profileSet.getProfiles(apiData, Optional.of(collectionId)).stream())
                  .toList();
          if (profiles.isEmpty()) {
            collection.addLinks(
                new ImmutableLink.Builder()
                    .href(
                        uriBuilder
                            .copy()
                            .ensureLastPathSegments("collections", collectionId, "items")
                            .setParameter("f", mtype.parameter())
                            .toString())
                    .rel("items")
                    .type(mtype.type().toString())
                    .title(
                        i18n.get("itemsLink", language)
                            .replace("{{collection}}", featureType.getLabel())
                            .replace("{{type}}", mtype.label()))
                    .build());

          } else {
            profiles.forEach(
                profile ->
                    collection.addLinks(
                        new ImmutableLink.Builder()
                            .href(
                                uriBuilder
                                    .copy()
                                    .ensureLastPathSegments("collections", collectionId, "items")
                                    .setParameter("f", mtype.parameter())
                                    .setParameter("profile", profile.getId())
                                    .toString())
                            .rel("items")
                            .type(mtype.type().toString())
                            .addProfiles(profile)
                            .title(
                                i18n.get("itemsLink", language)
                                    .replace("{{collection}}", featureType.getLabel())
                                    .replace("{{type}}", profile.getLabel()))
                            .build()));
          }
        });

    Optional<String> describeFeatureTypeUrl = Optional.empty();
    if (describeFeatureTypeUrl.isPresent()) {
      collection.addLinks(
          new ImmutableLink.Builder()
              .href(describeFeatureTypeUrl.get())
              .rel("describedby")
              .type("application/xml")
              .title(i18n.get("describedByXsdLink", language))
              .build());
    }

    // only add extents for cases where we can filter at least using 'bbox' / 'datetime'
    Optional<FeatureSchema> featureSchema = providers.getFeatureSchema(apiData, featureType);
    boolean isSpatial =
        featureSchema.map(schema -> schema.getPrimaryGeometry().isPresent()).orElse(false);
    boolean isTemporal =
        featureSchema
            .map(
                schema ->
                    schema.getPrimaryInstant().isPresent()
                        || schema.getPrimaryInterval().isPresent())
            .orElse(false);

    Optional<OgcApiExtentSpatial> spatial =
        isSpatial ? getSpatialExtent(api, featureType) : Optional.empty();
    // data with primary temporal information has a temporal extent, even if it is not known
    Optional<TemporalExtent> temporal =
        api.getTemporalExtent(collectionId)
            .or(
                () ->
                    isTemporal
                        ? Optional.of(TemporalExtent.of((String) null, null))
                        : Optional.empty());
    if (isSpatial || isTemporal) {
      collection.extent(OgcApiExtent.ofSpatial(spatial, isTemporal ? temporal : Optional.empty()));
    }

    return collection;
  }

  private Optional<OgcApiExtentSpatial> getSpatialExtent(
      OgcApi api, FeatureTypeConfigurationOgcApi featureType) {
    List<BoundingBox> bboxes =
        OgcApiExtentSpatial.withClusters(
            api.getSpatialExtent(featureType.getId()),
            api.getSpatialExtentClusters(featureType.getId()));

    if (bboxes.isEmpty()) {
      return Optional.empty();
    }

    // OGC API - Common - Part 2 requires the extent in the storage CRS, if it is not CRS84
    Optional<EpsgCrs> storageCrs =
        providers
            .getFeatureProvider(api.getData(), featureType, FeatureProvider::crs)
            .map(FeatureCrs::getNativeCrs);
    List<double[]> storageBboxes =
        storageCrs.stream()
            .flatMap(crs -> bboxes.stream().map(bbox -> storageCrsBbox.of(bbox, crs)))
            .takeWhile(Optional::isPresent)
            .flatMap(Optional::stream)
            .toList();

    // the additional bounding boxes are only useful, if they are complete
    return Optional.of(
        OgcApiExtentSpatial.of(
            bboxes,
            storageBboxes.isEmpty()
                ? Optional.empty()
                : Optional.of(
                    storageBboxes.size() == bboxes.size()
                        ? storageBboxes
                        : storageBboxes.subList(0, 1))));
  }
}
