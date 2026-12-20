/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.discovery.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.foundation.domain.ApiCatalogEntry;
import de.ii.ogcapi.foundation.domain.ConformanceClass;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.FeatureTypeConfigurationOgcApi;
import de.ii.ogcapi.foundation.domain.FoundationConfiguration;
import de.ii.ogcapi.foundation.domain.I18n;
import de.ii.ogcapi.foundation.domain.Link;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.xtraplatform.blobs.domain.ResourceStore;
import de.ii.xtraplatform.entities.domain.EntityDataDefaultsStore;
import de.ii.xtraplatform.services.domain.ServiceData;
import de.ii.xtraplatform.services.domain.ServiceRootResourceProvider;
import de.ii.xtraplatform.web.domain.URICustomizer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * {@code llms.txt} at the root of the deployment (<a href="https://llmstxt.org/">llmstxt.org</a>):
 * the APIs with their descriptions, the standards they implement, the links to their landing pages
 * and API definitions and their collections, and general hints how to use the APIs. A file {@code
 * llms.txt} in the resource store directory {@code root-resources} replaces the generated one.
 */
@Singleton
@AutoBind
public class LlmsTxt implements ServiceRootResourceProvider {

  static final String MEDIA_TYPE = "text/plain; charset=utf-8";
  static final String LINK_TYPE = "text/markdown";
  static final int MAX_COLLECTIONS = 50;
  static final int MAX_DESCRIPTION = 200;

