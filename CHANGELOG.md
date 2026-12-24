# Changelog

## v4.9.1 (24/12/2026)
#### Fixed bugs

-  various security patches
---
## v4.8.4 (24/12/2026)
#### Fixed bugs

-  various security patches
---

## v4.9.0 (20/12/2026)
#### Implemented enhancements

- tilesets: support additional links [#1915](https://github.com/ldproxy/ldproxy/issues/1915)
- codelists: support enumerations in the value store [#1901](https://github.com/ldproxy/ldproxy/issues/1901)
- Features Core: Support "Query by IDs" requirements class [#1806](https://github.com/ldproxy/ldproxy/issues/1806)
- search: execute stored queries with parameters in a form-encoded POST body [#1797](https://github.com/ldproxy/ldproxy/pull/1797)
- Search: join a result set on a composite key [#1774](https://github.com/ldproxy/ldproxy/issues/1774)
- CRUD: support req class "Return Resource Representation in Response" [#1771](https://github.com/ldproxy/ldproxy/issues/1771)
- Transactions/CRUD: option to reject empty string values [#1767](https://github.com/ldproxy/ldproxy/issues/1767)
- Feature Schema: encrypted properties [#1742](https://github.com/ldproxy/ldproxy/issues/1742)
- Search: Support 'excludeProperties' in Queries [#1733](https://github.com/ldproxy/ldproxy/issues/1733)
- OGC API Processes [#1730](https://github.com/ldproxy/ldproxy/issues/1730)
- GML: add option to include a scalar property as a comment [#1727](https://github.com/ldproxy/ldproxy/issues/1727)
- tiles: make the internal tile extent of vector tiles configurable [#1723](https://github.com/ldproxy/ldproxy/issues/1723)
- Run transactions and searches as async jobs via Prefer: respond-async [#1821](https://github.com/ldproxy/ldproxy/pull/1821)
- Support filter obligations for single features [#1796](https://github.com/ldproxy/ldproxy/pull/1796)

#### Improvements

- styles: declare the CRS of the tiling scheme as projection in adapted MapLibre styles [#1914](https://github.com/ldproxy/ldproxy/pull/1914)
- fix API definitions and schemas that keep old codelists and stored queries [#1904](https://github.com/ldproxy/ldproxy/pull/1904)
- fix and complete the OpenAPI definitions [#1829](https://github.com/ldproxy/ldproxy/pull/1829)
- Filter editor: show wildcard hint only for string and string array queryables [#1814](https://github.com/ldproxy/ldproxy/pull/1814)
- improve error message for invalid query parameter values [#1805](https://github.com/ldproxy/ldproxy/pull/1805)
- MCP: support protocol version 2025-11-25 [#1795](https://github.com/ldproxy/ldproxy/pull/1795)
- OGC API - Features - Part 4 (Create, Replace, Update, Delete): defects and conformance gaps [#1756](https://github.com/ldproxy/ldproxy/issues/1756)
- transactions: fix oversized response for Prefer return=none [#1740](https://github.com/ldproxy/ldproxy/pull/1740)
- Improve extent handling for types, tilesets and collections [#1171](https://github.com/ldproxy/ldproxy/issues/1171)
- Add Helm chart and publish it to Docker Hub [#2007](https://github.com/ldproxy/ldproxy/pull/2007)
- sorting: warn about ignored sortables also without API validation [b1ecc75](https://github.com/ldproxy/ldproxy/commit/b1ecc751a84b471651670f4c05902d496c0491d0)
- Search: improve message for invalid properties [8076fd4](https://github.com/ldproxy/ldproxy/commit/8076fd40f877a385c6a95db067aeb1316cfb72c8)
- transactions: report failures of the server or the database with status 500 [4582949](https://github.com/ldproxy/ldproxy/commit/4582949e16c8d6e73f3b33f6f2f0004eeb1667f1)
- crs: select coordinate transformations for a provider's transformation area [xtraplatform-spatial#695](https://github.com/ldproxy/xtraplatform-spatial/pull/695)
- SQL: datetime filters that can use indexes (opt-in) [xtraplatform-spatial#683](https://github.com/ldproxy/xtraplatform-spatial/pull/683)
- Allow concat types to omit primary instants in some main tables [xtraplatform-spatial#682](https://github.com/ldproxy/xtraplatform-spatial/pull/682)
- fix slow filters on multi-valued properties in joined tables [xtraplatform-spatial#663](https://github.com/ldproxy/xtraplatform-spatial/pull/663)
- features/sql: add a leak detection threshold for the connection pool [xtraplatform-spatial#627](https://github.com/ldproxy/xtraplatform-spatial/pull/627)

#### Fixed bugs

- fix PUT of a stored query that always failed with 400 [#1903](https://github.com/ldproxy/ldproxy/pull/1903)
- fix server errors and rejected valid requests found by API conformance tests [#1827](https://github.com/ldproxy/ldproxy/pull/1827)
- fix hanging requests, immutable caching of non-versioned features and stack traces in MCP errors [#1826](https://github.com/ldproxy/ldproxy/pull/1826)
- Tiles: add "crs" to TilePoint [#1816](https://github.com/ldproxy/ldproxy/pull/1816)
- Database Connection Pool starvation [#1761](https://github.com/ldproxy/ldproxy/issues/1761)
- fix unstyled HTML error pages [86c5a08](https://github.com/ldproxy/ldproxy/commit/86c5a08545083b2fdb9ce6608ec9f94ea15bd3b9)
- fix missing map style on collection pages without a layer in the API style [0c57161](https://github.com/ldproxy/ldproxy/commit/0c57161462cd87cf5776847f5346113dbcb14691)
- fix JavaScript error on HTML pages of collections and APIs without a spatial extent [7060fa3](https://github.com/ldproxy/ldproxy/commit/7060fa308d71a3b6c3f7496f6e86b031bd410959)
- fix 500 on Cesium HTML feature pages without features [486796a](https://github.com/ldproxy/ldproxy/commit/486796ad52a5ad1ddcad31020c177b369a001a37)
- fix error when deriving a collection style from a style with a layer without source layer [a881054](https://github.com/ldproxy/ldproxy/commit/a881054136afc607bc7910de2e8d15f7501dcafa)
- fix empty 200 response of /versions when the feature query fails [55424be](https://github.com/ldproxy/ldproxy/commit/55424be2303d48b22ee9c79fa83e04024c9e1677)
- fix 400 for an empty exclude-properties value [62f9174](https://github.com/ldproxy/ldproxy/commit/62f9174b8e97aa5aed9733bec88632d33a5025e6)
- fix missing 400 for requests with both properties and exclude-properties [648834d](https://github.com/ldproxy/ldproxy/commit/648834d50af0e99e8b0d201d039134a6f6c0885e)
- fix Content-Temporal-Extent and Content-Bounding-Box headers not matching the API definition [89b2cb5](https://github.com/ldproxy/ldproxy/commit/89b2cb5915147cc6d3b28f55b4d50086e94234ec) [ab31f3a](https://github.com/ldproxy/ldproxy/commit/ab31f3a74b158f8d7e6ce9fab0b1ca214f9c3cc5)
- fix 500 for stored query integer parameters beyond the 32-bit range [cc86c30](https://github.com/ldproxy/ldproxy/commit/cc86c30c70dd769d614cc1ab9871a299fb64818b)
- fix WMTS capabilities listing UpperCorner before LowerCorner [90e596d](https://github.com/ldproxy/ldproxy/commit/90e596d098f86788e153a1397db8e6ef673dd13d)
- fix unsatisfiable bbox schema in MCP collection tools [db1a724](https://github.com/ldproxy/ldproxy/commit/db1a724a623664177794414cae175afb7b02f3f0)
- fix garbled parameter descriptions in stored-query MCP tools and API definitions [23ea622](https://github.com/ldproxy/ldproxy/commit/23ea622b1ba47dbb86b997371b30ae1d16e75e2b)
- fix empty Link header when the links exceed the header size budget [aa82f4a](https://github.com/ldproxy/ldproxy/commit/aa82f4aced23a9e71127d1535b458569987f35f2)
- fix inconsistent schema endpoints [69ff026](https://github.com/ldproxy/ldproxy/commit/69ff026650661206b58b83e2c33976c9524855bc)
- fix Swagger UI with OIDC but no login provider [ab0354b](https://github.com/ldproxy/ldproxy/commit/ab0354b16cbd1cb58858151510abe07fdd0e7a49)
- fix a batch transaction executed atomically when its semantic follows the actions [213d991](https://github.com/ldproxy/ldproxy/commit/213d9917fe7e159a3ecc941505a50049387a7029)
- fix GML validation hanging when a host of an included schema is unreachable [75e5e60](https://github.com/ldproxy/ldproxy/commit/75e5e602bb85904e4bda2ec9d474f0c18bc74269)
- fix GML server error when the schema mapping is skipped [c73cc28](https://github.com/ldproxy/ldproxy/commit/c73cc281b6113ba8804b1ffb942d46d6375ee121)
- fix empty tiles cached when the data extent cannot be computed [xtraplatform-spatial#601](https://github.com/ldproxy/xtraplatform-spatial/pull/601)

#### Dependency updates

- Update dependency io.github.classgraph:classgraph to v6.0.3 (maintenance-7.1) by @renovate[bot] in [https://github.com/ldproxy/xtraplatform/pull/591](https://github.com/ldproxy/xtraplatform/pull/591)
- Update dependency org.bouncycastle:bcprov-jdk18on to v1.87 (master) by @renovate[bot] in [https://github.com/ldproxy/xtraplatform/pull/560](https://github.com/ldproxy/xtraplatform/pull/560)
- Update dependency org.bouncycastle:bcpkix-jdk18on to v1.87 (master) by @renovate[bot] in [https://github.com/ldproxy/xtraplatform/pull/559](https://github.com/ldproxy/xtraplatform/pull/559)
- Update dependency redis.clients:jedis to v8.0.2 (master) by @renovate[bot] in [https://github.com/ldproxy/xtraplatform/pull/520](https://github.com/ldproxy/xtraplatform/pull/520)
- Update dependency commons-codec:commons-codec to v1.23.0 (master) by @renovate[bot] in [https://github.com/ldproxy/xtraplatform/pull/526](https://github.com/ldproxy/xtraplatform/pull/526)
- Update dependency org.threeten:threeten-extra to v1.11.0 (master) by @renovate[bot] in [https://github.com/ldproxy/xtraplatform/pull/534](https://github.com/ldproxy/xtraplatform/pull/534)
- Update dependency org.postgresql:postgresql to v42.7.15 (master) by @renovate[bot] in [https://github.com/ldproxy/xtraplatform-spatial/pull/710](https://github.com/ldproxy/xtraplatform-spatial/pull/710)
- Update dependency org.duckdb:duckdb_jdbc to v2.0.1.0 (master) by @renovate[bot] in [https://github.com/ldproxy/xtraplatform-spatial/pull/705](https://github.com/ldproxy/xtraplatform-spatial/pull/705)
- Update dependency org.xerial:sqlite-jdbc to v3.54.1.0 (master) by @renovate[bot] in [https://github.com/ldproxy/xtraplatform-spatial/pull/680](https://github.com/ldproxy/xtraplatform-spatial/pull/680)
- Update dependency com.github.jsqlparser:jsqlparser to v5.4 (master) by @renovate[bot] in [https://github.com/ldproxy/xtraplatform-spatial/pull/634](https://github.com/ldproxy/xtraplatform-spatial/pull/634)
- Update commonmark to v0.33.0 (master) by @renovate[bot] in [https://github.com/ldproxy/xtraplatform-spatial/pull/707](https://github.com/ldproxy/xtraplatform-spatial/pull/707)
- Update mcp to v2.1.0 (master) by @renovate[bot] in [https://github.com/ldproxy/ldproxy/pull/1824](https://github.com/ldproxy/ldproxy/pull/1824)
- Update dependency com.networknt:json-schema-validator to v2.0.8 (master) by @renovate[bot] in [https://github.com/ldproxy/ldproxy/pull/1801](https://github.com/ldproxy/ldproxy/pull/1801)
- Update dependency org.spdx:java-spdx-library to v2.0.5 (master) by @renovate[bot] in [https://github.com/ldproxy/ldproxy/pull/1783](https://github.com/ldproxy/ldproxy/pull/1783)
- Update dependency maplibre-gl to v6.15.0 (master) by @renovate[bot] in [https://github.com/ldproxy/ldproxy/pull/1855](https://github.com/ldproxy/ldproxy/pull/1855)
---
## v4.8.3 (22/11/2026)
#### Fixed bugs

-  apiVersion redirect has double slash [#1931](https://github.com/ldproxy/ldproxy/issues/1931)
-  various issues with feature types using root concat [#1930](https://github.com/ldproxy/ldproxy/issues/1930)
-  requests hanging when the database rejects the first query [#1929](https://github.com/ldproxy/ldproxy/issues/1929)

#### Dependency updates

* Update dependency io.minio:minio to v9.0.4 (maintenance-7.0) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/549
* Update dependency io.github.classgraph:classgraph to v4.8.200 (maintenance-7.0) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/554
* Update swagger to v2.2.56 (maintenance-7.0) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/570
* Update dependency org.postgresql:postgresql to v42.7.14 (maintenance-8.0) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/648
* Update dependency com.github.ElectronicChartCentre:java-vector-tile to v1.4.2 (maintenance-8.0) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/660

---
## v4.8.2 (07/10/2026)
#### Fixed bugs

- Mapbox Vector Tiles: deeply nested properties are missing [#1773](https://github.com/ldproxy/ldproxy/issues/1773)
- MCP Server fails in v4.8 [#1769](https://github.com/ldproxy/ldproxy/issues/1769)
- fix missing geometries in GeoJSON search responses [#1790](https://github.com/ldproxy/ldproxy/issues/1790)

---
## v4.8.1 (01/09/2026)
#### Improvements

-  GeoPackage: spatial queries slow on large tables [#1758](https://github.com/ldproxy/ldproxy/issues/1758)
-  GML: Improve XML Schema cache [#1749](https://github.com/ldproxy/ldproxy/issues/1749)
-  SQL: fix requests hanging forever when a streamed read stops delivering rows [#1748](https://github.com/ldproxy/ldproxy/issues/1748)

#### Fixed bugs

-  Queryables as query parameter validation too strict [#1764](https://github.com/ldproxy/ldproxy/issues/1764)
-  CQL2: LIKE matches case-insensitively on GeoPackage [#1747](https://github.com/ldproxy/ldproxy/issues/1747)
-  CORS: drop Access-Control-Allow-Credentials [#1746](https://github.com/ldproxy/ldproxy/issues/1746)
-  Filter cannot be deleted in HTML filter editor — old value stays applied and blocks selecting a different one [#1737](https://github.com/ldproxy/ldproxy/issues/1737)
-  intermittent 500 responses for the first requests after startup [#1735](https://github.com/ldproxy/ldproxy/issues/1735)
-  Projections: properties/exclude-properties does not consider useAlias [#1732](https://github.com/ldproxy/ldproxy/issues/1732)
-  GML: XML attributes emitted before the GML feature element [#1726](https://github.com/ldproxy/ldproxy/issues/1726)
-  Source tilesets are not seeded when they have no collection [#1722](https://github.com/ldproxy/ldproxy/issues/1722)

#### Dependency updates

* Update swagger to v2.2.54 (maintenance-7.0) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/473
* Update dependency io.github.classgraph:classgraph to v4.8.194 (maintenance-7.0) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/488
* Update dependency org.xerial:sqlite-jdbc to v3.53.4.0 (maintenance-8.0) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/623
* Update dependency com.networknt:json-schema-validator to v2.0.7 (maintenance-4.8) by @renovate[bot] in https://github.com/ldproxy/ldproxy/pull/1754

---
## v4.8.0 (05/08/2026)
#### Implemented enhancements

-  official helm chart [#1718](https://github.com/ldproxy/ldproxy/issues/1718)
-  configurable token clock skew [#1713](https://github.com/ldproxy/ldproxy/issues/1713)
-  Geometries in additional coordinate reference systems [#1692](https://github.com/ldproxy/ldproxy/issues/1692)
-  Search: chain queries via semi-joins in a single query expression (result sets) [#1646](https://github.com/ldproxy/ldproxy/issues/1646)
-  provider: add option to declare globally unique feature ids [#1642](https://github.com/ldproxy/ldproxy/issues/1642)
-  add support for OGC API Features: Versioned Features [#1640](https://github.com/ldproxy/ldproxy/issues/1640)
-  add audit logging [#1635](https://github.com/ldproxy/ldproxy/issues/1635)
-  Feature Schema: support multiple geometry types [#1630](https://github.com/ldproxy/ldproxy/issues/1630)
-  add support for OGC API Features Part 11: Atomic and Batch Transactions [#1623](https://github.com/ldproxy/ldproxy/issues/1623)
-  add GML support for CRUD [#1621](https://github.com/ldproxy/ldproxy/issues/1621)
-  NAS support [#1618](https://github.com/ldproxy/ldproxy/issues/1618)
-  add GeoParquet feature provider [#1604](https://github.com/ldproxy/ldproxy/issues/1604)
-  CQL2 custom functions [#1591](https://github.com/ldproxy/ldproxy/issues/1591)
-  Versioning API definitions [#807](https://github.com/ldproxy/ldproxy/issues/807)

#### Improvements

-  Search: offer HTML only for queries in the default CRS [#1701](https://github.com/ldproxy/ldproxy/issues/1701)
-  landing page: show the aggregated number of features of all collections [#1698](https://github.com/ldproxy/ldproxy/issues/1698)
-  SQL: avoid redundant meta queries for large result limits [#1643](https://github.com/ldproxy/ldproxy/issues/1643)
-  JSON-FG 1.0 and OGC API Features Part 5: Schemas 1.0 have been published [#1602](https://github.com/ldproxy/ldproxy/issues/1602)
-  Search: links in ad-hoc queries [#906](https://github.com/ldproxy/ldproxy/issues/906)

#### Fixed bugs

-  Hikari Connection Pool starvation [#1711](https://github.com/ldproxy/ldproxy/issues/1711)
-  Styles: tile-matrix-set style links missing in collection style listings [#1703](https://github.com/ldproxy/ldproxy/issues/1703)
-  CQL2: NOT and IS NULL filter predicates on joined properties never match [#1694](https://github.com/ldproxy/ldproxy/issues/1694)
-  Content-Crs header does not echo the CRS84 alias URI used in the request [#1681](https://github.com/ldproxy/ldproxy/issues/1681)
-  Search: disable feature formats with fixed schemas [#1662](https://github.com/ldproxy/ldproxy/issues/1662)
-  Search: incorrect encoding of features in multi-collection queries [#1661](https://github.com/ldproxy/ldproxy/issues/1661)
-  GML: hide `conformance` configuration option [#1657](https://github.com/ldproxy/ldproxy/issues/1657)

#### Dependency updates

* Update dropwizard to 4.0.17 [#1039](https://github.com/ldproxy/ldproxy/issues/1039)
* Update minio to v9.0.3 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/413
* Update threeten to v1.10.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/418
* Update dependency redis.clients:jedis to v7.5.3 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/430
* Update dependency io.github.classgraph:classgraph to v4.8.186 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/444
* Update dependency commons-codec:commons-codec to v1.22.1 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/447
* Update swagger to v2.2.53 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/449
* Update dependency com.fasterxml:aalto-xml to v1.4.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/510
* Update dependency com.fasterxml.staxmate:staxmate to v2.4.2 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/513
* Update commonmark to v0.29.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/545
* Update hikaricp to v7.1.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/532
* Update dependency org.postgresql:postgresql to v42.7.13 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/572
* Update dependency org.xerial:sqlite-jdbc to v3.53.2.1 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/581
* Update dependency org.duckdb:duckdb_jdbc to v1.5.5.1 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/589

---
## v4.7.2 (14/07/2026)
#### Fixed bugs

-  duplicated properties after `xtractl entity reload` [#1690](https://github.com/ldproxy/ldproxy/issues/1690)
-  XACML policy decisions always fail [#1689](https://github.com/ldproxy/ldproxy/issues/1689)

#### Dependency updates

* Update minio to v9.0.3 (maintenance-6.7) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/415
* Update swagger to v2.2.52 (maintenance-6.7) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/424
* Update dependency org.postgresql:postgresql to v42.7.13 (maintenance-7.7) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/573
* Update dependency org.spdx:java-spdx-library to v2.0.4 (maintenance-4.7) by @renovate[bot] in https://github.com/ldproxy/ldproxy/pull/1674

---
## v4.7.1 (05/06/2026)
#### Fixed bugs

-  Oracle: error when combining `offset` and `sortby` [#1629](https://github.com/ldproxy/ldproxy/issues/1629)
- `sortKeyUnique=false` has no effect [#1628](https://github.com/ldproxy/ldproxy/issues/1628)
-  WFS provider: server error when processing point geometries [#1597](https://github.com/ldproxy/ldproxy/issues/1597)
-  incorrect mapping of a feature schema with nested objects to JSON Schema [#1595](https://github.com/ldproxy/ldproxy/issues/1595)
-  Features in HTML: CRS handling results in incorrect responses [#1585](https://github.com/ldproxy/ldproxy/issues/1585)
-  error when requesting a geometry in a 3D CRS in a 2D CRS [#1584](https://github.com/ldproxy/ldproxy/issues/1584)

#### Dependency updates

* Update dependency redis.clients:jedis to v7.4.1 (maintenance-6.7) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/350
* Update swagger to v2.2.50 (maintenance-6.7) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/397
* Update dependency io.minio:minio to v9.0.1 (maintenance-6.7) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/403
* Update dependency org.postgresql:postgresql to v42.7.11 (maintenance-7.7) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/489
* Update dependency com.fasterxml.staxmate:staxmate to v2.4.2 (maintenance-7.7) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/514
---

## v4.7.0 (03/04/2026)

#### Implemented enhancements

-  Page size and CRS selection in HTML view [#1561](https://github.com/ldproxy/ldproxy/issues/1561)
-  Support vector tile basemaps [#782](https://github.com/ldproxy/ldproxy/issues/782)

#### Fixed bugs

-  ArcGIS Pro styles not listed [#1569](https://github.com/ldproxy/ldproxy/issues/1569)
-  JSON-FG: secondary geometry not handled properly [#1554](https://github.com/ldproxy/ldproxy/issues/1554)

#### Dependency updates

* Update dependency commons-codec:commons-codec to v1.21.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/328
* Update dependency com.fasterxml.uuid:java-uuid-generator to v5.2.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/302
* Update dropwizard to v3.0.17 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/325
* Update dependency io.minio:minio to v9 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/342
* Update dependency redis.clients:jedis to v7.4.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/304
* Update swagger to v2.2.46 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/345
* Update dependency org.postgresql:postgresql to v42.7.10 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/430
* fix(deps): update commonmark to v0.28.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/459
* Update dependency org.spdx:java-spdx-library to v2.0.3 (master) by @renovate[bot] in https://github.com/ldproxy/ldproxy/pull/1558
* Update dependency org.wololo:flatgeobuf to v3.29.0 (master) by @renovate[bot] in https://github.com/ldproxy/ldproxy/pull/1572

---

## v4.6.2 (13/03/2026)

#### Dependency updates

* Update swagger to v2.2.45 (maintenance-6.6) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/340
* Update dropwizard to v3.0.17 (maintenance-6.6) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/338
* Update org.postgresql:postgresql to v42.7.10 (maintenance-7.6) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/446
* Update commonmark to v0.27.1 (maintenance-7.6) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/444

---

## v4.6.1 (24/01/2026)

#### Fixed bugs

-  tile seeding takes much longer [#1549](https://github.com/ldproxy/ldproxy/issues/1549)
-  OpenLayers no longer working if no default style is set [#1548](https://github.com/ldproxy/ldproxy/issues/1548)
-  mixed content error when loading OpenAPI documentation [#1543](https://github.com/ldproxy/ldproxy/issues/1543)
-  tile buffer too small when using PGIS_TILES [#1542](https://github.com/ldproxy/ldproxy/issues/1542)
-  HTML: Missing links to MVT tilesets in collection [#1540](https://github.com/ldproxy/ldproxy/issues/1540)
-  JSON-FG: server error, if SCHEMA is not enabled [#1538](https://github.com/ldproxy/ldproxy/issues/1538)

---

## v4.6.0 (23/12/2025)
#### Implemented enhancements

-  add MCP support [#1536](https://github.com/ldproxy/ldproxy/issues/1536)
-  tile seeding with multiple replicas [#1533](https://github.com/ldproxy/ldproxy/issues/1533)
-  glTF: add options to declare the EXT_structural_metadata schema [#1529](https://github.com/ldproxy/ldproxy/issues/1529)
-  GML: support srsDimension attribute [#1516](https://github.com/ldproxy/ldproxy/issues/1516)
-  improve feature query performance: skip unnecessary pipeline steps [#1508](https://github.com/ldproxy/ldproxy/issues/1508)
-  add license information to the landing page [#1506](https://github.com/ldproxy/ldproxy/issues/1506)
-  provider for predefined 3D Tiles datasets [#1500](https://github.com/ldproxy/ldproxy/issues/1500)
-  support custom translations for HTML pages [#1498](https://github.com/ldproxy/ldproxy/issues/1498)
-  add internationalization for filter and sorting editors [#1493](https://github.com/ldproxy/ldproxy/issues/1493)
-  add an editor for sortBy in html feature collections [#1491](https://github.com/ldproxy/ldproxy/issues/1491)
-  control default sorting of features [#1479](https://github.com/ldproxy/ldproxy/issues/1479)
-  Styles: support multiple sprites in MapLibre styles [#1475](https://github.com/ldproxy/ldproxy/issues/1475)

#### Improvements

-  web map popup with feature navigation [#1531](https://github.com/ldproxy/ldproxy/issues/1531)
-  add metadata to MapLibre styles in other tile matrix sets [#1521](https://github.com/ldproxy/ldproxy/issues/1521)
-  dedicated providers for 3D Tiles [#1499](https://github.com/ldproxy/ldproxy/issues/1499)

#### Fixed bugs

-  TileMatrixSets as JSON: suppress empty arrays [#1537](https://github.com/ldproxy/ldproxy/issues/1537)
-  accessing a collection style results in an error [#1523](https://github.com/ldproxy/ldproxy/issues/1523)
-  OpenLayers client always uses OSM background map [#1520](https://github.com/ldproxy/ldproxy/issues/1520)
-  CRUD: geometry of inserted feature is null [#1519](https://github.com/ldproxy/ldproxy/issues/1519)
-  tags in API catalog not working anymore [#1512](https://github.com/ldproxy/ldproxy/issues/1512)
-  execution of stored queries takes a long time [#1510](https://github.com/ldproxy/ldproxy/issues/1510)

#### Dependency updates

* Update swagger to v2.2.41 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/299
* Update dependency commons-codec:commons-codec to v1.20.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/297
* Update dependency org.xerial:sqlite-jdbc to v3.51.0.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/415
* Update commonmark to v0.27.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/409

---

## v4.5.1 (05/11/2025)
#### Improvements

-  support paging headers for all encodings [#812](https://github.com/ldproxy/ldproxy/issues/812)

#### Fixed bugs

-  alternate links to GeoJSON are dropped, if JSON-FG is not enabled [#1504](https://github.com/ldproxy/ldproxy/issues/1504)
-  concat for value arrays leads to errors [#1497](https://github.com/ldproxy/ldproxy/issues/1497)
-  incorrect handling of MapLibre styles with a TileJSON URL [#1495](https://github.com/ldproxy/ldproxy/issues/1495)
-  incorrect handling of MapLibre styles for other tile matrix sets [#1494](https://github.com/ldproxy/ldproxy/issues/1494)
-  xtratiler seeding not properly logged anymore [#1486](https://github.com/ldproxy/ldproxy/issues/1486)
-  path prefix in `externalUrl` is ignored [#1484](https://github.com/ldproxy/ldproxy/issues/1484)
-  JSON-FG: conformance class for circular arcs not declared [#1482](https://github.com/ldproxy/ldproxy/issues/1482)
-  simplified circular arcs result in invalid geometries [#1480](https://github.com/ldproxy/ldproxy/issues/1480)
-  static resources not found when collection id equals api id [#1477](https://github.com/ldproxy/ldproxy/issues/1477)

#### Dependency updates

* Update dependency io.github.classgraph:classgraph to v4.8.184 (maintenance-6.5) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/295
* Update swagger to v2.2.40 (maintenance-6.5) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/296

---

## v4.5.0 (12/10/2025)
#### Implemented enhancements

-  tile seeding on feature changes [#1459](https://github.com/ldproxy/ldproxy/issues/1459)
-  tile seeding priorities [#1449](https://github.com/ldproxy/ldproxy/issues/1449)
-  Styles: adjust MapLibre styles for other tile matrix sets [#1446](https://github.com/ldproxy/ldproxy/issues/1446)
-  JSON-FG: Support embedding [#1421](https://github.com/ldproxy/ldproxy/issues/1421)
-  support profile for codelists in schemas, consolidate schema classes [#1420](https://github.com/ldproxy/ldproxy/issues/1420)
-  support circular arcs [#1398](https://github.com/ldproxy/ldproxy/issues/1398)
-  html-representation for the /schema-resource of a collection [#1256](https://github.com/ldproxy/ldproxy/issues/1256)
-  add pretty parameter for JSON output [#222](https://github.com/ldproxy/ldproxy/issues/222)

#### Improvements

-  support API specific permission claim name [#1464](https://github.com/ldproxy/ldproxy/issues/1464)
-  provide static assets per API [#1462](https://github.com/ldproxy/ldproxy/issues/1462)
-  support header `X-Forwarded-Prefix` [#1461](https://github.com/ldproxy/ldproxy/issues/1461)
-  upgrade JSON-FG to v0.3 [#1397](https://github.com/ldproxy/ldproxy/issues/1397)
-  support pre-condition checks for all CRUD operations [#1034](https://github.com/ldproxy/ldproxy/issues/1034)

#### Fixed bugs

-  3D Tiles are always empty, if `computeNumberMatched=false` [#1468](https://github.com/ldproxy/ldproxy/issues/1468)

#### Dependency updates

* Update dependency io.github.classgraph:classgraph to v4.8.181 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/239
* Update dependency commons-codec:commons-codec to v1.19.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/248
* Update jjwt to v0.13.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/259
* Update swagger to v2.2.38 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/274
* Update dependency com.fasterxml.uuid:java-uuid-generator to v5.1.1 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/280
* Update dependency io.minio:minio to v8.6.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/282
* Update dependency io.reactivex.rxjava3:rxjava to v3.1.12 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/281
* Update dropwizard to v3.0.16 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/266
* Update dependency org.xerial:sqlite-jdbc to v3.50.3.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/372
* Update dependency com.zaxxer:HikariCP to v7.0.2 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/385
* Update dependency org.postgresql:postgresql to v42.7.8 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/396
* Update commonmark to v0.26.0 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/393
* Update dependency com.fasterxml:aalto-xml to v1.3.4 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/402
* Update schemacrawler to v16.29.1 (master) by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/405

---

## v4.4.2 (30/08/2025)
#### Fixed bugs

-  index out of bounds error for complex mapping [#1439](https://github.com/ldproxy/ldproxy/issues/1439)
-  object arrays contain at most one entry [#1438](https://github.com/ldproxy/ldproxy/issues/1438)
-  CRUD: custom primary keys are ignored [#1437](https://github.com/ldproxy/ldproxy/issues/1437)
-  S3 store source do not work anymore [#1436](https://github.com/ldproxy/ldproxy/issues/1436)

#### Dependency updates

* Update dropwizard to v3.0.15 by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/250
* Update dependency io.reactivex.rxjava3:rxjava to v3.1.11 by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/247
* Update swagger to v2.2.36 by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/264
* Update dependency io.github.classgraph:classgraph to v4.8.181 by @renovate[bot] in https://github.com/ldproxy/xtraplatform/pull/246
* Update dependency org.xerial:sqlite-jdbc to v3.50.3.0 by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/373
* Update schemacrawler to v16.26.3 by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/369
* Update dependency com.zaxxer:HikariCP to v6.3.2 by @renovate[bot] in https://github.com/ldproxy/xtraplatform-spatial/pull/375

---

## v4.4.1 (18/07/2025)
#### Fixed bugs

-  tile seeding fails when using `startup: SYNC` [#1432](https://github.com/ldproxy/ldproxy/issues/1432)
-  Oracle provider cannot connect when using GSS [#1431](https://github.com/ldproxy/ldproxy/issues/1431)
-  computation of spatial extents does not work [#1428](https://github.com/ldproxy/ldproxy/issues/1428)
-  feature provider does not start when using combination of `concat` and `embed` [#1427](https://github.com/ldproxy/ldproxy/issues/1427)
-  CQL2: using properties of type `VALUE_ARRAY` does not work [#1426](https://github.com/ldproxy/ldproxy/issues/1426)
-  CQL2: function `ALIKE` does not work [#1425](https://github.com/ldproxy/ldproxy/issues/1425)

---

## v4.4.0 (30/06/2025)
#### Implemented enhancements

-  Advanced CRUD [#1408](https://github.com/ldproxy/ldproxy/issues/1408)
-  support vector tile generation with ST_AsMVT from PostGIS [#1390](https://github.com/ldproxy/ldproxy/issues/1390)
-  configurable YAML file size limit [#1389](https://github.com/ldproxy/ldproxy/issues/1389)
-  CQL2: Predicate to filter array values with LIKE [#1375](https://github.com/ldproxy/ldproxy/issues/1375)

#### Improvements

-  In MapLibre popups, render HTTP URLs as clickable links [#1367](https://github.com/ldproxy/ldproxy/issues/1367)
-  Improve 3D Tiles / glTF performance [#1358](https://github.com/ldproxy/ldproxy/issues/1358)

#### Fixed bugs

-  Features HTML: map is not shown when primary geometry is nested [#1406](https://github.com/ldproxy/ldproxy/issues/1406)
-  OIDC login redirect may return http 400 [#1404](https://github.com/ldproxy/ldproxy/issues/1404)
-  http 500 when using filter obligation [#1400](https://github.com/ldproxy/ldproxy/issues/1400)
-  Features HTML: No filter editor for feature types without geometry [#1395](https://github.com/ldproxy/ldproxy/issues/1395)

#### Dependency updates

* Update jackson to v2.18.3 (master) by @renovate in https://github.com/ldproxy/xtraplatform/pull/223
* Update dropwizard to v3.0.14 (master) by @renovate in https://github.com/ldproxy/xtraplatform/pull/232
* Update swagger to v2.2.34 (master) by @renovate in https://github.com/ldproxy/xtraplatform/pull/237
* Update dependency com.zaxxer:HikariCP to v6.3.0 (master) by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/334
* Update dependency com.github.jsqlparser:jsqlparser to v5.3 (master) by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/339
* Update schemacrawler to v16.26.1 (master) by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/352
* Update dependency org.postgresql:postgresql to v42.7.7 (master) by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/355
* Update dependency org.xerial:sqlite-jdbc to v3.50.2.0 (master) by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/364
---

## v4.3.2 (28/05/2025)
#### Fixed bugs

-  missing path parameter validation for style id with map tiles [#1383](https://github.com/ldproxy/ldproxy/issues/1383)
-  tag filtering does not work for additional entries in API catalog [#1381](https://github.com/ldproxy/ldproxy/issues/1381)
-  MapLibre: no popup on MultiPoint geometries [#1378](https://github.com/ldproxy/ldproxy/issues/1378)

#### Dependency updates

* Update dropwizard to v3.0.14 (maintenance-6.3) by @renovate in https://github.com/ldproxy/xtraplatform/pull/233
* Update swagger to v2.2.32 (maintenance-6.3) by @renovate in https://github.com/ldproxy/xtraplatform/pull/230
* Update schemacrawler to v16.25.4 (maintenance-7.3) by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/347
---

## v4.3.1 (19/04/2025)
#### Fixed bugs

-  layer control: "label" has no effect [#1373](https://github.com/ldproxy/ldproxy/issues/1373)
-  tile cache is ignored for collection tiles [#1371](https://github.com/ldproxy/ldproxy/issues/1371)
-  feature count adds up on dataset changes [#1369](https://github.com/ldproxy/ldproxy/issues/1369)
-  filter editor not applicable for stored query responses in HTML [#1364](https://github.com/ldproxy/ldproxy/issues/1364)
-  remove outdated assumptions on profiles [#1363](https://github.com/ldproxy/ldproxy/issues/1363)

#### Dependency updates

- Update swagger to v2.2.30 (maintenance-6.3) by @renovate in https://github.com/ldproxy/xtraplatform/pull/222
- Update dropwizard to v3.0.13 (maintenance-6.3) by @renovate in https://github.com/ldproxy/xtraplatform/pull/221
- Update schemacrawler to v16.25.3 (maintenance-7.3) by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/336

---

## v4.3.0 (21/03/2025)

#### Implemented enhancements

- handling of null values in requests with sortBy [#1344](https://github.com/ldproxy/ldproxy/issues/1344)
- support profiles in the Tile Provider Features [#1328](https://github.com/ldproxy/ldproxy/issues/1328)
- periodically analyze collection statistics [#633](https://github.com/ldproxy/ldproxy/issues/633)

#### Improvements

- improve support for ad-hoc compound CRS [#1348](https://github.com/ldproxy/ldproxy/issues/1348)

#### Fixed bugs

- access control: cannot completely deny access for group `public` [#1362](https://github.com/ldproxy/ldproxy/issues/1362)
- raster tiles URL template is wrong for certain style names [#1361](https://github.com/ldproxy/ldproxy/issues/1361)
- WMTS URL template is wrong [#1360](https://github.com/ldproxy/ldproxy/issues/1360)
- building block RESULT_TYPE is enabled by default [#1323](https://github.com/ldproxy/ldproxy/issues/1323)

#### Dependency updates

- Update dependency io.github.classgraph:classgraph to v4.8.179 by @renovate in https://github.com/ldproxy/xtraplatform/pull/168
- Update dependency com.fasterxml.uuid:java-uuid-generator to v5.1.0 by @renovate in https://github.com/ldproxy/xtraplatform/pull/172
- Update dependency org.threeten:threeten-extra to v1.8.0 by @renovate in https://github.com/ldproxy/xtraplatform/pull/175
- Update jjwt to v0.12.6 by @renovate in https://github.com/ldproxy/xtraplatform/pull/177
- Update dependency io.reactivex.rxjava3:rxjava to v3.1.10 (master) by @renovate in https://github.com/ldproxy/xtraplatform/pull/192
- Update dependency io.minio:minio to v8.5.17 (master) by @renovate in https://github.com/ldproxy/xtraplatform/pull/203
- Update dropwizard to v3.0.12 (master) by @renovate in https://github.com/ldproxy/xtraplatform/pull/205
- Update dependency commons-codec:commons-codec to v1.18.0 (master) by @renovate in https://github.com/ldproxy/xtraplatform/pull/202
- Update swagger to v2.2.29 (master) by @renovate in https://github.com/ldproxy/xtraplatform/pull/213
- Update jts to v1.20.0 by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/297
- Update commonmark to v0.24.0 by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/296
- Update dependency com.fasterxml:aalto-xml to v1.3.3 by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/300
- Update dependency com.fasterxml.staxmate:staxmate to v2.4.1 by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/299
- Update dependency com.zaxxer:HikariCP to v6.2.1 by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/304
- Update schemacrawler to v16.25.2 (master) by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/317
- Update dependency org.postgresql:postgresql to v42.7.5 (master) by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/321
- Update dependency com.github.ElectronicChartCentre:java-vector-tile to v1.4.1 (master) by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/323
- Update dependency com.github.jsqlparser:jsqlparser to v5.1 (master) by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/319
- Update dependency org.xerial:sqlite-jdbc to v3.49.1.0 (master) by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/327

---

## v4.2.4 (03/03/2025)

#### Fixed bugs

- services with styles are limited after startup in rare cases [#1353](https://github.com/ldproxy/ldproxy/issues/1353)
- CRUD: transactions are not closed properly for PUT/PATCH [#1352](https://github.com/ldproxy/ldproxy/issues/1352)

---

## v4.2.3 (14/02/2025)

#### Fixed bugs

- `deriveCollectionStyles` is ignored [#1341](https://github.com/ldproxy/ldproxy/issues/1341)

---

## v4.2.2 (08/02/2025)

#### Fixed bugs

- LIMIT is ignored with IN filter [#1334](https://github.com/ldproxy/ldproxy/issues/1334)
- style errors with http client proxy [#1332](https://github.com/ldproxy/ldproxy/issues/1332)
- OIDC provider does not work anymore [#1331](https://github.com/ldproxy/ldproxy/issues/1331)

#### Dependency updates

- Update dependency org.postgresql:postgresql to v42.7.5 by @renovate in https://github.com/ldproxy/xtraplatform-spatial/pull/322
- Update swagger to v2.2.28 by @renovate in https://github.com/ldproxy/xtraplatform/pull/208
- Update dropwizard to v3.0.12 by @renovate in https://github.com/ldproxy/xtraplatform/pull/207
- Update dependency io.minio:minio to v8.5.17 by @renovate in https://github.com/ldproxy/xtraplatform/pull/204

---

## v4.2.1 (19/12/2024)

#### Improvements

- query parameters for DATE/DATETIME queryables always result in an empty set [#1308](https://github.com/ldproxy/ldproxy/issues/1308)

#### Fixed bugs

- CRUD: issue with idle transactions [#1318](https://github.com/ldproxy/ldproxy/issues/1318)

#### Dependency updates

- upgrade dropwizard from 3.0.10 to 3.0.11 [#1317](https://github.com/ldproxy/ldproxy/issues/1317)
- upgrade postgresql from 42.7.3. to 42.7.4 [#1316](https://github.com/ldproxy/ldproxy/issues/1316)
- upgrade minio from 8.5.6 to 8.5.14 [#1315](https://github.com/ldproxy/ldproxy/issues/1315)
- upgrade rxjava from 3.1.8 to 3.1.10 [#1314](https://github.com/ldproxy/ldproxy/issues/1314)
- upgrade swagger from 2.2.21 to 2.2.27 [#1313](https://github.com/ldproxy/ldproxy/issues/1313)

---

## v4.2.0 (13/11/2024)

#### Implemented enhancements

- add option to suppress unused codelists in HTML [#1290](https://github.com/interactive-instruments/ldproxy/issues/1290)
- embedding of referenced features [#1279](https://github.com/interactive-instruments/ldproxy/issues/1279)
- advanced SQL [#1272](https://github.com/interactive-instruments/ldproxy/issues/1272)
- support concat on root level [#1269](https://github.com/interactive-instruments/ldproxy/issues/1269)
- support substitutions from `cfg.yml` [#1267](https://github.com/interactive-instruments/ldproxy/issues/1267)
- Geometry Simplification: upgrade to current draft of Features Part 7 [#1241](https://github.com/interactive-instruments/ldproxy/issues/1241)
- Projections: upgrade to current draft of Features Part 6 [#1240](https://github.com/interactive-instruments/ldproxy/issues/1240)
- add support for codelists in the API [#1238](https://github.com/interactive-instruments/ldproxy/issues/1238)

#### Improvements

- Features HTML: mapPosition 'AUTO' is slow [#1294](https://github.com/interactive-instruments/ldproxy/issues/1294)
- add additional checks on queryables [#1288](https://github.com/interactive-instruments/ldproxy/issues/1288)
- improve vector tile seeding performance for sparse datasets [#1287](https://github.com/interactive-instruments/ldproxy/pull/1287)
- basic joint catalog [#1285](https://github.com/interactive-instruments/ldproxy/issues/1285)
- improve performance when requesting many features [#1284](https://github.com/interactive-instruments/ldproxy/issues/1284)
- additional metadata in the WMTS ServiceProvider [#1266](https://github.com/interactive-instruments/ldproxy/pull/1266)
- Schemas: add remaining conformance class URIs [#1248](https://github.com/interactive-instruments/ldproxy/issues/1248)
- Text Search: upgrade to current draft of Features Part 9 [#1243](https://github.com/interactive-instruments/ldproxy/issues/1243)
- Sorting: upgrade to the current draft of Features Parts 5 and 8 [#1242](https://github.com/interactive-instruments/ldproxy/issues/1242)
- support for hitsOnly [#706](https://github.com/interactive-instruments/ldproxy/issues/706)

#### Fixed bugs

- CRUD: feature still exists after DELETE [#1293](https://github.com/interactive-instruments/ldproxy/issues/1293)
- fix temporal extent on landing page [#1292](https://github.com/interactive-instruments/ldproxy/pull/1292)
- pagination makes the added CQL2 filter invalid [#1278](https://github.com/interactive-instruments/ldproxy/issues/1278)
- fix query parameter applicability [#1275](https://github.com/interactive-instruments/ldproxy/pull/1275)
- Dashboard: use of localhost:7081 [#1265](https://github.com/interactive-instruments/ldproxy/issues/1265)
- maintain CRS dimension in cached spatial extents [#1263](https://github.com/interactive-instruments/ldproxy/pull/1263)
- Filter Editor: fields are not in alphabetic order [#1262](https://github.com/interactive-instruments/ldproxy/issues/1262)
- Geometry Simplification: incorrect derivation of the Douglas Peucker parameter [#1261](https://github.com/interactive-instruments/ldproxy/issues/1261)
- fix 'labelTemplate' option in the SQL feature provider [#1259](https://github.com/interactive-instruments/ldproxy/issues/1259)
- fix OpenAPI / schema issues [#1249](https://github.com/interactive-instruments/ldproxy/issues/1249)

#### Dependency updates

- upgrade dropwizard from 3.0.7 to 3.0.10 [#1296](https://github.com/interactive-instruments/ldproxy/issues/1296)

---

## v4.1.0 (05/08/2024)

#### Implemented enhancements

- Tiles: support raster tile generation with xtratiler [#1251](https://github.com/interactive-instruments/ldproxy/issues/1251)
- add Oracle Feature Provider [#1232](https://github.com/interactive-instruments/ldproxy/issues/1232)
- Styles: add endpoint for a legend [#1226](https://github.com/interactive-instruments/ldproxy/issues/1226)
- MapLibre styles: add bounds property from the data [#1223](https://github.com/interactive-instruments/ldproxy/issues/1223)

#### Improvements

- enable queryables by default [#1236](https://github.com/interactive-instruments/ldproxy/issues/1236)

#### Fixed bugs

- Features: always return 404 for features that do not exist [#1234](https://github.com/interactive-instruments/ldproxy/issues/1234)

---

## v4.0.0 (14/05/2024)

#### Breaking changes

- change API catalog path from `/rest/services` to `/` [#1190](https://github.com/interactive-instruments/ldproxy/issues/1190)
- configurable minimum maturity and maintenance levels [#1149](https://github.com/interactive-instruments/ldproxy/issues/1149)
- GeoJSON: remove "crs" member [#1124](https://github.com/interactive-instruments/ldproxy/issues/1124)
- remove the manager [#1116](https://github.com/interactive-instruments/ldproxy/issues/1116)
- remove support for custom style metadata [#1115](https://github.com/interactive-instruments/ldproxy/issues/1115)
- remove deprecated store layout [#1114](https://github.com/interactive-instruments/ldproxy/issues/1114)
- remove all deprecated options [#1113](https://github.com/interactive-instruments/ldproxy/issues/1113)

#### Implemented enhancements

- document maximumPageSize in OpenAPI document [#1219](https://github.com/interactive-instruments/ldproxy/issues/1219)
- add AdV TileMatrixSet for ETRS89/UTM33N [#1216](https://github.com/interactive-instruments/ldproxy/issues/1216)
- GML: add option to include gml:id on geometries [#1152](https://github.com/interactive-instruments/ldproxy/issues/1152)
- add support for publishing feature changes via a MQTT broker (PubSub) [#1143](https://github.com/interactive-instruments/ldproxy/issues/1143)
- cloud native [#884](https://github.com/interactive-instruments/ldproxy/issues/884)
- add operations dashboard [#882](https://github.com/interactive-instruments/ldproxy/issues/882)
- add health checks for external dependencies [#881](https://github.com/interactive-instruments/ldproxy/issues/881)

#### Improvements

- improve handling of `null` values [#1180](https://github.com/interactive-instruments/ldproxy/issues/1180)
- Features HTML: add popup with the feature ID on custom styles [#1153](https://github.com/interactive-instruments/ldproxy/issues/1153)
- support reloading of values [#1117](https://github.com/interactive-instruments/ldproxy/issues/1117)
- make entity startup async and event-driven [#880](https://github.com/interactive-instruments/ldproxy/issues/880)
- optimize startup performance [#814](https://github.com/interactive-instruments/ldproxy/issues/814)

#### Fixed bugs

- parameter 'intersects': allow primary geometry property names that are CQL2 keywords [#1212](https://github.com/interactive-instruments/ldproxy/issues/1212)

#### Dependency updates

- upgrade SpatiaLite from 5.0.1 to 5.1.0 [#1188](https://github.com/interactive-instruments/ldproxy/issues/1188)
- upgrade PROJ from 9.3.0 to 9.3.1 [#1187](https://github.com/interactive-instruments/ldproxy/issues/1187)
- upgrade postgresql driver from 42.5.1 to 42.7.3 [#1186](https://github.com/interactive-instruments/ldproxy/issues/1186)
- upgrade sqlite-jdbc from 3.43.2.2 to 3.45.2.0 [#1185](https://github.com/interactive-instruments/ldproxy/issues/1185)
- upgrade swagger from 2.2.8 to 2.2.21 [#1184](https://github.com/interactive-instruments/ldproxy/issues/1184)
- upgrade dropwizard from 3.0.4 to 3.0.7 [#1183](https://github.com/interactive-instruments/ldproxy/issues/1183)

---

## v3.6.4 (22/04/2024)

#### Improvements

- support non-unique sort keys [#1211](https://github.com/interactive-instruments/ldproxy/issues/1211)

#### Fixed bugs

- Tile set metadata: feature schema is flattened twice [#1208](https://github.com/interactive-instruments/ldproxy/issues/1208)
- Projections: properties in objects are now ignored [#1207](https://github.com/interactive-instruments/ldproxy/issues/1207)
- Text Search: building block cannot be enabled [#1202](https://github.com/interactive-instruments/ldproxy/issues/1202)
- parameter `f` does not work, if a format is disabled in the API and only enabled for a collection [#1198](https://github.com/interactive-instruments/ldproxy/issues/1198)
- legend icon for `line` does not match style [#1196](https://github.com/interactive-instruments/ldproxy/issues/1196)
- title and description not taking effect for geometry properties [#1195](https://github.com/interactive-instruments/ldproxy/issues/1195)
- issue with SQL query generation, incorrect mapping of filters [#1193](https://github.com/interactive-instruments/ldproxy/issues/1193)

---

## v3.6.3 (11/03/2024)

#### Fixed bugs

- Tiles: various seeding issues [#1177](https://github.com/interactive-instruments/ldproxy/issues/1177)
- CRUD: inserting (Multi)Polygons may fail [#1176](https://github.com/interactive-instruments/ldproxy/issues/1176)
- using additional store source as tile cache may fail [#1175](https://github.com/interactive-instruments/ldproxy/issues/1175)
- CRUD: inserting geometries with schema type `ANY` fails [#1167](https://github.com/interactive-instruments/ldproxy/issues/1167)
- legend icon for `fill-pattern` does not work [#1165](https://github.com/interactive-instruments/ldproxy/issues/1165)

---

## v3.6.2 (09/02/2024)

#### Fixed bugs

- CRUD: PUT/PATCH hangs after multiple requests [#1164](https://github.com/interactive-instruments/ldproxy/issues/1164)
- avoid unnecessary generation of endpoint definitions [#1161](https://github.com/interactive-instruments/ldproxy/issues/1161)
- rename transformation does not support objects [#1160](https://github.com/interactive-instruments/ldproxy/issues/1160)
- bounding box returning 502 error for large polygon datasets [#1157](https://github.com/interactive-instruments/ldproxy/issues/1157)
- tiles: various seeding issues [#1155](https://github.com/interactive-instruments/ldproxy/issues/1155)
- concat/coalesce: additional cases do not work as expected [#1154](https://github.com/interactive-instruments/ldproxy/issues/1154)
- datetime queries fails [#1099](https://github.com/interactive-instruments/ldproxy/issues/1099)

---

## v3.6.1 (12/01/2024)

#### Improvements

- PostGIS: support geometry columns with curves [#1119](https://github.com/interactive-instruments/ldproxy/issues/1119)

#### Fixed bugs

- CRUD operations ignore feature content [#1148](https://github.com/interactive-instruments/ldproxy/issues/1148)
- OpenId Connect callback might not work behind reverse proxy [#1147](https://github.com/interactive-instruments/ldproxy/issues/1147)
- auto mode does not generate any types [#1146](https://github.com/interactive-instruments/ldproxy/issues/1146)
- Projections: feature references are ignored [#1144](https://github.com/interactive-instruments/ldproxy/issues/1144)
- feature reference included on null value [#1139](https://github.com/interactive-instruments/ldproxy/issues/1139)
- XACML: obligations are ignored [#1136](https://github.com/interactive-instruments/ldproxy/issues/1136)
- Tiles: Issues in the edge case that tiles are only enabled for selected collections [#1134](https://github.com/interactive-instruments/ldproxy/issues/1134)
- HTML: Incorrect paging links, if query parameters use non-ASCII chars [#1120](https://github.com/interactive-instruments/ldproxy/issues/1120)
- significant increase in memory consumption after reloading configs via tasks/reload-entities [#1088](https://github.com/interactive-instruments/ldproxy/issues/1088)

---

## v3.6.0 (08/12/2023)

> [!IMPORTANT]
> This is definitely the last feature release for `v3.x`. The upcoming major release `v4.0` will bring some breaking changes:
>
> - All configurations options marked as deprecated will be removed (#1113).
> - The current data directory layout is deprecated and will no longer be supported. It is superseded by the new [store](https://docs.ldproxy.net/application/20-configuration/10-store-new.html) (#1114).
> - The manager is deprecated and will be removed (#1116).
> - Custom style metadata is deprecated and will be removed (#1115).
>
> To prepare your configurations for the upcoming changes, check out the [upgrade documentation](https://docs.ldproxy.net/application/40-upgrades.html#configuration).

#### Implemented enhancements

- support re-sorting of json column properties [#1089](https://github.com/interactive-instruments/ldproxy/issues/1089)
- support queryables/sortables that are not returnables [#1084](https://github.com/interactive-instruments/ldproxy/issues/1084)
- support title in feature reference links [#977](https://github.com/interactive-instruments/ldproxy/issues/977)
- schema enhancements [#974](https://github.com/interactive-instruments/ldproxy/issues/974)
- support s3 store sources [#878](https://github.com/interactive-instruments/ldproxy/issues/878)

#### Improvements

- upgrade Schema to OGC API Features Part 5 [#1092](https://github.com/interactive-instruments/ldproxy/issues/1092)
- CRUD cannot be supported with GPKG providers [#1079](https://github.com/interactive-instruments/ldproxy/issues/1079)
- improve storage strategies [#1077](https://github.com/interactive-instruments/ldproxy/issues/1077)
- upgrade JSON-FG to version 0.2 [#1065](https://github.com/interactive-instruments/ldproxy/issues/1065)
- collections without a tileset in the tile provider (part 2) [#1005](https://github.com/interactive-instruments/ldproxy/issues/1005)

#### Fixed bugs

- typo in API maturity statement in OpenAPI document [#1097](https://github.com/interactive-instruments/ldproxy/issues/1097)
- coalesce and arrays [#1076](https://github.com/interactive-instruments/ldproxy/issues/1076)
- DEBUG log messages despite logging.level set to INFO [#1075](https://github.com/interactive-instruments/ldproxy/issues/1075)
- incorrect handling of object array properties [#1071](https://github.com/interactive-instruments/ldproxy/issues/1071)
- GeoJSON: requesting profiles rel-as-key/uri throws an exception [#1069](https://github.com/interactive-instruments/ldproxy/issues/1069)
- java.lang.NoClassDefFoundError: org/jsoup/Jsoup [#1068](https://github.com/interactive-instruments/ldproxy/issues/1068)

#### Dependency updates

- upgrade sqlite-jdbc from 3.40.0.0 to 3.41.2.2 [#1111](https://github.com/interactive-instruments/ldproxy/issues/1111)
- upgrade PROJ from 9.1.0 to 9.3.0 [#1086](https://github.com/interactive-instruments/ldproxy/issues/1086)
- upgrade dropwizard from 3.0.1 to 3.0.4 [#1074](https://github.com/interactive-instruments/ldproxy/issues/1074)

---

## v3.5.0 (05/10/2023)

> [!IMPORTANT]
> This is likely the last feature release for `v3.x`. The upcoming major release `v4.0` will bring some breaking changes:
>
> - All configurations options marked as deprecated will be removed.
> - The current data directory layout is deprecated and will no longer be supported. It is superseded by the new [store concept](https://docs.ldproxy.net/application/41-store-new.html).
> - The manager is deprecated and will be removed. There will be a replacement with a focus on the automatic creation of configurations that is currently part of the manager, but other features might be discontinued.
>
> To prepare your configurations for the upcoming changes, check out the [migration documentation](https://docs.ldproxy.net/migration/).

#### Implemented enhancements

- support queryables/sortables in JSON columns [#1050](https://github.com/interactive-instruments/ldproxy/issues/1050)
- introduce GraphQL feature provider [#1037](https://github.com/interactive-instruments/ldproxy/issues/1037)
- add support for terrain im MapLibre styles [#1023](https://github.com/interactive-instruments/ldproxy/issues/1023)
- improve layer control in webmap [#1015](https://github.com/interactive-instruments/ldproxy/issues/1015)
- Schemas: use encoding-agnostic schema instead of describing the GeoJSON representation [#973](https://github.com/interactive-instruments/ldproxy/issues/973)
- controlling the encoding of feature relationships [#972](https://github.com/interactive-instruments/ldproxy/issues/972)
- Feature Schema: support representations that better match the application schema [#971](https://github.com/interactive-instruments/ldproxy/issues/971)
- Feature Schema: data type for references to features [#970](https://github.com/interactive-instruments/ldproxy/issues/970)
- add audience claim support [#925](https://github.com/interactive-instruments/ldproxy/issues/925)
- add attribute based access control [#722](https://github.com/interactive-instruments/ldproxy/issues/722)
- add auth flow integration [#721](https://github.com/interactive-instruments/ldproxy/issues/721)
- add fine-grained role based access control [#720](https://github.com/interactive-instruments/ldproxy/issues/720)
- enhanced access control [#717](https://github.com/interactive-instruments/ldproxy/issues/717)

#### Improvements

- update OpenAPI definition to state maturity of API components [#1056](https://github.com/interactive-instruments/ldproxy/issues/1056)
- JSON-FG: use the objectType in the provider schema as the default feature type [#1029](https://github.com/interactive-instruments/ldproxy/issues/1029)
- improve html customization [#1003](https://github.com/interactive-instruments/ldproxy/issues/1003)

#### Fixed bugs

- support queryables in nested arrays [#1049](https://github.com/interactive-instruments/ldproxy/issues/1049)
- CQL2-JSON: error when parsing geometries [#1041](https://github.com/interactive-instruments/ldproxy/issues/1041)

#### Dependency updates

- upgrade MapLibre from 2.1 to 3.2 [#980](https://github.com/interactive-instruments/ldproxy/issues/980)
- upgrade dropwizard from 2.1.6 to 3.0.1 [#789](https://github.com/interactive-instruments/ldproxy/issues/789)

---

## v3.4.2 (08/08/2023)

#### Fixed bugs

- fix feature mutation operations [#1027](https://github.com/interactive-instruments/ldproxy/issues/1027)
- Collections without a tileset in the tile provider (part 1) [#1011](https://github.com/interactive-instruments/ldproxy/issues/1011)
- JSON-FG not updated for the Search module [#1009](https://github.com/interactive-instruments/ldproxy/issues/1009)
- Incorrect conversion of CQL2 to SQL [#1007](https://github.com/interactive-instruments/ldproxy/issues/1007)

---

## v3.4.1 (21/06/2023)

#### Improvements

- improve stability during startup [#985](https://github.com/interactive-instruments/ldproxy/issues/985)

#### Fixed bugs

- 3D Tiles seeding fails with 'too many open files' [#997](https://github.com/interactive-instruments/ldproxy/issues/997)
- accessing a non-existent feature does not return a 404 [#996](https://github.com/interactive-instruments/ldproxy/issues/996)
- fix CRUD issues [#988](https://github.com/interactive-instruments/ldproxy/issues/988)
- memory leak when seeding a MBTiles cache [#968](https://github.com/interactive-instruments/ldproxy/issues/968)

#### Dependency updates

- upgrade sqlite driver from 3.40.0.0 to 3.41.2.2 [#1002](https://github.com/interactive-instruments/ldproxy/issues/1002)

---

## v3.4.0 (05/05/2023)

#### Implemented enhancements

- add option to suppress empty collections in the HTML page for the Feature Collections overview [#945](https://github.com/interactive-instruments/ldproxy/issues/945)
- 3D Tiles: add option to include building outlines [#939](https://github.com/interactive-instruments/ldproxy/issues/939)
- option to suppress the global CRS list [#937](https://github.com/interactive-instruments/ldproxy/issues/937)
- support allOf in provider schema [#931](https://github.com/interactive-instruments/ldproxy/issues/931)
- styling of 3D Tiles should be configurable [#921](https://github.com/interactive-instruments/ldproxy/issues/921)
- support role 'secondary geometry' and querying polyhedron geometries [#915](https://github.com/interactive-instruments/ldproxy/issues/915)
- JSON Schema as feature schema [#908](https://github.com/interactive-instruments/ldproxy/issues/908)
- support JSON values in SQL databases [#907](https://github.com/interactive-instruments/ldproxy/issues/907)
- Search: support equivalent to 'filter-crs' parameter [#905](https://github.com/interactive-instruments/ldproxy/issues/905)
- property tooltips with descriptions [#897](https://github.com/interactive-instruments/ldproxy/issues/897)
- make path separator in queryables/sortables configurable [#871](https://github.com/interactive-instruments/ldproxy/issues/871)
- add Search building block [#755](https://github.com/interactive-instruments/ldproxy/issues/755)
- support 3D Tiles [#692](https://github.com/interactive-instruments/ldproxy/issues/692)
- support GPKG in the Manager [#504](https://github.com/interactive-instruments/ldproxy/issues/504)

#### Improvements

- upgrade CesiumJS to 1.105 [#941](https://github.com/interactive-instruments/ldproxy/issues/941)
- publish software bill of materials [#909](https://github.com/interactive-instruments/ldproxy/issues/909)
- improve HTML filter editor [#899](https://github.com/interactive-instruments/ldproxy/issues/899)
- q: comparison should be case-insensitive [#872](https://github.com/interactive-instruments/ldproxy/issues/872)
- unstable order of links in collection schema [#639](https://github.com/interactive-instruments/ldproxy/issues/639)
- make Cesium implementation more robust [#545](https://github.com/interactive-instruments/ldproxy/issues/545)

#### Fixed bugs

- GPKG: Incorrect CRS detection in auto mode [#959](https://github.com/interactive-instruments/ldproxy/issues/959)
- Sorting: Invalid features when sorting using a nullable attribute [#952](https://github.com/interactive-instruments/ldproxy/issues/952)
- glTF: A building without a solid geometry throws an exception [#951](https://github.com/interactive-instruments/ldproxy/issues/951)
- fetching style metadata can lead to server errors [#659](https://github.com/interactive-instruments/ldproxy/issues/659)

#### Dependency updates

- upgrade dropwizard from 2.0.34 to 2.1.6 [#911](https://github.com/interactive-instruments/ldproxy/issues/911)
- upgrade swagger from 2.1.13 to 2.2.8 [#790](https://github.com/interactive-instruments/ldproxy/issues/790)

---

## v3.3.6 (14/04/2023)

#### Fixed bugs

- properties are not always sorted according to provider schema [#949](https://github.com/interactive-instruments/ldproxy/issues/949)

---

## v3.3.5 (13/03/2023)

#### Fixed bugs

- file log misses first two lines [#934](https://github.com/interactive-instruments/ldproxy/issues/934)
- incorrect detection of time elements in dateFormat transformations [#920](https://github.com/interactive-instruments/ldproxy/issues/920)

---

## v3.3.4 (14/02/2023)

#### Fixed bugs

- tile seeding fails with 'too many open files' [#902](https://github.com/interactive-instruments/ldproxy/issues/902)

---

## v3.3.3 (09/02/2023)

#### Improvements

- support XACML JSON 1.0 [#893](https://github.com/interactive-instruments/ldproxy/issues/893)
- switch docker base image to temurin [#891](https://github.com/interactive-instruments/ldproxy/issues/891)

#### Fixed bugs

- auto mode for WFS providers does not work for complex schemas [#895](https://github.com/interactive-instruments/ldproxy/issues/895)
- sortby does not work with GPKG provider [#894](https://github.com/interactive-instruments/ldproxy/issues/894)
- error message content in HTML is not escaped [#888](https://github.com/interactive-instruments/ldproxy/issues/888)
- XML content handling errors [#886](https://github.com/interactive-instruments/ldproxy/issues/886)
- Collections and Collection resources are always provided as XML [#885](https://github.com/interactive-instruments/ldproxy/issues/885)
- missing collection extents [#874](https://github.com/interactive-instruments/ldproxy/issues/874)

---

## v3.3.2 (13/01/2023)

#### Fixed bugs

- additionalLocations should not be written to [#868](https://github.com/interactive-instruments/ldproxy/issues/868)
- GML: use of custom GML schemas breaks schemaLocation [#864](https://github.com/interactive-instruments/ldproxy/issues/864)
- GeoPackage: t_intersects() fails for intervals [#863](https://github.com/interactive-instruments/ldproxy/issues/863)
- only seed layers with features [#862](https://github.com/interactive-instruments/ldproxy/issues/862)
- unsorted fields dropdown in filter editor [#848](https://github.com/interactive-instruments/ldproxy/issues/848)

---

## v3.3.1 (19/12/2022)

#### Fixed bugs

- tile provider cache levels are ignored on deserialization [#850](https://github.com/interactive-instruments/ldproxy/issues/850)

---

## v3.3.0 (16/12/2022)

#### Implemented enhancements

- add support for PATCH [#839](https://github.com/interactive-instruments/ldproxy/issues/839)
- add support for CSV output [#838](https://github.com/interactive-instruments/ldproxy/issues/838)
- add unit to the JSON Schema of a feature property [#781](https://github.com/interactive-instruments/ldproxy/issues/781)
- introduce entity groups [#773](https://github.com/interactive-instruments/ldproxy/issues/773)
- support sql schema prefixes [#772](https://github.com/interactive-instruments/ldproxy/issues/772)
- support immutable tile caches [#735](https://github.com/interactive-instruments/ldproxy/issues/735)
- add auto-setup for db trigger [#734](https://github.com/interactive-instruments/ldproxy/issues/734)
- add dataset change listener [#733](https://github.com/interactive-instruments/ldproxy/issues/733)
- parallel db connection pools [#732](https://github.com/interactive-instruments/ldproxy/issues/732)
- add access control for GET operations [#718](https://github.com/interactive-instruments/ldproxy/issues/718)
- GML support for SQL feature providers [#681](https://github.com/interactive-instruments/ldproxy/issues/681)
- add support for CityJSON [#667](https://github.com/interactive-instruments/ldproxy/issues/667)
- support CQL2 JSON [#658](https://github.com/interactive-instruments/ldproxy/issues/658)
- support for feature changes [#500](https://github.com/interactive-instruments/ldproxy/issues/500)
- support for conditional requests and optimistic locking [#404](https://github.com/interactive-instruments/ldproxy/issues/404)
- add number of features on dataset pages [#30](https://github.com/interactive-instruments/ldproxy/issues/30)

#### Improvements

- align tiles building block with spec v1.0.0 [#785](https://github.com/interactive-instruments/ldproxy/issues/785)
- GML: add support for local bare name links [#752](https://github.com/interactive-instruments/ldproxy/issues/752)
- support JSON in query parameters [#751](https://github.com/interactive-instruments/ldproxy/issues/751)
- add var-base attribute to link templates [#750](https://github.com/interactive-instruments/ldproxy/issues/750)
- improve api request logging [#737](https://github.com/interactive-instruments/ldproxy/issues/737)
- align JSON-FG with draft v0.1 [#710](https://github.com/interactive-instruments/ldproxy/issues/710)
- align CRUD with latest draft [#703](https://github.com/interactive-instruments/ldproxy/issues/703)
- support docker platform linux/arm64 [#693](https://github.com/interactive-instruments/ldproxy/issues/693)
- support for 3D bounding boxes [#655](https://github.com/interactive-instruments/ldproxy/issues/655)
- http header Content-Disposition for queryables changed to upper case [#638](https://github.com/interactive-instruments/ldproxy/issues/638)
- improve exception handling/routing [#569](https://github.com/interactive-instruments/ldproxy/issues/569)

#### Fixed bugs

- issues with MBTiles tile providers [#779](https://github.com/interactive-instruments/ldproxy/issues/779)
- configuring TILES in overrides [#775](https://github.com/interactive-instruments/ldproxy/issues/775)
- support both WKT MULTIPOINT encodings [#747](https://github.com/interactive-instruments/ldproxy/issues/747)
- paging with filter doesn't work when the filter contains the letters ÆØÅ [#728](https://github.com/interactive-instruments/ldproxy/issues/728)
- transformations on geometry properties are ignored [#719](https://github.com/interactive-instruments/ldproxy/issues/719)
- WFS: interior rings in polygons lead to bad request with Java RuntimeException [#716](https://github.com/interactive-instruments/ldproxy/issues/716)
- filters with degenerate envelopes return no features [#709](https://github.com/interactive-instruments/ldproxy/issues/709)
- GeoJSON: 'properties' is required, but missing when empty [#701](https://github.com/interactive-instruments/ldproxy/issues/701)
- WFS: fetching a single feature results in an exception [#698](https://github.com/interactive-instruments/ldproxy/issues/698)
- exceptions are not routed via the ldproxy exception handler [#697](https://github.com/interactive-instruments/ldproxy/issues/697)
- manager password change not working [#687](https://github.com/interactive-instruments/ldproxy/issues/687)
- tooltip labels for start/stop button are backwards [#686](https://github.com/interactive-instruments/ldproxy/issues/686)
- timeZone for logging has no effect [#685](https://github.com/interactive-instruments/ldproxy/issues/685)
- value transformations do not properly handle null values [#666](https://github.com/interactive-instruments/ldproxy/issues/666)
- bbox requests with coordinates outside the native CRS domain return 400 [#661](https://github.com/interactive-instruments/ldproxy/issues/661)
- OpenAPI document invalid [#660](https://github.com/interactive-instruments/ldproxy/issues/660)
- line breaks in stringFormat markdown do not work [#544](https://github.com/interactive-instruments/ldproxy/issues/544)

#### Dependency updates

- upgrade jts, flatgeobuf, java-vector-tile and json-schema-validator [#799](https://github.com/interactive-instruments/ldproxy/issues/799)
- upgrade sqlite driver from 3.36.0.3 to 3.40.0.0 [#793](https://github.com/interactive-instruments/ldproxy/issues/793)
- upgrade postgresql driver from 42.3.3 to 42.5.1 [#792](https://github.com/interactive-instruments/ldproxy/issues/792)
- upgrade dropwizard from 2.0.28 to 2.0.34 [#788](https://github.com/interactive-instruments/ldproxy/issues/788)
- upgrade PROJ from 8.2.0 to 9.1.0 [#654](https://github.com/interactive-instruments/ldproxy/issues/654)

---

## v3.2.4 (21/06/2022)

#### Fixed bugs

- paging error in HTML (f=html) when using a filter with a numeric character string [#634](https://github.com/interactive-instruments/ldproxy/issues/634)
- Tiles: NPE thrown if no spatial queryable is configured [#674](https://github.com/interactive-instruments/ldproxy/issues/674)

---

## v3.2.3 (04/05/2022)

#### Fixed bugs

- unable to disable the manager [#652](https://github.com/interactive-instruments/ldproxy/issues/652)

---

## v3.2.2 (25/04/2022)

#### Fixed bugs

- ldproxy-cfg uses wrong slf4j import [#648](https://github.com/interactive-instruments/ldproxy/issues/648)

---

## v3.2.1 (16/03/2022)

#### Fixed bugs

- unexpected postgresql error "Connection reset" [#622](https://github.com/interactive-instruments/ldproxy/issues/622)

---

## v3.2.0 (15/03/2022)

#### Implemented enhancements

- support OGC API Routes [#501](https://github.com/interactive-instruments/ldproxy/issues/501)
- use PROJ for CRS transformations instead of Geotools [#439](https://github.com/interactive-instruments/ldproxy/issues/439)
- update the CQL implementation [#432](https://github.com/interactive-instruments/ldproxy/issues/432)
- add Sortables endpoint [#388](https://github.com/interactive-instruments/ldproxy/issues/388)

#### Improvements

- improve bbox in tile queries [#594](https://github.com/interactive-instruments/ldproxy/issues/594)
- replace OSGi/iPOJO with JPMS/Dagger [#577](https://github.com/interactive-instruments/ldproxy/issues/577)
- improve exception handling/routing [#569](https://github.com/interactive-instruments/ldproxy/issues/569)
- different coordinate precision for each axis [#402](https://github.com/interactive-instruments/ldproxy/issues/402)
- support NTv2 coordinate conversions [#398](https://github.com/interactive-instruments/ldproxy/issues/398)
- add optional strict config parsing [#261](https://github.com/interactive-instruments/ldproxy/issues/261)

#### Fixed bugs

- basemap duplicated in the maplibre clients in html format [#588](https://github.com/interactive-instruments/ldproxy/issues/588)
- API without feature provider starts successfully [#585](https://github.com/interactive-instruments/ldproxy/issues/585)
- 500 response for tile set resources of a collection [#575](https://github.com/interactive-instruments/ldproxy/issues/575)
- 500 response to a filter "string > 0" [#538](https://github.com/interactive-instruments/ldproxy/issues/538)

#### Dependency updates

- update sqlite driver to 3.36.0.3 [#618](https://github.com/interactive-instruments/ldproxy/issues/618)
- update postgresql driver to 42.3.3 [#617](https://github.com/interactive-instruments/ldproxy/issues/617)
- update dropwizard to 2.0.38 [#616](https://github.com/interactive-instruments/ldproxy/issues/616)

---

## v3.1.0 (10/12/2021)

#### Implemented enhancements

- query parameter "intersects" on "items" [#541](https://github.com/interactive-instruments/ldproxy/issues/541)
- support POST on "items" [#540](https://github.com/interactive-instruments/ldproxy/issues/540)
- add option to disable ST_ForcePolygonCCW() wrapper [#506](https://github.com/interactive-instruments/ldproxy/issues/506)
- add tile matrix sets for ETRS89/UTM32 [#505](https://github.com/interactive-instruments/ldproxy/issues/505)
- support self joins in the SQL feature provider [#503](https://github.com/interactive-instruments/ldproxy/issues/503)
- add support for JSON-FG [#499](https://github.com/interactive-instruments/ldproxy/issues/499)
- support for Maps (based on Vector Tiles and Styles) [#498](https://github.com/interactive-instruments/ldproxy/issues/498)
- DB connection pool per server and user [#497](https://github.com/interactive-instruments/ldproxy/issues/497)
- consolidate use of mapping libraries, use default style for all maps [#496](https://github.com/interactive-instruments/ldproxy/issues/496)
- support Cesium JS as map client in HTML feature view [#494](https://github.com/interactive-instruments/ldproxy/issues/494)
- support "now" as a temporal value in datetime/filter [#481](https://github.com/interactive-instruments/ldproxy/issues/481)
- support caching headers / conditional GET requests [#475](https://github.com/interactive-instruments/ldproxy/issues/475)
- add option to disable the tile cache [#474](https://github.com/interactive-instruments/ldproxy/issues/474)
- Tiles: add support for other tile formats [#471](https://github.com/interactive-instruments/ldproxy/issues/471)
- add admin task to purge files from a tile cache [#469](https://github.com/interactive-instruments/ldproxy/issues/469)
- support mbtiles as an additional option for the tile cache [#467](https://github.com/interactive-instruments/ldproxy/issues/467)
- support GeoPackage and SQLite/SpatiaLite [#444](https://github.com/interactive-instruments/ldproxy/issues/444)
- align Styles implementation with latest draft [#440](https://github.com/interactive-instruments/ldproxy/issues/440)
- support for CQL array predicates [#431](https://github.com/interactive-instruments/ldproxy/issues/431)
- generalize tiles to support other providers [#193](https://github.com/interactive-instruments/ldproxy/issues/193)

#### Improvements

- improve OpenAPI documentation of Part 3 filter parameters [#535](https://github.com/interactive-instruments/ldproxy/issues/535)
- add content-disposition headers [#513](https://github.com/interactive-instruments/ldproxy/issues/513)
- avoid external resources in HTML [#495](https://github.com/interactive-instruments/ldproxy/issues/495)
- support non-unique secondary sort keys [#488](https://github.com/interactive-instruments/ldproxy/issues/488)
- support date/datetime values as sort keys and in CQL comparison predicates [#480](https://github.com/interactive-instruments/ldproxy/issues/480)
- timestamps must conform to RFC 3339 [#472](https://github.com/interactive-instruments/ldproxy/issues/472)
- broken HTTP header = silent failure [#463](https://github.com/interactive-instruments/ldproxy/issues/463)
- align Tiles with the latest draft [#459](https://github.com/interactive-instruments/ldproxy/issues/459)
- WFS improvements and bugfixes [#457](https://github.com/interactive-instruments/ldproxy/issues/457)
- HTML: reactivate image URL handling [#455](https://github.com/interactive-instruments/ldproxy/issues/455)
- support envelopes that span the anti-meridian [#447](https://github.com/interactive-instruments/ldproxy/issues/447)
- HTML bbox filter editor improvements [#403](https://github.com/interactive-instruments/ldproxy/issues/403)
- Schema: distinguish Date and DateTime properties [#335](https://github.com/interactive-instruments/ldproxy/issues/335)
- queryables and datetime/bbox [#323](https://github.com/interactive-instruments/ldproxy/issues/323)
- optimize cache for empty tiles [#302](https://github.com/interactive-instruments/ldproxy/issues/302)
- add options for tile cache seeding [#278](https://github.com/interactive-instruments/ldproxy/issues/278)

#### Fixed bugs

- set correct default CRS for 'crs', 'bbox-crs' and 'filter-crs' [#542](https://github.com/interactive-instruments/ldproxy/issues/542)
- various minor issues identified during testing [#539](https://github.com/interactive-instruments/ldproxy/issues/539)
- precision is not considered, if no other coordinate transformation is needed [#489](https://github.com/interactive-instruments/ldproxy/issues/489)
- HTML exceptions includes fail [#484](https://github.com/interactive-instruments/ldproxy/issues/484)
- consider a filter on a provider type in the bbox computation [#465](https://github.com/interactive-instruments/ldproxy/issues/465)
- feature collections cannot be disabled [#452](https://github.com/interactive-instruments/ldproxy/issues/452)

#### Dependency updates

- upgrade dropwizard from 1.3 to 2.0 [#427](https://github.com/interactive-instruments/ldproxy/issues/427)

---

## v3.1.0-beta.1 (28/10/2021)

---

## v3.0.0 (07/05/2021)

#### Implemented enhancements

- support full text search via q parameter [#420](https://github.com/interactive-instruments/ldproxy/issues/420)
- reintroduce manager web app for easy configuration [#419](https://github.com/interactive-instruments/ldproxy/issues/419)
- enhance HTML and schema.org representation [#405](https://github.com/interactive-instruments/ldproxy/issues/405)
- update Filtering/CQL to Part 3, 1.0.0-draft.2 [#395](https://github.com/interactive-instruments/ldproxy/issues/395)
- support sortby parameter [#386](https://github.com/interactive-instruments/ldproxy/issues/386)
- add support for OGC API Records [#369](https://github.com/interactive-instruments/ldproxy/issues/369)
- add support for JSON Schema draft-07 [#365](https://github.com/interactive-instruments/ldproxy/issues/365)
- support auto-reload of entity configurations [#267](https://github.com/interactive-instruments/ldproxy/issues/267)
- support GeoPackage and SQLite/SpatiaLite [#444](https://github.com/interactive-instruments/ldproxy/issues/444)

#### Improvements

- temporal filter improvements [#409](https://github.com/interactive-instruments/ldproxy/issues/409)
- support option to reduce the number of decimal places [#399](https://github.com/interactive-instruments/ldproxy/issues/399)
- accept limit values greater than the maximum value [#396](https://github.com/interactive-instruments/ldproxy/issues/396)
- suppress selected properties in OgcApiCollection, if there are no spatial/temporal queryables [#372](https://github.com/interactive-instruments/ldproxy/issues/372)
- make property references more tolerant/robust [#356](https://github.com/interactive-instruments/ldproxy/issues/356)
- improve sql logging [#270](https://github.com/interactive-instruments/ldproxy/issues/270)
- add admin task to change log level [#268](https://github.com/interactive-instruments/ldproxy/issues/268)
- add admin task to reload entity configuration [#266](https://github.com/interactive-instruments/ldproxy/issues/266)
- advanced database connection configuration [#264](https://github.com/interactive-instruments/ldproxy/issues/264)
- add service startup validation [#263](https://github.com/interactive-instruments/ldproxy/issues/263)
- add context information in log messages from the database (PostgreSQL) [#211](https://github.com/interactive-instruments/ldproxy/issues/211)

#### Fixed bugs

- tile seeding fails if some type has no geometry [#429](https://github.com/interactive-instruments/ldproxy/issues/429)
- connectionInfo configuration is not merged [#418](https://github.com/interactive-instruments/ldproxy/issues/418)
- HTML layout COMPLEX_OBJECTS is incompatible with WFS providers [#414](https://github.com/interactive-instruments/ldproxy/issues/414)
- OpenAPI 3.0: info.license.name is required [#393](https://github.com/interactive-instruments/ldproxy/issues/393)
- not all links shown in Link header on the landing page [#391](https://github.com/interactive-instruments/ldproxy/issues/391)
- error in Mapbox Style serialization [#390](https://github.com/interactive-instruments/ldproxy/issues/390)
- integer enums in schemas result in NPE [#383](https://github.com/interactive-instruments/ldproxy/issues/383)
- limit/offset ignored in some queries [#381](https://github.com/interactive-instruments/ldproxy/issues/381)
- default CRS in spatial extents is EPSG 4326, not CRS84 [#371](https://github.com/interactive-instruments/ldproxy/issues/371)
- exception when OAS30 is disabled [#366](https://github.com/interactive-instruments/ldproxy/issues/366)
- GML output raises an exception [#244](https://github.com/interactive-instruments/ldproxy/issues/244)

#### Dependency updates

- bump dropwizard from 1.3.24 to 1.3.29 [#426](https://github.com/interactive-instruments/ldproxy/issues/426)
- update vector tiles dep 1.3.10 -> 1.3.13 [#361](https://github.com/interactive-instruments/ldproxy/issues/361)

---

## v2.5.1 (08/02/2021)

#### Fixed bugs

- codelists return empty strings [#359](https://github.com/interactive-instruments/ldproxy/issues/359)

---

## v2.5.0 (04/02/2021)

#### Implemented enhancements

- HTML: support string template filters in itemLabelFormat [#351](https://github.com/interactive-instruments/ldproxy/issues/351)
- add optional mapping validation on startup [#260](https://github.com/interactive-instruments/ldproxy/issues/260)

#### Improvements

- handle queryables that are not in the provider schema [#350](https://github.com/interactive-instruments/ldproxy/issues/350)
- allow more characters in {featureId} [#349](https://github.com/interactive-instruments/ldproxy/issues/349)

#### Fixed bugs

- GeoJSON: errors in complex object structures with arrays [#347](https://github.com/interactive-instruments/ldproxy/issues/347)
- GeoJSON MultiPoint has extra array level [#344](https://github.com/interactive-instruments/ldproxy/issues/344)
- double encode/decode in featureId [#343](https://github.com/interactive-instruments/ldproxy/issues/343)

---

## v2.4.0 (10/12/2020)

#### Implemented enhancements

- support temporal extent computation [#174](https://github.com/interactive-instruments/ldproxy/issues/174)

#### Improvements

- Tiles: explain use of tiles in HTML [#339](https://github.com/interactive-instruments/ldproxy/issues/339)
- JSON Schema: use 2019-09 instead of draft-07 [#336](https://github.com/interactive-instruments/ldproxy/issues/336)
- queryables resource as a JSON Schema [#333](https://github.com/interactive-instruments/ldproxy/issues/333)

#### Fixed bugs

- GeoJSON: id in properties object [#337](https://github.com/interactive-instruments/ldproxy/issues/337)
- errors in feature schema (returnables) [#334](https://github.com/interactive-instruments/ldproxy/issues/334)

---

## v2.3.0 (24/11/2020)

#### Implemented enhancements

- make web map popups configurable [#318](https://github.com/interactive-instruments/ldproxy/issues/318)
- add support for a layer control in web maps [#317](https://github.com/interactive-instruments/ldproxy/issues/317)
- make thresholds in tile generation configurable [#316](https://github.com/interactive-instruments/ldproxy/issues/316)
- add support for including only a subsets of the feature properties in tiles [#315](https://github.com/interactive-instruments/ldproxy/issues/315)
- add support for merging polygons in tiles that intersect [#314](https://github.com/interactive-instruments/ldproxy/issues/314)

#### Improvements

- various improvements to vector tiles and styles [#310](https://github.com/interactive-instruments/ldproxy/issues/310)
- return CORS headers also for "Sec-Fetch-Mode" headers with value "cors" [#309](https://github.com/interactive-instruments/ldproxy/issues/309)
- improve deserialization error messages [#305](https://github.com/interactive-instruments/ldproxy/issues/305)
- feature id filters do not work with some WFS servers [#296](https://github.com/interactive-instruments/ldproxy/issues/296)
- datetime parameter with intervals does not work with string columns [#282](https://github.com/interactive-instruments/ldproxy/issues/282)

#### Fixed bugs

- allow non-word characters in style identifiers [#320](https://github.com/interactive-instruments/ldproxy/issues/320)
- incorrect treatment of MultiPolygon geometries in tiles [#319](https://github.com/interactive-instruments/ldproxy/issues/319)
- datetime returns an error, if no temporal queryable has been configured [#307](https://github.com/interactive-instruments/ldproxy/issues/307)
- entities with mismatching filename and id are not rejected [#304](https://github.com/interactive-instruments/ldproxy/issues/304)
- date formatting fails when timestamp has fractional seconds [#303](https://github.com/interactive-instruments/ldproxy/issues/303)
- 406 (Not Acceptable) error message incorrect [#301](https://github.com/interactive-instruments/ldproxy/issues/301)
- quotes in title and description on HTML landing page [#299](https://github.com/interactive-instruments/ldproxy/issues/299)
- feature id filters are rejected [#298](https://github.com/interactive-instruments/ldproxy/issues/298)

#### Dependency updates

- bump postgresql driver from 42.2.16 to 42.2.18 [#306](https://github.com/interactive-instruments/ldproxy/issues/306)

---

## v2.2.0 (27/10/2020)

#### Implemented enhancements

- make tile geometry processing more robust [#281](https://github.com/interactive-instruments/ldproxy/issues/281)
- add option to drop geometries in feature responses [#223](https://github.com/interactive-instruments/ldproxy/issues/223)

#### Improvements

- support dots in feature ids [#291](https://github.com/interactive-instruments/ldproxy/issues/291)
- improve term/stop signal handling [#271](https://github.com/interactive-instruments/ldproxy/issues/271)
- improve logging context [#269](https://github.com/interactive-instruments/ldproxy/issues/269)
- optimize service background task handling [#262](https://github.com/interactive-instruments/ldproxy/issues/262)

#### Fixed bugs

- Tiles: properties that are numbers are written as strings in MVT files [#284](https://github.com/interactive-instruments/ldproxy/issues/284)
- Tiles: feature id is not set [#283](https://github.com/interactive-instruments/ldproxy/issues/283)
- Seeding too many collections/tiles [#280](https://github.com/interactive-instruments/ldproxy/issues/280)
- layer zoom levels not always taken into account in multi-layer tiles [#275](https://github.com/interactive-instruments/ldproxy/issues/275)
- FeatureTransformerHtml exception, if dimension is null [#273](https://github.com/interactive-instruments/ldproxy/issues/273)
- deadlock in sql queries with small maxThreads [#265](https://github.com/interactive-instruments/ldproxy/issues/265)

#### Dependency updates

- bump swagger-ui from 3.17.6 to 3.36.0

---

## v2.1.0 (27/10/2020)

#### Implemented enhancements

- support style without explicit metadata [#241](https://github.com/interactive-instruments/ldproxy/issues/241)
- Support grouping of APIs [#233](https://github.com/interactive-instruments/ldproxy/issues/233)

#### Fixed bugs

- Log errors, if vector tile seeding is not enabled [#249](https://github.com/interactive-instruments/ldproxy/issues/249)
- CLASSIC layout does not support labels from the feature provider schema [#248](https://github.com/interactive-instruments/ldproxy/issues/248)
- unknown featureId should return a 404 [#246](https://github.com/interactive-instruments/ldproxy/issues/246)
- instance in exception is incorrect, if externalUrl is set [#243](https://github.com/interactive-instruments/ldproxy/issues/243)
- every startup task is started twice [#237](https://github.com/interactive-instruments/ldproxy/issues/237)
- featureType not always taken into account [#236](https://github.com/interactive-instruments/ldproxy/issues/236)
- Improve error logging [#234](https://github.com/interactive-instruments/ldproxy/issues/234)
- fix link title [#230](https://github.com/interactive-instruments/ldproxy/issues/230)
- remove transformations do not work for vector tiles [#229](https://github.com/interactive-instruments/ldproxy/issues/229)
- Error in Feature resource requests with WFS backends [#228](https://github.com/interactive-instruments/ldproxy/issues/228)

---

## v2.0.0 (11/09/2020)

ldproxy 2.0.0 is a major update from the previous version 1.3.
