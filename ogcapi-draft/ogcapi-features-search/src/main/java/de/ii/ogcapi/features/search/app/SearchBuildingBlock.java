/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.search.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.features.search.domain.ImmutableSearchConfiguration;
import de.ii.ogcapi.foundation.domain.ApiBuildingBlock;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExternalDocumentation;
import de.ii.ogcapi.foundation.domain.SpecificationMaturity;
import io.dropwizard.util.Duration;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;

/**
 * @title Features - Search
 * @langEn Support for fetching features from multiple collections as well as for stored queries.
 * @langDe Unterstützung für den Abruf von Features aus mehreren Collections sowie für gespeicherte
 *     Abfragen.
 * @scopeEn This building block supports searching for features from one or more collections. That
 *     is, it supports query expressions that cannot be expressed, or cannot be conveniently
 *     expressed, using the filtering mechanisms available through the building blocks *Features*
 *     and *Filter*.
 *     <p>Feature formats that support only a single feature type with a fixed schema are
 *     automatically disabled for endpoints of this building block.
 *     <p>Examples of the types of query expressions that can be expressed:
 *     <p><code>
 * - query expressions with a long expression text that cannot be conveniently specified as URL;
 * - query expressions that, in a single request, fetch resources from one or more collections;
 * - stored queries;
 * - stored queries referencing multiple resource collections;
 * - stored queries with parameters.
 *     </code>
 *     <p>A query expression is expressed as a JSON object.
 *     <p>The query expression object can describe a single query (the properties "collections",
 *     "filter", "properties", "excludeProperties" and "sortby" are members of the query expression
 *     object) or multiple queries (a "queries" member with an array of query objects is present) in
 *     a single request. The members "id", "title", "description", "filterCrs", "filterOperator",
 *     "crs", "verticalCrs", "profiles", "limit", "offset", "maxAllowableOffset", "supportPaging",
 *     "deduplicate" and "parameters" are always members of the query expression object and apply to
 *     all queries; see the general remarks below.
 *     <p>For each query:
 *     <p><code>
 * - The value of "collections" is an array with one item, the identifier of the collection to query.
 * - The value of "filter" is a CQL2 JSON filter expression. See the [Filter building block](filter.md).
 * - The value of "properties" is an array with the names of properties to include in the response. See the [Projections building block](projections.md).
 * - The value of "excludeProperties" is an array with the names of properties to exclude from the response. The properties that are selected by "properties" (all properties, if it is absent) are returned without them. Excluding a property that the queried collection does not have has no effect. If a query has neither "properties" nor "excludeProperties", the properties with the role `AUXILIARY` are excluded; an empty array excludes no properties (since v4.10).
 * - The value of "sortby" is used to sort the features in the response. See the [Sorting building block](sorting.md).
 * - The value of "resultSets" is an object that declares named result sets. Each value is an
 *     object: if it is empty, the result set consists of the ids of the features selected by the
 *     query; with a member "values" naming a property, it consists of the ids referenced by that
 *     property of the selected features. "resultSet" with a name is a shorthand for a single
 *     result set of the selected ids. With a member "key" instead, the result set consists of
 *     composite keys: one member per key part, mapping the name of the part to the property of the
 *     queried collection that holds it. A result set has either "values" or "key", not both.
 * - A later query can select features that are related to a result set with the CQL2 predicate
 *     `{"op": "inResultSet", "args": [ { "property": "..." }, "name" ]}` in its "filter". The
 *     predicate behaves like an IN expression (single values) or an A_OVERLAPS expression (arrays)
 *     against the object ids in the result set. A result set can only be referenced by queries
 *     that follow the declaring query.
 * - A composite-key result set is consumed with the CQL2 predicate `{"op": "inResultSetByKey",
 *     "args": [ { "<part>": { "property": "..." }, ... }, "name" ]}`. The key names the same parts
 *     as the declaring query and maps each to the property of this collection that holds it, so
 *     the parts are matched by name and their order does not matter. Every part of the key must be
 *     a property on the main table of the feature type, on both sides. The predicate has no
 *     CQL2-Text encoding and can only be used in a query expression.
 * - A result set of the selected features (declared without "values" and "key") can also be
 *     consumed by geometry with the CQL2 predicate `{"op": "inResultSetByGeometry", "args": [ {
 *     "property": "..." }, "name", { "tolerance": 0.02 } ]}`. It selects the features whose
 *     geometry meets the geometry of at least one feature in the result set within the tolerance;
 *     "in" does not mean that the feature lies within the selected features. With a tolerance
 *     greater than 0, a feature with an area geometry is selected if it reaches more than the
 *     tolerance into a member geometry (it intersects the member geometry shrunk by the
 *     tolerance), and a feature with a point or line geometry if its distance to a member geometry
 *     is at most the tolerance; touching neighbours and sliver overlaps along shared boundaries are
 *     thus not selected. With the tolerance 0 (the default), every feature whose geometry
 *     intersects a member geometry is selected, including those that only touch it. The tolerance
 *     is in the units of the storage CRS. The option "geometry" names the geometry property of the
 *     features in the result set, the default is their primary geometry. Both geometry
 *     properties must be on the main table of their feature type. The predicate has no CQL2-Text
 *     encoding and can only be used in a query expression; it is supported by SQL feature
 *     providers with PostgreSQL/PostGIS, GeoPackage or GeoParquet.
 * - With "resultSetOnly": true, a query only declares its result sets; it contributes no
 *     features to the response and is excluded from "numberMatched" and "numberReturned".
 *     </code>
 *     <p>For multiple queries:
 *     <p><code>
 * - If multiple queries are specified, the results are concatenated. The response is a single
 *     feature collection. The feature ids in the response to a multi-collection query must be
 *     unique. Since the identifier of a feature only has to be unique per collection, they need
 *     to be combined with the collection identifier. A concatenation with "." as the joining
 *     character is used (e.g., "apronelement.123456"). If the feature provider declares that its
 *     feature ids are globally unique, the ids are not rewritten.
 * - The direct members "filter", "properties" and "excludeProperties" represent "global" constraints
 *     that must be combined with the corresponding member in each query. The global and local property
 *     selection list are concatenated, the global and local exclusion list are unioned and then
 *     subtracted from the selection, and the global and local filters are combined using the logical
 *     operator specified by the "filterOperator" member ("AND" or "OR", the default is "AND").
 *   - The global member "filter" must only reference queryables that are common to all
 *     collections being queried.
 *   - The global member "properties" must only reference presentables that are common to all
 *     collections being queried.
 *   - The global member "excludeProperties" may reference a presentable that only some of the
 *     collections being queried have; for the others it has no effect. A name that none of them has
 *     is an error.
 * - A feature that is selected by more than one query appears once per selecting query. With
 *     "deduplicate": true, such a feature is only included in the response once. Note that
 *     "numberMatched" and "numberReturned" are computed before duplicates are dropped, so both
 *     can overcount when deduplication is enabled.
 *     </code>
 *     <p>General remarks:
 *     <p><code>
 * - A "title" and "description" for the query expression can be added. Providing both is
 *     strongly recommended to explain the query to users.
 * - By default the result set is returned single-shot: all matching features in one pass, with no
 *     paging links and without "numberMatched"/"numberReturned"; this avoids a count query per
 *     (sub-)query and is considerably faster for large result sets. Formats in which these
 *     attributes are required (GML with "supportsStandardResponseParameters") state
 *     "numberMatched" as "unknown" and "numberReturned" as "0"; here "0" means that the number was
 *     not determined. A stored query may set
 *     "supportPaging" to true to be paged instead: the response then reports "numberMatched" and
 *     "numberReturned" and the result can be retrieved page by page via "offset", with "next"/"prev"
 *     links. Ad-hoc queries (POST) are always single-shot, as there is no addressable URL to page
 *     through; "supportPaging": true is rejected for them. Since a single-shot response may be too
 *     large to be rendered in a browser, it is returned with a "Content-Disposition: attachment"
 *     header, i.e., browsers save the response as a file instead of rendering it. This also applies to formats that browsers otherwise
 *     display directly, like GeoJSON.
 * - With "supportPaging": true, the value of "limit" is the number of features per page (the
 *     default is the option "defaultPageSize" of the Features building block) and the value of
 *     "offset" is the index of the first feature of the page in the overall result set (the default
 *     is 0). The query parameter "offset" of a request overrides "offset". Without paging, both
 *     members have no effect.
 * - The value of "filterCrs" is the URI of the coordinate reference system of the coordinates in
 *     all filters of the query expression, the global "filter" as well as the "filter" of each
 *     query. The default is "http://www.opengis.net/def/crs/OGC/1.3/CRS84" (WGS 84,
 *     longitude/latitude).
 * - The "crs" and "verticalCrs" members are optional and can be used to specify the coordinate
 *     reference system for the coordinates in the response. If no value is specified, the default
 *     coordinate reference system is used. If "verticalCrs" is specified, then it must be the URI
 *     of a vertical coordinate reference system and "crs" must be specified and be the URI of a
 *     horizontal 2D coordinate reference system.
 * - The value of "profiles" is an array of profile identifiers, as in the query parameter
 *     "profile" of the Features resources (see the [Features building block](features.md)), for
 *     example "rel-as-link" or "val-as-title". The profiles are negotiated for each queried
 *     collection and the output format; for a profile set without a requested profile, the default
 *     profile from the option "defaultProfiles" of the Features building block applies. A profile
 *     that selects the coordinate reference system of the response is only used if "crs" is
 *     absent.
 * - The value of "maxAllowableOffset" simplifies all geometries in the response with the [Douglas
 *     Peucker
 *     algorithm](https://en.wikipedia.org/wiki/Ramer%E2%80%93Douglas%E2%80%93Peucker_algorithm).
 *     It is the maximum distance between the original and the simplified geometry, in the units of
 *     the coordinate reference system of the response. The default is 0, that is, no
 *     simplification.
 * - HTML is only available for queries with "supportPaging" set to true that return the response
 *     in the default coordinate reference system (the embedded map does not support other
 *     coordinate reference systems). For all other queries, HTML is not included in the list of
 *     output formats of the query and requests for HTML are rejected with a 406 (Not Acceptable).
 *     If the value of "crs" is a parameter, HTML is not offered, since the coordinate reference
 *     system is only known when the query is executed. The same applies if "profiles" includes a
 *     profile that selects the coordinate reference system of the response, or a parameter that
 *     may resolve to such a profile.
 * - "sortby" will only apply per query. A global "sortby" would require that the
 *     results of all queries are compiled first and then the combined result set is sorted. This
 *     would not support "streaming" the response.
 * - In case of a parameterized stored query, the query expression may contain JSON objects
 *     with a member "$parameter". The value of "$parameter" is an object with a member where the
 *     key is the parameter name and the value is a JSON schema describing the parameter. When
 *     executing the stored query, all objects with a "$parameter" member are replaced with the
 *     value of the parameter for this query execution. Comma-separated parameter values are
 *     converted to an array, if the parameter is of type "array".
 * - Parameters may also be provided in a member "parameters" in the query expression and
 *     referenced using "$ref".
 * - Parameters may be used in all members of the query expression, except "id", "title", and
 *     "description".
 * - A parameter whose schema has a "format" that starts with "geometry" (and no "type") takes a
 *     geometry, for example an area of interest in a spatial predicate. The value may be a geometry
 *     as WKT (well-known text) or a GeoJSON geometry. A format like "geometry-polygon" restricts the
 *     parameter to that geometry type (the type is validated). The coordinates are in the coordinate
 *     reference system specified by "filterCrs".
 *     </code>
 * @scopeDe Dieser Baustein unterstützt die Suche nach Features aus einer oder mehreren Collections.
 *     Das heißt, es unterstützt Abfragen, die mit den Filtermechanismen, die durch die Bausteine
 *     *Features* und *Filter* zur Verfügung stehen, nicht oder nicht bequem ausgedrückt werden
 *     können.
 *     <p>Datenformate, die nur eine einzige Objektart mit einem festen Schema pro Datei
 *     unterstützen, werden für Endpunkte dieses Bausteins automatisch deaktiviert.
 *     <p>Beispiele für die Arten von Abfragen:
 *     <p><code>
 * - Abfragen mit einem langen Ausdruckstext, der nicht bequem als URL angegeben werden kann;
 * - Abfragen, die in einer einzigen Anfrage Ressourcen aus einer oder mehreren Collections abrufen;
 * - gespeicherte Abfragen;
 * - gespeicherte Abfragen, die mehrere Collections referenzieren;
 * - gespeicherte Abfragen mit Parametern.
 *     </code>
 *     <p>Eine Query Expression wird als JSON-Objekt ausgedrückt.
 *     <p>Das Query-Expression-Objekt kann eine einzelne Abfrage (Key-Value-Paare "collections",
 *     "filter", "properties", "excludeProperties" und "sortby") oder mehrere Abfragen
 *     (Key-Value-Paar "queries" mit einem Array von Abfrageobjekten) in einer einzigen Anfrage
 *     beschreiben. Die Key-Value-Paare "id", "title", "description", "filterCrs", "filterOperator",
 *     "crs", "verticalCrs", "profiles", "limit", "offset", "maxAllowableOffset", "supportPaging",
 *     "deduplicate" und "parameters" gehören immer zum Query-Expression-Objekt und gelten für alle
 *     Abfragen; siehe die allgemeinen Hinweise unten.
 *     <p>Für jede Abfrage:
 *     <p><code>
 * - Der Wert von "collections" ist ein Array mit einem Element, dem Identifikator der abzufragenden Feature Collection.
 * - Der Wert von "filter" ist ein CQL2 JSON-Filterausdruck. Siehe den [Filter-Baustein](filter.md).
 * - Der Wert von "properties" ist ein Array mit den Namen der Eigenschaften, die in die Antwort aufgenommen werden sollen. Siehe den [Projections-Baustein](projections.md).
 * - Der Wert von "excludeProperties" ist ein Array mit den Namen der Eigenschaften, die aus der Antwort ausgeschlossen werden sollen. Die von "properties" ausgewählten Eigenschaften (alle Eigenschaften, wenn es fehlt) werden ohne sie zurückgegeben. Der Ausschluss einer Eigenschaft, die die abgefragte Collection nicht hat, bleibt ohne Wirkung. Hat eine Abfrage weder "properties" noch "excludeProperties", werden die Eigenschaften mit der Rolle `AUXILIARY` ausgeschlossen; ein leeres Array schließt keine Eigenschaften aus (seit v4.10).
 * - Der Wert von "sortby" wird zum Sortieren der Merkmale in der Antwort verwendet. Siehe den [Sorting-Baustein](sorting.md).
 * - Der Wert von "resultSets" ist ein Objekt, das benannte Result-Sets deklariert. Jeder Wert ist ein Objekt: Ist es leer, besteht das Result-Set aus den IDs der von der Abfrage selektierten Features; mit einem Member "values", das eine Eigenschaft benennt, besteht es aus den IDs, die von dieser Eigenschaft der selektierten Features referenziert werden. "resultSet" mit einem Namen ist eine Kurzform für ein einzelnes Result-Set der selektierten IDs. Mit einem Member "key" statt dessen besteht das Result-Set aus zusammengesetzten Schlüsseln: je Schlüsselteil ein Member, das den Namen des Teils auf die Eigenschaft der abgefragten Collection abbildet, die ihn enthält. Ein Result-Set hat entweder "values" oder "key", nicht beides.
 * - Eine spätere Abfrage kann Features selektieren, die mit einem Result-Set in Beziehung stehen, und zwar mit dem CQL2-Prädikat `{"op": "inResultSet", "args": [ { "property": "..." }, "name" ]}` in ihrem "filter". Das Prädikat verhält sich wie ein IN-Ausdruck (einzelne Werte) bzw. wie ein A_OVERLAPS-Ausdruck (Arrays) gegen die Objekt-IDs im Result-Set. Ein Result-Set kann nur von Abfragen referenziert werden, die auf die deklarierende Abfrage folgen.
 * - Ein Result-Set mit zusammengesetztem Schlüssel wird mit dem CQL2-Prädikat `{"op": "inResultSetByKey", "args": [ { "<teil>": { "property": "..." }, ... }, "name" ]}` konsumiert. Der Schlüssel benennt dieselben Teile wie die deklarierende Abfrage und bildet jeden auf die Eigenschaft dieser Collection ab, die ihn enthält; die Teile werden also über den Namen zugeordnet, ihre Reihenfolge spielt keine Rolle. Jeder Schlüsselteil muss auf beiden Seiten eine Eigenschaft der Haupttabelle der Objektart sein. Das Prädikat hat keine CQL2-Text-Kodierung und ist nur in einer Query Expression verwendbar.
 * - Ein Result-Set der selektierten Features (deklariert ohne "values" und "key") kann auch über die Geometrie konsumiert werden, und zwar mit dem CQL2-Prädikat `{"op": "inResultSetByGeometry", "args": [ { "property": "..." }, "name", { "tolerance": 0.02 } ]}`. Es selektiert die Features, deren Geometrie die Geometrie mindestens eines Features im Result-Set innerhalb der Toleranz trifft; "in" bedeutet nicht, dass das Feature innerhalb der selektierten Features liegt. Bei einer Toleranz größer 0 wird ein Feature mit Flächengeometrie selektiert, wenn es mehr als die Toleranz in eine Geometrie des Result-Sets hineinreicht (es schneidet die um die Toleranz verkleinerte Geometrie), und ein Feature mit Punkt- oder Liniengeometrie, wenn sein Abstand zu einer Geometrie des Result-Sets höchstens die Toleranz beträgt; nur berührende Nachbarn und schmale Überlappungen entlang gemeinsamer Grenzen werden damit nicht selektiert. Bei der Toleranz 0 (Standard) wird jedes Feature selektiert, dessen Geometrie eine Geometrie des Result-Sets schneidet, auch wenn es sie nur berührt. Die Toleranz ist in den Einheiten des Speicher-Koordinatenreferenzsystems angegeben. Die Option "geometry" benennt die Geometrieeigenschaft der Features im Result-Set, Standard ist ihre primäre Geometrie. Beide Geometrieeigenschaften müssen auf der Haupttabelle ihrer Objektart liegen. Das Prädikat hat keine CQL2-Text-Kodierung, ist nur in einer Query Expression verwendbar und wird von SQL-Feature-Providern mit PostgreSQL/PostGIS, GeoPackage oder GeoParquet unterstützt.
 * - Mit "resultSetOnly": true deklariert eine Abfrage nur ihre Result-Sets; sie trägt keine Features zur Antwort bei und wird in "numberMatched" und "numberReturned" nicht berücksichtigt.
 *     </code>
 *     <p>Für mehrere Abfragen:
 *     <p><code>
 * - Wenn mehrere Abfragen angegeben werden, werden die Ergebnisse zusammengeführt. Die Antwort ist eine einzelne Feature Collection. Die Feature-IDs in der Antwort auf eine Abfrage mit mehreren Feature Collections müssen eindeutig sein. Da der Bezeichner eines Features nur pro Feature Collection eindeutig sein muss, müssen sie mit der Feature-Collection-ID kombiniert werden. Es wird eine Verkettung mit "." als Verbindungszeichen verwendet (z. B. "apronelement.123456"). Deklariert der Feature-Provider, dass seine Feature-IDs global eindeutig sind, werden die IDs nicht umgeschrieben.
 * - Die direkten Key-Value-Paare "filter", "properties" und "excludeProperties" stellen 'globale' Bedingungen dar, die in jeder Abfrage mit dem entsprechenden Key-Value-Paar kombiniert werden müssen. Die globale und die lokale Eigenschaftsauswahlliste werden verkettet, die globale und die lokale Ausschlussliste werden vereinigt und anschließend von der Auswahl abgezogen. Die globalen und lokalen Filter werden mit dem logischen Operator kombiniert, der durch das Mitglied "filterOperator" angegeben wird ("AND" oder "OR", der Standardwert ist "AND").
 *   - Das globale Mitglied "filter" darf nur auf Queryables verweisen, die allen abgefragten Collections gemeinsam sind.
 *   - Das globale Mitglied "properties" darf nur auf Presentables verweisen, die allen abgefragten Collections gemeinsam sind.
 *   - Das globale Mitglied "excludeProperties" darf auf ein Presentable verweisen, das nur einige der abgefragten Collections haben; für die übrigen bleibt es ohne Wirkung. Ein Name, den keine von ihnen hat, ist ein Fehler.
 * - Ein Feature, das von mehr als einer Abfrage selektiert wird, erscheint einmal pro selektierender Abfrage. Mit "deduplicate": true wird ein solches Feature nur einmal in die Antwort aufgenommen. Hinweis: "numberMatched" und "numberReturned" werden berechnet, bevor Duplikate entfernt werden, beide können also zu hoch sein, wenn die Deduplizierung aktiviert ist.
 *     </code>
 *     <p>Allgemeines:
 *     <p><code>
 * - Ein "Titel" und eine "Beschreibung" für die Query Expression können hinzugefügt werden. Es wird dringend empfohlen, beides anzugeben, um Benutzern die Abfrage zu erklären.
 * - Standardmäßig wird die Ergebnismenge in einem Durchgang ausgegeben: alle passenden Features auf einmal, ohne Paging-Links und ohne "numberMatched"/"numberReturned"; dies vermeidet eine Count-Abfrage pro (Unter-)Abfrage und ist bei großen Ergebnismengen deutlich schneller. Formate, in denen diese Angaben Pflicht sind (GML mit "supportsStandardResponseParameters"), geben "numberMatched" als "unknown" und "numberReturned" als "0" an; "0" bedeutet hier, dass die Anzahl nicht bestimmt wurde. Eine Stored Query kann "supportPaging" auf true setzen, um stattdessen seitenweise ausgegeben zu werden: Die Antwort enthält dann "numberMatched" und "numberReturned" und die Ergebnismenge kann über "offset" seitenweise abgerufen werden, mit "next"/"prev"-Links. Ad-hoc-Abfragen (POST) werden immer in einem Durchgang ausgegeben, da es keine adressierbare URL für das Paging gibt; "supportPaging": true wird für sie abgelehnt. Da eine in einem Durchgang ausgegebene Antwort zu groß sein kann, um in einem Browser dargestellt zu werden, wird sie mit einem Header "Content-Disposition: attachment" ausgegeben, d. h. Browser speichern die Antwort als Datei, anstatt sie anzuzeigen. Dies gilt auch für Formate, die Browser sonst direkt anzeigen, wie GeoJSON.
 * - Mit "supportPaging": true ist der Wert von "limit" die Anzahl der Features je Seite (der Standardwert ist die Option "defaultPageSize" des Features-Bausteins) und der Wert von "offset" der Index des ersten Features der Seite in der gesamten Ergebnismenge (der Standardwert ist 0). Der Query-Parameter "offset" einer Anfrage überschreibt "offset". Ohne Paging haben beide Key-Value-Paare keine Wirkung.
 * - Der Wert von "filterCrs" ist die URI des Koordinatenreferenzsystems der Koordinaten in allen Filtern der Query Expression, sowohl im globalen "filter" als auch im "filter" jeder Abfrage. Der Standardwert ist "http://www.opengis.net/def/crs/OGC/1.3/CRS84" (WGS 84, Longitude/Latitude).
 * - Die Elemente "crs" und "verticalCrs" sind optional und können verwendet werden, um das Koordinatenreferenzsystem für die Koordinaten in der Antwort zu spezifizieren. Ist kein Wert angegeben, dann wird das Standard-Koordinatenreferenzsystem verwendet. Ist "verticalCrs" angegeben, dann muss es die URI eines vertikalen Koordinatenreferenzsystem sind und "crs" angegeben sein und die URI eines horizontales 2D-Koordinatenreferenzsystem sein.
 * - Der Wert von "profiles" ist ein Array mit Profil-Identifikatoren wie beim Query-Parameter "profile" der Features-Ressourcen (siehe den [Features-Baustein](features.md)), zum Beispiel "rel-as-link" oder "val-as-title". Die Profile werden für jede abgefragte Collection und das Ausgabeformat ausgehandelt; für eine Profilgruppe ohne angefordertes Profil gilt das Standardprofil aus der Option "defaultProfiles" des Features-Bausteins. Ein Profil, das das Koordinatenreferenzsystem der Antwort festlegt, wird nur verwendet, wenn "crs" fehlt.
 * - Der Wert von "maxAllowableOffset" vereinfacht alle Geometrien in der Antwort mit dem [Douglas-Peucker-Algorithmus](https://en.wikipedia.org/wiki/Ramer%E2%80%93Douglas%E2%80%93Peucker_algorithm). Er legt den maximalen Abstand zwischen der Originalgeometrie und der vereinfachten Geometrie fest, in den Einheiten des Koordinatenreferenzsystems der Antwort. Der Standardwert ist 0, d. h. keine Vereinfachung.
 * - HTML ist nur für Abfragen verfügbar, bei denen "supportPaging" auf true gesetzt ist und die die Antwort im Standard-Koordinatenreferenzsystem zurückgeben (die eingebettete Karte unterstützt keine anderen Koordinatenreferenzsysteme). Für alle anderen Abfragen wird HTML nicht in der Liste der Ausgabeformate der Abfrage aufgeführt und Anfragen nach HTML werden mit einem 406 (Not Acceptable) abgelehnt. Ist der Wert von "crs" ein Parameter, wird HTML nicht angeboten, da das Koordinatenreferenzsystem erst bei der Ausführung der Abfrage bekannt ist. Dasselbe gilt, wenn "profiles" ein Profil enthält, das das Koordinatenreferenzsystem der Antwort festlegt, oder einen Parameter, der zu einem solchen Profil aufgelöst werden kann.
 * - "sortby" wird nur pro Abfrage angewendet. Ein globales "sortby" würde erfordern, dass die Ergebnisse aller Abfragen zuerst kompiliert werden und dann die kombinierte Ergebnismenge sortiert wird. Dies würde das "Streaming" der Antwort nicht unterstützen.
 * - Im Falle einer parametrisierten gespeicherten Abfrage kann der Abfrageausdruck JSON-Objekte mit einem Member "$parameter" enthalten. Der Wert von "$parameter" ist ein Objekt mit einem Key-Value-Paar, bei dem der Schlüssel der Parametername und der Wert ein JSON-Schema ist, das den Parameter beschreibt. Bei der Ausführung der gespeicherten Abfrage werden alle Objekte mit einem "$parameter"-Member durch den Wert des Parameters für diese Abfrageausführung ersetzt. Kommagetrennte Parameterwerte werden in ein Array umgewandelt, wenn der Parameter vom Typ "array" ist.
 * - Parameter können auch in einem Member "parameters" im Abfrageausdruck angegeben werden und mit "$ref" referenziert werden.
 * - Parameter können in allen Membern der Query Expression verwendet werden, außer in "id", "title" und "description".
 * - Ein Parameter, dessen Schema ein "format" hat, das mit "geometry" beginnt (und keinen "type"), nimmt eine Geometrie entgegen, zum Beispiel ein Suchgebiet in einem räumlichen Prädikat. Der Wert kann eine Geometrie als WKT (Well-Known Text) oder eine GeoJSON-Geometrie sein. Ein Format wie "geometry-polygon" beschränkt den Parameter auf diesen Geometrietyp (der Typ wird validiert). Die Koordinaten liegen in dem durch "filterCrs" angegebenen Koordinatenreferenzsystem vor.
 *     </code>
 * @cfgFilesEn Stored queries must be located in the value store under the relative path
 *     `queries/{apiId}/{queryId}.json`.
 * @cfgFilesDe Stored-Queries müssen im Value-Store unter dem relativen Pfad
 *     `queries/{apiId}/{queryId}.json` abgelegt werden.
 * @conformanceEn This building block is based on the draft [OGC API - Features - Part 10:
 *     Query](https://docs.ogc.org/DRAFTS/26-008.html) and the chapters 5 and 6 of the original [OGC
 *     Testbed-18 Filtering Service and Rule Set Engineering
 *     Report](https://docs.ogc.org/per/22-024r2.html) and includes several extensions that will be
 *     brought into the standardization process. The implementation will change as the draft will
 *     evolve during the standardization process.
 * @conformanceDe Dieser Baustein basiert auf dem Entwurf [OGC API - Features - Part 10:
 *     Query](https://docs.ogc.org/DRAFTS/26-008.html) und den Kapiteln 5 und 6 des ursprünglichen
 *     [OGC Testbed-18 Filtering Service and Rule Set Engineering
 *     Report](https://docs.ogc.org/per/22-024r2.html) und enthält mehrere Erweiterungen, die in den
 *     Standardisierungsprozess eingebracht werden. Die Implementierung wird sich im Zuge der
 *     weiteren Standardisierung der Spezifikation noch ändern.
 * @limitationsEn Parameterized stored queries have the following constraints:
 *     <p><code>
 * - The JSON Schema of a parameter supports a subset of the language. In particular,
 *     `patternProperties`, `additionalProperties`, `allOf`, `oneOf`, `prefixItems`,
 *     `additionalItems` and `items: false` are not supported.
 * - Parameters in filter expressions are limited to scalar values (string, number, boolean),
 *     arrays of scalar values, or geometries as WKT or GeoJSON (see above).
 * - A stored query can only be executed with POST if it is not paged. The parameters are then
 *     URL-encoded in the request body (content type `application/x-www-form-urlencoded`), a JSON
 *     payload is not supported. The response includes no links.
 *     </code>
 *     <p>Result sets have the following constraints:
 *     <p><code>
 * - All collections referenced in a query expression that uses result sets must be served by the
 *     same feature provider.
 *     </code>
 *     <p>In addition:
 *     <p><code>
 * - Only stored queries with `supportPaging: true` are paged. Without paging (the default, and
 *     always for ad-hoc queries), `limit` has no effect and all matching features are returned;
 *     the option `maximumFeaturesPerQuery` caps the number of features per query. Large extracts
 *     can be retrieved with asynchronous execution (option `async`).
 *     </code>
 * @limitationsDe Für parametrisierte gespeicherte Abfragen gelten die folgenden Beschränkungen:
 *     <p><code>
 * - Das JSON-Schema eines Parameters unterstützt eine Teilmenge der Sprache. Insbesondere werden `patternProperties`, `additionalProperties`, `allOf`, `oneOf`, `prefixItems`, `additionalItems` und `items: false` nicht unterstützt.
 * - Parameter in Filterausdrücken sind auf Skalarwerte (Strings, Zahlen, Boolesche Werte), Arrays von Skalarwerten oder Geometrien als WKT oder GeoJSON (siehe oben) beschränkt.
 * - Eine gespeicherte Abfrage kann nur mit POST ausgeführt werden, wenn sie nicht seitenweise ausgegeben wird. Die Parameter werden dann URL-kodiert im Request-Body übergeben (Content-Type `application/x-www-form-urlencoded`), eine JSON-Nutzlast wird nicht unterstützt. Die Antwort enthält keine Links.
 *     </code>
 *     <p>Für Result-Sets gelten die folgenden Beschränkungen:
 *     <p><code>
 * - Alle in einer Query Expression mit Result-Sets referenzierten Collections müssen vom selben Feature-Provider bereitgestellt werden.
 *     </code>
 *     <p>Außerdem:
 *     <p><code>
 * - Nur gespeicherte Abfragen mit `supportPaging: true` werden in Seiten aufgeteilt. Ohne Paging (der Standard, bei Ad-hoc-Abfragen immer) hat `limit` keine Wirkung und es werden alle passenden Features zurückgegeben; die Option `maximumFeaturesPerQuery` begrenzt die Anzahl der Features je Abfrage. Große Abrufe sind mit der asynchronen Ausführung möglich (Option `async`).
 *     </code>
 * @ref:cfg {@link de.ii.ogcapi.features.search.domain.SearchConfiguration}
 * @ref:cfgProperties {@link de.ii.ogcapi.features.search.domain.ImmutableSearchConfiguration}
 * @ref:endpoints {@link de.ii.ogcapi.features.search.app.EndpointAdHocQuery}, {@link
 *     de.ii.ogcapi.features.search.app.EndpointStoredQueries}, {@link
 *     de.ii.ogcapi.features.search.app.EndpointStoredQuery}, {@link
 *     de.ii.ogcapi.features.search.app.EndpointStoredQueriesManager}, {@link
 *     de.ii.ogcapi.features.search.app.EndpointStoredQueryDefinition}, {@link
 *     de.ii.ogcapi.features.search.app.EndpointParameters}, {@link
 *     de.ii.ogcapi.features.search.app.EndpointParameter}
 * @ref:queryParameters {@link de.ii.ogcapi.features.search.app.QueryParameterFAdHocQuery}, {@link
 *     de.ii.ogcapi.features.search.app.QueryParameterFStoredQueries}, {@link
 *     de.ii.ogcapi.features.search.app.QueryParameterFStoredQuery}, {@link
 *     de.ii.ogcapi.features.search.app.QueryParameterFQueryDefinition}, {@link
 *     de.ii.ogcapi.features.search.app.QueryParameterDryRunStoredQueriesManager}
 * @ref:pathParameters {@link de.ii.ogcapi.features.search.app.PathParameterQueryId}, {@link
 *     de.ii.ogcapi.features.search.app.PathParameterName}
 */
@Singleton
@AutoBind
public class SearchBuildingBlock implements ApiBuildingBlock {

  public static final Optional<SpecificationMaturity> MATURITY =
      Optional.of(SpecificationMaturity.DRAFT_OGC);
  public static final Optional<ExternalDocumentation> SPEC =
      Optional.of(
          ExternalDocumentation.of(
              "https://docs.ogc.org/DRAFTS/26-008.html",
              "OGC API - Features - Part 10: Query (DRAFT)"));
  public static final String QUERY_ID_PATTERN = "[\\w\\-]+";

  @Inject
  public SearchBuildingBlock() {}

  @Override
  public ExtensionConfiguration getDefaultConfiguration() {
    return new ImmutableSearchConfiguration.Builder()
        .enabled(false)
        .managerEnabled(false)
        .validationEnabled(false)
        .allLinksAreLocal(false)
        .async(false)
        .maxWait(60)
        .jobTtl(Duration.hours(1))
        .build();
  }

  @Override
  public Optional<SpecificationMaturity> getSpecificationMaturity() {
    return SearchBuildingBlock.MATURITY;
  }

  @Override
  public Optional<ExternalDocumentation> getSpecificationRef() {
    return SearchBuildingBlock.SPEC;
  }
}