  private static final Pattern CONFORMANCE_CLASS =
      Pattern.compile("https?://www\\.opengis\\.net/spec/([^/]+)/[^/]+/conf/(.+)");
  private static final Pattern OGC_API_SPEC = Pattern.compile("ogcapi-([a-z0-9-]+?)(?:-(\\d+|n))?");
  private static final String OGC_API = "OGC API - ";
  // co-branded standards that share their conformance classes: a class of one is listed as both
  private static final Map<String, String> CO_BRANDED =
      Map.of(
          "ogcapi-common-3", "ogcapi-features-5",
          "ogcapi-features-5", "ogcapi-common-3",
          "ogcapi-common-5", "ogcapi-features-4",
          "ogcapi-features-4", "ogcapi-common-5");
  private static final Map<String, String> OTHER_STANDARDS =
      Map.of("cql2", "CQL2", "json-fg-1", "JSON-FG", "tms", "OGC Two Dimensional Tile Matrix Set");
  private static final Pattern HTML_LINK =
      Pattern.compile(
          "<a\\s[^>]*?href\\s*=\\s*[\"']([^\"']*)[\"'][^>]*>(.*?)</a\\s*>",
          Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
  private static final Pattern HTML_LINE_BREAK =
      Pattern.compile("<br\\s*/?>", Pattern.CASE_INSENSITIVE);
  private static final Pattern HTML_PARAGRAPH =
      Pattern.compile("</?p(\\s[^>]*)?>", Pattern.CASE_INSENSITIVE);
  private static final Pattern HTML_TAG = Pattern.compile("</?[a-zA-Z][^>]*>");
  private static final Pattern SENTENCE_END = Pattern.compile("[.!?](\\s|$)");

  private static final String USAGE =
      """
      - Request JSON with `f=json` or `Accept: application/json`, HTML with `f=html`.
      - The features of a collection are at `/collections/{collectionId}/items`. Page through \
      them with `limit` and the `next` link of each response.
      - Filter features with `bbox`, `datetime` and the queryables of a collection \
      (`/collections/{collectionId}/queryables`) as query parameters, or with a CQL2 text \
      expression in `filter` (OGC API - Features - Part 3).
      - Coordinates are WGS 84 longitude/latitude unless `crs` requests another coordinate \
      reference system (OGC API - Features - Part 2).
      - Stored queries (`/search`) answer common questions with a few parameters; prefer them \
      over writing filters.
      """;

  private final I18n i18n;
  private final EntityDataDefaultsStore defaultsStore;
  private final ExtensionRegistry extensionRegistry;
  private final ResourceStore rootResourcesStore;

  @Inject
  public LlmsTxt(
      I18n i18n,
      EntityDataDefaultsStore defaultsStore,
      ExtensionRegistry extensionRegistry,
      ResourceStore resourceStore) {
    this.i18n = i18n;
    this.defaultsStore = defaultsStore;
    this.extensionRegistry = extensionRegistry;
    this.rootResourcesStore = resourceStore.with(DiscoverySupport.ROOT_RESOURCES_DIR);
  }

  @Override
  public String getPath() {
    return LLMS_TXT;
  }

  @Override
  public Optional<Response> getResource(
      List<ServiceData> services, URICustomizer rootUri, Map<String, String> queryParameters) {
    if (!DiscoverySupport.isAvailable(services, defaultsStore)) {
      return Optional.empty();
    }

    Optional<Response> custom =
        DiscoverySupport.getCustomFile(rootResourcesStore, LLMS_TXT, MEDIA_TYPE);
    if (custom.isPresent()) {
      return custom;
    }

    FoundationConfiguration foundationDefaults =
        DiscoverySupport.getFoundationDefaults(defaultsStore);
    Optional<Locale> language = Optional.of(Locale.ENGLISH);

    return Optional.of(
        Response.ok(
                getLlmsTxt(
                    Objects.requireNonNullElse(
                        foundationDefaults.getApiCatalogLabel(), i18n.get("rootTitle", language)),
                    Objects.requireNonNullElse(
                        foundationDefaults.getApiCatalogDescription(),
                        i18n.get("rootDescription", language)),
                    DiscoverySupport.getApis(services),
                    foundationDefaults.getApiCatalogAdditionalEntries(),
                    rootUri),
                MEDIA_TYPE)
            .build());
  }

  String getLlmsTxt(
      String title,
      String description,
      List<OgcApiDataV2> apis,
      List<ApiCatalogEntry> additionalEntries,
      URICustomizer rootUri) {
    StringBuilder llmsTxt = new StringBuilder();

    llmsTxt.append("# ").append(singleLine(title)).append("\n\n");
    llmsTxt.append("> ").append(singleLine(toMarkdown(description))).append("\n\n");
    llmsTxt
        .append(
            "Each API below is an OGC Web API. Its landing page links to all resources of the API;"
                + " the API definition (OpenAPI) describes all operations and parameters. The"
                + " standards and conformance classes that an API implements tell which of the"
                + " following applies. An API may also offer an MCP server for AI tools. The API"
                + " catalog of this deployment (RFC 9727) is ")
        .append(DiscoverySupport.getRootResourceUri(rootUri, ApiCatalogLinkset.PATH))
        .append(".\n\n")
        .append(USAGE);

    for (OgcApiDataV2 api : apis) {
      URI landingPage = DiscoverySupport.getLandingPageUri(rootUri, api);

      llmsTxt.append("\n## ").append(singleLine(api.getLabel())).append("\n\n");
      api.getDescription()
          .map(LlmsTxt::toMarkdown)
          .filter(apiDescription -> !apiDescription.isBlank())
          .ifPresent(apiDescription -> llmsTxt.append(apiDescription).append("\n\n"));
      Map<String, Set<Integer>> standards = getStandards(api);
      if (!standards.isEmpty()) {
        llmsTxt.append("Implements: ").append(formatStandards(standards)).append(".\n\n");
      }
      llmsTxt.append("- [Landing page](").append(landingPage).append(")\n");
      for (Link link : DiscoverySupport.getApiLinks(extensionRegistry, landingPage, api)) {
        llmsTxt
            .append("- [")
            .append(singleLine(Objects.requireNonNullElse(link.getTitle(), link.getRel())))
            .append("](")
            .append(link.getHref())
            .append(")\n");
      }
      if (!standards.isEmpty()) {
        llmsTxt
            .append("- [Conformance declaration](")
            .append(landingPage)
            .append("/conformance?f=json)\n");
      }
      appendCollections(llmsTxt, api, landingPage);
    }

    if (!additionalEntries.isEmpty()) {
      llmsTxt.append("\n## Optional\n\n");
      for (ApiCatalogEntry entry : additionalEntries) {
        llmsTxt
            .append("- [")
            .append(singleLine(entry.getTitle().orElse(entry.getId())))
            .append("](")
            .append(entry.getLandingPageUri())
            .append(')');
        entry
            .getDescription()
            .filter(entryDescription -> !entryDescription.isBlank())
            .ifPresent(
                entryDescription ->
                    llmsTxt.append(": ").append(singleLine(toMarkdown(entryDescription))));
        llmsTxt.append('\n');
      }
    }

    return llmsTxt.toString();
  }

  /** The standards that the API implements with their parts, OGC API standards first. */
  private Map<String, Set<Integer>> getStandards(OgcApiDataV2 api) {
    Map<String, Set<Integer>> standards =
        new TreeMap<>(
            Comparator.comparing((String name) -> !name.startsWith(OGC_API))
                .thenComparing(Comparator.naturalOrder()));
    extensionRegistry.getExtensionsForType(ConformanceClass.class).stream()
        .filter(conformanceClass -> conformanceClass.isEnabledForApi(api))
        .flatMap(conformanceClass -> conformanceClass.getConformanceClassUris(api).stream())
        .map(CONFORMANCE_CLASS::matcher)
        .filter(Matcher::matches)
        .forEach(
            uri -> {
              addStandard(standards, uri.group(1));
              Optional.ofNullable(CO_BRANDED.get(uri.group(1)))
                  .ifPresent(specId -> addStandard(standards, specId));
            });
    return standards;
  }

  /**
   * "ogcapi-features-1" adds part 1 of "OGC API - Features"; a draft without a part number, such as
   * "ogcapi-features-n", adds only the standard. Other ids are named from a table or stay as they
   * are.
   */
  static void addStandard(Map<String, Set<Integer>> standards, String specId) {
    Matcher ogcApi = OGC_API_SPEC.matcher(specId);
    if (!ogcApi.matches()) {
      standards.computeIfAbsent(
          OTHER_STANDARDS.getOrDefault(specId, specId), name -> new TreeSet<>());
      return;
    }
    String name =
        OGC_API
            + Arrays.stream(ogcApi.group(1).split("-"))
                .map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1))
                .collect(Collectors.joining(" "));
    Set<Integer> parts = standards.computeIfAbsent(name, key -> new TreeSet<>());
    if (ogcApi.group(2) != null && !"n".equals(ogcApi.group(2))) {
      parts.add(Integer.parseInt(ogcApi.group(2)));
    }
  }

  static String formatStandards(Map<String, Set<Integer>> standards) {
    return standards.entrySet().stream()
        .map(
            standard ->
                switch (standard.getValue().size()) {
                  case 0 -> standard.getKey();
                  case 1 ->
                      standard.getKey() + " (Part " + standard.getValue().iterator().next() + ")";
                  default ->
                      standard.getKey()
                          + " (Parts "
                          + standard.getValue().stream()
                              .map(String::valueOf)
                              .collect(Collectors.joining(", "))
                          + ")";
                })
        .collect(Collectors.joining(", "));
  }

  private static void appendCollections(StringBuilder llmsTxt, OgcApiDataV2 api, URI landingPage) {
    List<FeatureTypeConfigurationOgcApi> collections =
        api.getCollections().values().stream()
            .filter(FeatureTypeConfigurationOgcApi::getEnabled)
            .toList();
    if (collections.isEmpty()) {
      return;
    }

    llmsTxt.append("\n### Collections\n\n");
    collections.stream()
        .limit(MAX_COLLECTIONS)
        .forEach(
            collection -> {
              llmsTxt
                  .append("- [")
                  .append(singleLine(collection.getLabel()))
                  .append("](")
                  .append(landingPage)
                  .append("/collections/")
                  .append(collection.getId())
                  .append(')');
              collection
                  .getDescription()
                  .map(LlmsTxt::toMarkdown)
                  .map(LlmsTxt::firstSentence)
                  .filter(sentence -> !sentence.isBlank())
                  .ifPresent(sentence -> llmsTxt.append(": ").append(sentence));
              llmsTxt.append('\n');
            });
    if (collections.size() > MAX_COLLECTIONS) {
      llmsTxt
          .append("- [All ")
          .append(collections.size())
          .append(" collections](")
          .append(landingPage)
          .append("/collections)\n");
    }
  }

  /** The first sentence of a description, at most 200 characters. */
  static String firstSentence(String description) {
    String text = singleLine(description);
    Matcher end = SENTENCE_END.matcher(text);
    if (end.find()) {
      text = text.substring(0, end.start() + 1);
    }
    return text.length() <= MAX_DESCRIPTION
        ? text
        : text.substring(0, MAX_DESCRIPTION - 1).trim() + "…";
  }

  /**
   * Descriptions may contain HTML: links become Markdown links, paragraphs and line breaks become
   * line breaks, other tags are removed.
   */
  static String toMarkdown(String text) {
    String markdown = HTML_LINK.matcher(text).replaceAll("[$2]($1)");
    markdown = HTML_LINE_BREAK.matcher(markdown).replaceAll("\n");
    markdown = HTML_PARAGRAPH.matcher(markdown).replaceAll("\n\n");
    markdown = HTML_TAG.matcher(markdown).replaceAll("");
    markdown =
        markdown
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&amp;", "&");
    return markdown.replaceAll("[ \\t]*\n[ \\t]*", "\n").replaceAll("\n{3,}", "\n\n").trim();
  }

  private static String singleLine(String text) {
    return text.trim().replaceAll("\\s*\\n\\s*", " ");
  }
}
