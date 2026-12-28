/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.gltf.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.features.gltf.domain.GltfConfiguration.MeshCompression;
import de.ii.ogcapi.features.gltf.domain.ImmutableGltfConfiguration;
import de.ii.ogcapi.foundation.domain.ApiBuildingBlock;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * @title Features - glTF
 * @langEn Encode CityGML building features (LoD1, LoD2) as glTF 2.0.
 * @langDe Kodierung von CityGML Gebäuden (LoD1, LoD2) in glTF 2.0.
 * @scopeEn The building block *Features - glTF* adds support for glTF 2.0 as a feature encoding.
 *     Supported are the CityGML feature types `Building` and `BuildingPart`.
 *     <p>This building block supports the glTF 2.0 Extension
 *     [KHR_mesh_quantization](https://github.com/KhronosGroup/glTF/tree/main/extensions/2.0/Khronos/KHR_mesh_quantization)
 *     for a compact encoding of vertices and normals. The use of this extension is recommended and
 *     enabled by default.
 *     <p>Any feature property that is included in the glTF model enables support for the glTF 2.0
 *     extensions
 *     [EXT_mesh_features](https://github.com/CesiumGS/glTF/tree/3d-tiles-next/extensions/2.0/Vendor/EXT_mesh_features)
 *     and
 *     [EXT_structural_metadata](https://github.com/CesiumGS/glTF/tree/3d-tiles-next/extensions/2.0/Vendor/EXT_structural_metadata).
 *     The properties are stored in binary tables.
 *     <p>## Textures
 *     <p>With the option `withTextures`, the surfaces have textures, if the feature type has the
 *     following properties:
 *     <p><code>
 * - `textures`: an array of objects, the images of the building. The properties are `id`, a
 *   unique identifier of the image, and `image`, a string with the base64-encoded image (JPEG or PNG).
 * - `textureId` in each object in `surfaces`: the `id` of the image.
 * - `lod2TextureCoordinates` or `lod3TextureCoordinates` in each object in `surfaces`: a `MULTI_POLYGON`
 *   with the same polygons, rings and points as `lod2MultiSurface` or `lod3MultiSurface`. The
 *   coordinates are the positions in the image, between 0 and 1, from left to right and from bottom
 *   to top.
 *     </code>
 *     <p>For the geometry and the texture coordinates `forcePolygonCCW` must be `false`. For the
 *     texture coordinates `nativeCrs` must be set to `code: 0`, because the coordinates are not
 *     transformed. The values can be large, use the transformation `remove: ALWAYS` for the
 *     additional properties in the other feature encodings.
 *     <p>The images are combined into one image for each model. Surfaces without a texture are
 *     gray. Models with textures use the glTF 2.0 extension
 *     [KHR_materials_unlit](https://github.com/KhronosGroup/glTF/tree/main/extensions/2.0/Khronos/KHR_materials_unlit),
 *     because the images already contain light and shadow.
 *     <p>If `withSurfaceType` is also enabled, each surface has the additional property
 *     `hasTexture`. It is `true` for all surfaces of a building, if at least one of them has a
 *     texture in the model. In 3D Tiles, a style can use the property to set colors only for
 *     buildings without textures. Use the color white for the other buildings, it does not change a
 *     texture.
 * @scopeDe Der Baustein *Features - glTF* unterstützt glTF 2.0 als Kodierung für Features.
 *     Unterstützt werden die Objektarten `Building` und `BuildingPart`. Der Baustein *Features -
 *     glTF* bietet Unterstützung für glTF 2.0 als Feature-Kodierung. Unterstützt werden die
 *     CityGML-Objektarten `Building` und `BuildingPart`.
 *     <p>Dieser Baustein unterstützt die glTF 2.0 Erweiterung
 *     [KHR_mesh_quantization](https://github.com/KhronosGroup/glTF/tree/main/extensions/2.0/Khronos/KHR_mesh_quantization)
 *     für eine kompakte Kodierung von Vertices und Normalen. Die Verwendung dieser Erweiterung wird
 *     empfohlen und ist standardmäßig aktiviert.
 *     <p>Jede Feature-Eigenschaft, die im glTF-Modell enthalten ist, aktiviert die Unterstützung
 *     für die glTF 2.0-Erweiterungen
 *     [EXT_mesh_features](https://github.com/CesiumGS/glTF/tree/3d-tiles-next/extensions/2.0/Vendor/EXT_mesh_features)
 *     und
 *     [EXT_structural_metadata](https://github.com/CesiumGS/glTF/tree/3d-tiles-next/extensions/2.0/Vendor/EXT_structural_metadata).
 *     Die Eigenschaften werden in binären Tabellen gespeichert.
 *     <p>## Texturen
 *     <p>Mit der Option `withTextures` haben die Oberflächen Texturen, wenn die Objektart die
 *     folgenden Eigenschaften hat:
 *     <p><code>
 * - `textures`: ein Array von Objekten, die Bilder des Gebäudes. Die Eigenschaften sind `id`,
 *   ein eindeutiger Identifikator des Bildes, und `image`, ein String mit dem base64-kodierten Bild
 *   (JPEG oder PNG).
 * - `textureId` in jedem Objekt in `surfaces`: die `id` des Bildes.
 * - `lod2TextureCoordinates` oder `lod3TextureCoordinates` in jedem Objekt in `surfaces`: ein
 *   `MULTI_POLYGON` mit denselben Polygonen, Ringen und Punkten wie `lod2MultiSurface` oder
 *   `lod3MultiSurface`. Die Koordinaten sind die Positionen im Bild, zwischen 0 und 1, von links nach
 *   rechts und von unten nach oben.
 *     </code>
 *     <p>Für die Geometrie und die Texturkoordinaten muss `forcePolygonCCW` auf `false` gesetzt
 *     sein. Für die Texturkoordinaten muss `nativeCrs` auf `code: 0` gesetzt sein, weil die
 *     Koordinaten nicht transformiert werden. Die Werte können groß sein, verwenden Sie für die
 *     zusätzlichen Eigenschaften in den anderen Feature-Kodierungen die Transformation `remove:
 *     ALWAYS`.
 *     <p>Die Bilder werden für jedes Modell zu einem Bild zusammengefasst. Oberflächen ohne Textur
 *     sind grau. Modelle mit Texturen verwenden die glTF 2.0-Erweiterung
 *     [KHR_materials_unlit](https://github.com/KhronosGroup/glTF/tree/main/extensions/2.0/Khronos/KHR_materials_unlit),
 *     weil die Bilder bereits Licht und Schatten enthalten.
 *     <p>Wenn auch `withSurfaceType` aktiviert ist, hat jede Oberfläche die zusätzliche Eigenschaft
 *     `hasTexture`. Der Wert ist `true` für alle Oberflächen eines Gebäudes, wenn mindestens eine
 *     davon im Modell eine Textur hat. In 3D Tiles kann ein Style die Eigenschaft verwenden, um
 *     Farben nur für Gebäude ohne Texturen festzulegen. Verwenden Sie für die anderen Gebäude die
 *     Farbe Weiß, sie verändert eine Textur nicht.
 * @conformanceEn *Features - glTF* implements support for [glTF
 *     2.0](https://registry.khronos.org/glTF/specs/2.0/glTF-2.0.html) with the extensions
 *     [KHR_mesh_quantization](https://github.com/KhronosGroup/glTF/tree/main/extensions/2.0/Khronos/KHR_mesh_quantization),
 *     [KHR_materials_unlit](https://github.com/KhronosGroup/glTF/tree/main/extensions/2.0/Khronos/KHR_materials_unlit),
 *     [EXT_mesh_features](https://github.com/CesiumGS/glTF/tree/3d-tiles-next/extensions/2.0/Vendor/EXT_mesh_features),
 *     and
 *     [EXT_structural_metadata](https://github.com/CesiumGS/glTF/tree/3d-tiles-next/extensions/2.0/Vendor/EXT_structural_metadata).
 * @conformanceDe *Features - glTF* implementiert Unterstützung für [glTF
 *     2.0](https://registry.khronos.org/glTF/specs/2.0/glTF-2.0.html) mit den Erweiterungen
 *     [KHR_mesh_quantization](https://github.com/KhronosGroup/glTF/tree/main/extensions/2.0/Khronos/KHR_mesh_quantization),
 *     [KHR_materials_unlit](https://github.com/KhronosGroup/glTF/tree/main/extensions/2.0/Khronos/KHR_materials_unlit),
 *     [EXT_mesh_features](https://github.com/CesiumGS/glTF/tree/3d-tiles-next/extensions/2.0/Vendor/EXT_mesh_features),
 *     und
 *     [EXT_structural_metadata](https://github.com/CesiumGS/glTF/tree/3d-tiles-next/extensions/2.0/Vendor/EXT_structural_metadata).
 * @limitationsEn The following restrictions apply:
 *     <p><code>
 * - Only CityGML buildings, building parts and building installations in LoD1, LoD2 and LoD3 are supported.
 * - 3D Metadata:
 *   - Only properties of type SCALAR, STRING and ENUM are supported.
 *   - Arrays are not supported.
 *   - Offset and scale are not supported.
 *   - Default values are not supported.
 *     </code>
 * @limitationsDe Es gelten die folgenden Einschränkungen:
 *     <p><code>
 * Nur CityGML-Gebäude, Gebäudeteile und Gebäudeinstallationen in LoD1, LoD2 und LoD3 werden unterstützt.
 * - 3D-Metadaten:
 * - Es werden nur Eigenschaften vom Typ SCALAR, STRING und ENUM unterstützt.
 * - Arrays werden nicht unterstützt.
 * - Offset und Skalierung werden nicht unterstützt.
 * - Standardwerte werden nicht unterstützt.
 *     </code>
 * @ref:cfg {@link de.ii.ogcapi.features.gltf.domain.GltfConfiguration}
 * @ref:cfgProperties {@link de.ii.ogcapi.features.gltf.domain.ImmutableGltfConfiguration}
 * @ref:endpoints {@link de.ii.ogcapi.features.gltf.infra.EndpointGltfSchema}
 * @ref:queryParameters {@link de.ii.ogcapi.features.gltf.app.QueryParameterClampToEllipsoid},
 *     {@link de.ii.ogcapi.features.gltf.app.QueryParameterFGltfSchema}
 * @ref:pathParameters {@link de.ii.ogcapi.features.gltf.app.PathParameterCollectionIdGltf}
 */
@AutoBind
@Singleton
public class GltfBuildingBlock implements ApiBuildingBlock {

  public static final int DEFAULT_MULTIPLICITY = 3;

  @Inject
  public GltfBuildingBlock() {}

  @Override
  public ExtensionConfiguration getDefaultConfiguration() {
    return new ImmutableGltfConfiguration.Builder()
        .enabled(false)
        .meshQuantization(true)
        .meshCompression(MeshCompression.NONE)
        .withNormals(true)
        .withOutline(false)
        .polygonOrientationNotGuaranteed(true)
        .withSurfaceType(false)
        .withTextures(false)
        .maxMultiplicity(DEFAULT_MULTIPLICITY)
        .embedSchema(false)
        .schemaUri(null)
        .build();
  }
}
