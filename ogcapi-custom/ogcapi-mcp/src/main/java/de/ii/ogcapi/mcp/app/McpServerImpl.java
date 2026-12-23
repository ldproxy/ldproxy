/*
 * Copyright 2022 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.app;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.features.core.domain.FeaturesCoreConfiguration;
import de.ii.ogcapi.features.core.domain.FeaturesCoreProviders;
import de.ii.ogcapi.features.core.domain.FeaturesCoreQueriesHandler;
import de.ii.ogcapi.features.core.domain.FeaturesQuery;
import de.ii.ogcapi.features.search.domain.SearchConfiguration;
import de.ii.ogcapi.features.search.domain.SearchQueriesHandler;
import de.ii.ogcapi.features.search.domain.StoredQueryRepository;
import de.ii.ogcapi.foundation.domain.ApiExtensionHealth;
import de.ii.ogcapi.foundation.domain.ApiMetadata;
import de.ii.ogcapi.foundation.domain.ApiRequestAuthorizer;
import de.ii.ogcapi.foundation.domain.ApiRequestContext;
import de.ii.ogcapi.foundation.domain.EndpointExtension;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionRegistry;
import de.ii.ogcapi.foundation.domain.OgcApi;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.mcp.domain.ImmutableMcpSchema;
import de.ii.ogcapi.mcp.domain.McpConfiguration;
import de.ii.ogcapi.mcp.domain.McpSchema;
import de.ii.ogcapi.mcp.domain.McpServer;
import de.ii.ogcapi.mcp.domain.McpTool;
import de.ii.ogcapi.processes.domain.ProcessesCoreConfiguration;
import de.ii.ogcapi.processes.domain.ProcessesExecutor;
import de.ii.ogcapi.processes.domain.model.ProcessRepository;
import de.ii.xtraplatform.base.domain.AppContext;
import de.ii.xtraplatform.base.domain.AppLifeCycle;
import de.ii.xtraplatform.base.domain.Jackson;
import de.ii.xtraplatform.base.domain.LogContext;
import de.ii.xtraplatform.base.domain.resiliency.VolatileUnavailableException;
import de.ii.xtraplatform.blobs.domain.ResourceStore;
import de.ii.xtraplatform.cql.domain.Cql;
import de.ii.xtraplatform.web.domain.URICustomizer;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.json.schema.JsonSchemaValidator;
import io.modelcontextprotocol.json.schema.JsonSchemaValidator.ValidationResponse;
import io.modelcontextprotocol.json.schema.jackson2.DefaultJsonSchemaValidator;
import io.modelcontextprotocol.modern.server.transport.HttpServletMcpTransport;
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpStatelessSyncServer;
import io.modelcontextprotocol.server.McpTransportContextExtractor;
import io.modelcontextprotocol.server.transport.DefaultServerTransportSecurityValidator;
import io.modelcontextprotocol.server.transport.HttpServletStatelessServerTransport;
import io.modelcontextprotocol.server.transport.ServerHttpHeaderValidator;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import io.modelcontextprotocol.spec.McpSchema.ResourceLink;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import io.modelcontextprotocol.spec.McpSchema.ToolAnnotations;
import io.modelcontextprotocol.spec.McpStatelessServerTransport;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.media.Schema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response.Status.Family;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
@AutoBind
public class McpServerImpl implements McpServer, AppLifeCycle {

  private static final Logger LOGGER = LoggerFactory.getLogger(McpServerImpl.class);
  private static final Set<String> KEPT_RELS = Set.of("self", "next", "prev");
  private static final String HTML = "text/html";
  // the building blocks with the endpoints that the tools are derived from
  private static final Set<Class<? extends ExtensionConfiguration>> TOOL_BUILDING_BLOCKS =
      Set.of(
          FeaturesCoreConfiguration.class,
          SearchConfiguration.class,
          ProcessesCoreConfiguration.class);

  private final Map<String, McpSchema> schemas = new ConcurrentHashMap<>();
  private final ExtensionRegistry extensionRegistry;
  private final ObjectMapper objectMapper;
  private final ObjectMapper mcpObjectMapper;
  private final Map<String, McpEraRouter> servers = new ConcurrentHashMap<>();
  // the order of the sources is the order of the tools
  private final List<McpToolSource> toolSources;

  @Inject
  public McpServerImpl(
      AppContext appContext,
      Jackson jackson,
      ExtensionRegistry extensionRegistry,
      StoredQueryRepository storedQueryRepository,
      FeaturesCoreProviders providers,
      FeaturesQuery ogcApiFeaturesQuery,
      FeaturesCoreQueriesHandler featuresCoreQueriesHandler,
      SearchQueriesHandler searchQueriesHandler,
      Cql cql,
      ProcessRepository processRepository,
      ProcessesExecutor processesExecutor,
      ApiRequestAuthorizer apiRequestAuthorizer,
      ResourceStore resourceStore) {
    this.extensionRegistry = extensionRegistry;
    this.objectMapper = jackson.getDefaultObjectMapper();
    this.mcpObjectMapper = mcpObjectMapper(objectMapper);
    this.toolSources =
        List.of(
            // the skills first: they say how to use the other tools
            new McpToolsSkills(resourceStore),
            new McpToolsCollections(
                appContext,
                extensionRegistry,
                providers,
                ogcApiFeaturesQuery,
                featuresCoreQueriesHandler,
                apiRequestAuthorizer,
                mcpObjectMapper),
            new McpToolsStoredQueries(
                appContext,
                extensionRegistry,
                storedQueryRepository,
                providers,
                searchQueriesHandler,
                cql,
                apiRequestAuthorizer,
                mcpObjectMapper),
            new McpToolsProcesses(
                appContext,
                extensionRegistry,
                processRepository,
                processesExecutor,
                apiRequestAuthorizer,
                objectMapper));
  }

  @Override
  public HttpServlet getServlet(OgcApi api) {
    String cacheKey = getCacheKey(servers, api);
    McpEraRouter current = servers.get(cacheKey);
    if (Objects.nonNull(current)) {
      return current;
    }
    removeOutdated(servers, api.getId(), cacheKey, McpEraRouter::close);

    return servers.computeIfAbsent(
        cacheKey,
        key -> {
          McpJsonMapper jsonMapper = new JacksonMcpJsonMapper(mcpObjectMapper);
          JsonSchemaValidator jsonSchemaValidator = new DefaultJsonSchemaValidator(objectMapper);
          McpTransportContextExtractor<HttpServletRequest> contextExtractor =
              request ->
                  request.getAttribute(McpServer.REQUEST_CONTEXT)
                          instanceof ApiRequestContext requestContext
                      ? McpTransportContext.create(
                          Map.of(McpServer.REQUEST_CONTEXT, requestContext))
                      : McpTransportContext.EMPTY;
          ServerHttpHeaderValidator originValidator =
              originValidator(
                  api.getData()
                      .getExtension(McpConfiguration.class)
                      .map(McpConfiguration::getAllowedOrigins)
                      .orElse(List.of()),
                  api.getUri());
          HttpServletStatelessServerTransport transport =
              HttpServletStatelessServerTransport.builder()
                  .jsonMapper(jsonMapper)
                  .messageEndpoint("/mcp")
                  .contextExtractor(contextExtractor)
                  .httpHeaderValidator(originValidator)
                  .build();
          List<AvailableTool> tools;
          try {
            tools = availableTools(api, jsonSchemaValidator);
          } catch (IOException e) {
            throw new IllegalStateException(e);
          }
          ToolCaller toolCaller = toolCaller(api);
          createServer(api, transport, jsonMapper, jsonSchemaValidator, tools, toolCaller);
          HttpServletMcpTransport modernTransport =
              McpModernServer.create(
                  serverInfo(api.getData(), api.getUri()),
                  instructions(api.getData(), skillTools(tools)),
                  tools,
                  toolCaller,
                  jsonMapper,
                  jsonSchemaValidator,
                  contextExtractor,
                  originValidator);

          return new McpEraRouter(transport, modernTransport);
        });
  }

  // the web pages whose scripts may use the MCP endpoint: those of the API itself and the
  // configured ones; a request from another web page is rejected, as MCP requires to protect
  // against DNS rebinding, while a request without the header Origin, from a client that is not a
  // web page, is not affected
  static ServerHttpHeaderValidator originValidator(List<String> allowedOrigins, URI apiUri) {
    if (allowedOrigins.contains("*")) {
      return ServerHttpHeaderValidator.NOOP;
    }
    return DefaultServerTransportSecurityValidator.builder()
        .allowedOrigins(
            Stream.concat(Stream.of(origin(apiUri)), allowedOrigins.stream()).distinct().toList())
        .build();
  }

  // the origin as a browser sends it: scheme and host in lower case, the port only if it is not
  // the default port of the scheme
  static String origin(URI uri) {
    String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
    String host = uri.getHost().toLowerCase(Locale.ROOT);
    int port = uri.getPort();
    boolean defaultPort =
        port == -1 || "http".equals(scheme) && port == 80 || "https".equals(scheme) && port == 443;
    return defaultPort ? scheme + "://" + host : scheme + "://" + host + ":" + port;
  }

  // a tool that is offered by the servers of both protocol eras
  record AvailableTool(
      McpTool tool,
      McpToolSource source,
      Map<String, Object> inputSchema,
      Map<String, Object> outputSchema) {}

  // the result of a tool call, independent of the protocol era; structuredContent is null for an
  // error
  record ToolCallResult(
      String text,
      boolean isError,
      Map<String, Object> structuredContent,
      Optional<ResourceLink> resourceLink) {}

  @FunctionalInterface
  interface ToolCaller {
    ToolCallResult call(
        AvailableTool tool, Map<String, Object> arguments, McpTransportContext context);
  }

  // the protocol versions are a property of the transports, not of an API, so a transport that
  // serves no requests answers without building the tools of an API; the versions of the modern
  // era follow those of the legacy era
  @Override
  public List<String> getProtocolVersions() {
    return protocolVersions(objectMapper);
  }

  static List<String> protocolVersions(ObjectMapper objectMapper) {
    return Stream.concat(
            HttpServletStatelessServerTransport.builder()
                .jsonMapper(new JacksonMcpJsonMapper(objectMapper))
                .messageEndpoint("/mcp")
                .build()
                .protocolVersions()
                .stream(),
            McpModernServer.SUPPORTED_VERSIONS.stream())
        .distinct()
        .toList();
  }

  // the transport writes an error of a request as an McpError, which is an exception; without a
  // serializer, the response would contain the stack trace, so only the JSON-RPC error is written
  // the mapper for the messages and tool results: the null values in a tool result are kept, for
  // example the geometry of a feature without geometry, which GeoJSON requires; the messages of the
  // SDK set their own inclusion; without indentation, as a tool result is sent twice (as text and
  // as structured content) and indentation would make large results about a third larger
  static ObjectMapper mcpObjectMapper(ObjectMapper objectMapper) {
    return withMcpErrorSerializer(objectMapper)
        .disable(SerializationFeature.INDENT_OUTPUT)
        .setDefaultPropertyInclusion(JsonInclude.Value.construct(Include.ALWAYS, Include.ALWAYS));
  }

  static ObjectMapper withMcpErrorSerializer(ObjectMapper objectMapper) {
    return objectMapper
        .copy()
        .registerModule(
            new SimpleModule()
                .addSerializer(
                    McpError.class,
                    new StdSerializer<>(McpError.class) {
                      @Override
                      public void serialize(
                          McpError error, JsonGenerator gen, SerializerProvider provider)
                          throws IOException {
                        gen.writeStartObject();
                        gen.writeStringField(
                            "jsonrpc", io.modelcontextprotocol.spec.McpSchema.JSONRPC_VERSION);
                        gen.writeNullField("id");
                        gen.writeFieldName("error");
                        provider.defaultSerializeValue(error.getJsonRpcError(), gen);
                        gen.writeEndObject();
                      }
                    }));
  }

  private List<AvailableTool> availableTools(OgcApi api, JsonSchemaValidator jsonSchemaValidator)
      throws IOException {
    McpSchema mcpSchema = getSchema(api);
    List<AvailableTool> tools = new ArrayList<>();

    for (McpTool tool : mcpSchema.getTools()) {
      Map<String, Object> inputSchema = toMap(tool.getInputSchema());
      Map<String, Object> outputSchema = toMap(tool.getOutputSchema());

      // the SDK rejects the whole server if a single tool schema is invalid
      Optional<String> schemaError =
          Stream.of(inputSchema, outputSchema)
              .map(jsonSchemaValidator::validateSchema)
              .filter(response -> !response.valid())
              .map(ValidationResponse::errorMessage)
              .findFirst();
      if (schemaError.isPresent()) {
        LOGGER.warn(
            "MCP tool '{}' of API '{}' is not available, its schema is not a valid JSON Schema"
                + " 2020-12 document: {}",
            tool.getId(),
            api.getId(),
            schemaError.get());
        continue;
      }

      Optional<McpToolSource> source = toolSource(tool);
      if (source.isEmpty()) {
        LOGGER.warn("MCP tool '{}' of API '{}' has no source", tool.getId(), api.getId());
        continue;
      }

      tools.add(new AvailableTool(tool, source.get(), inputSchema, outputSchema));
    }

    return tools;
  }

  // the call of a tool, the same for both protocol eras
  private ToolCaller toolCaller(OgcApi api) {
    Optional<Integer> maxResultSize =
        api.getData()
            .getExtension(McpConfiguration.class)
            .flatMap(McpConfiguration::getMaxResultSize);

    return (available, arguments, context) -> {
      McpTool tool = available.tool();
      try {
        Map<String, Object> result =
            available.source().call(api, tool, arguments, mcpRequest(context));
        String text = mcpObjectMapper.writeValueAsString(result);
        Optional<Integer> maximumPageSize =
            available.source().getMaximumLimit(api, tool, arguments);
        Optional<String> tooLarge =
            tooLarge(tool, result, text.length(), maxResultSize, maximumPageSize);
        if (tooLarge.isPresent()) {
          if (LOGGER.isDebugEnabled()) {
            LOGGER.debug(
                "Result of MCP tool '{}' not returned, {} characters exceed the limit of {}",
                tool.getId(),
                text.length(),
                maxResultSize.get());
          }
          return new ToolCallResult(
              tooLarge.get(),
              true,
              null,
              oneDocument(result, maximumPageSize).flatMap(uri -> resourceLink(tool, result, uri)));
        }
        return new ToolCallResult(text, false, result, resourceLink(tool, result));
      } catch (Throwable e) {
        return new ToolCallResult(toolError(tool.getId(), e), true, null, Optional.empty());
      }
    };
  }

  private static CallToolResult toLegacyResult(ToolCallResult result) {
    CallToolResult.Builder builder =
        CallToolResult.builder().addTextContent(result.text()).isError(result.isError());
    if (Objects.nonNull(result.structuredContent())) {
      builder.structuredContent(result.structuredContent());
    }
    result.resourceLink().ifPresent(builder::addContent);
    return builder.build();
  }

  private McpStatelessSyncServer createServer(
      OgcApi api,
      McpStatelessServerTransport transport,
      McpJsonMapper jsonMapper,
      JsonSchemaValidator jsonSchemaValidator,
      List<AvailableTool> tools,
      ToolCaller toolCaller) {
    List<SyncToolSpecification> toolSpecifications =
        tools.stream()
            .map(
                available ->
                    new SyncToolSpecification(
                        Tool.builder(available.tool().getId(), available.inputSchema())
                            .title(available.tool().getName())
                            .description(available.tool().getDescription())
                            .outputSchema(available.outputSchema())
                            .annotations(annotations(available.tool()))
                            .build(),
                        (context, request) ->
                            toLegacyResult(
                                toolCaller.call(
                                    available,
                                    Objects.requireNonNullElse(request.arguments(), Map.of()),
                                    context))))
            .toList();

    return io.modelcontextprotocol.server.McpServer.sync(transport)
        .serverInfo(serverInfo(api.getData(), api.getUri()))
        .instructions(instructions(api.getData(), skillTools(tools)))
        .capabilities(ServerCapabilities.builder().tools(true).build())
        .jsonMapper(jsonMapper)
        .jsonSchemaValidator(jsonSchemaValidator)
        // tool names are derived from collection and query ids, which are not restricted to the
        // characters recommended by MCP; warn instead of failing the server
        .strictToolNameValidation(false)
        .tools(toolSpecifications)
        .build();
  }

  private Optional<McpToolSource> toolSource(McpTool tool) {
    return toolSources.stream()
        .filter(source -> tool.getId().startsWith(source.getPrefix()))
        .findFirst();
  }

  // the tools of features and stored queries only read data; for other tools, such as a process,
  // the effects are unknown, the hints are left to their defaults
  private static ToolAnnotations annotations(McpTool tool) {
    return tool.isReadOnly()
        ? new ToolAnnotations(tool.getName(), true, false, true, false, false)
        : new ToolAnnotations(tool.getName(), null, null, null, null, null);
  }

  // the server is the API, not the software: a client sees which API it is connected to and which
  // version of it, the version is the one in the OpenAPI definition, with the same default; name
  // and version are those of the server card, which a client compares with them
  static Implementation serverInfo(OgcApiDataV2 apiData, URI landingPage) {
    return new Implementation(
        McpServerCard.getName(apiData, landingPage),
        apiData.getLabel(),
        McpServerCard.getVersion(apiData),
        null,
        null,
        landingPage.toString());
  }

  // the background shared by all tools, the tool descriptions start with what the tool is for; the
  // server information does not reach the model, so a configured version is also stated here
  static String instructions(OgcApiDataV2 apiData) {
    return instructions(apiData, List.of());
  }

  // the skills are named once, as further guidance, not as a first step: reading a skill costs a
  // model round trip that re-reads the whole context, the key hints belong in the API description
  static String instructions(OgcApiDataV2 apiData, List<String> skillTools) {
    String instructions =
        apiData
            .getDescription()
            .map(description -> apiData.getLabel() + ": " + description)
            .orElse(apiData.getLabel());

    if (!skillTools.isEmpty()) {
      instructions +=
          String.format(
              "\n\nFurther guidance for this API is available with the tool%s %s: which tool"
                  + " answers which question, what the values mean and what to watch out for.",
              skillTools.size() > 1 ? "s" : "", String.join(", ", skillTools));
    }

    String withSkills = instructions;
    return apiVersion(apiData)
        .map(version -> withSkills + "\n\nVersion of the API: " + version)
        .orElse(withSkills);
  }

  private static List<String> skillTools(List<AvailableTool> tools) {
    return tools.stream()
        .map(available -> available.tool().getId())
        .filter(id -> id.startsWith(McpToolsSkills.PREFIX))
        .toList();
  }

  private static Optional<String> apiVersion(OgcApiDataV2 apiData) {
    return apiData.getMetadata().flatMap(ApiMetadata::getVersion);
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> toMap(Schema<?> schema) throws IOException {
    return McpSchemaVersions.toJsonSchema2020(
        objectMapper.readValue(Json.pretty(schema), Map.class));
  }

  private static Optional<ApiRequestContext> mcpRequest(McpTransportContext context) {
    return context.get(McpServer.REQUEST_CONTEXT) instanceof ApiRequestContext requestContext
        ? Optional.of(requestContext)
        : Optional.empty();
  }

  // like the API, the message of an invalid argument includes the reason, which is often in the
  // cause, for example the error of the CQL2 parser for an invalid filter
  private static String argumentErrorMessage(Throwable error) {
    String message = error.getMessage();
    Throwable cause = error.getCause();
    if (error instanceof IllegalArgumentException
        && Objects.nonNull(cause)
        && cause != error
        && Objects.nonNull(cause.getMessage())
        && (Objects.isNull(message) || !message.contains(cause.getMessage()))) {
      return Objects.isNull(message)
          ? cause.getMessage()
          : String.format("%s: %s", message, cause.getMessage());
    }
    return message;
  }

  // the error of a tool call as the model sees it: the message of an error in the arguments, so the
  // call can be corrected; for an error of the server only that it is one, like the API does, since
  // its message (for example of the database) does not help the client and may disclose internals
  static String toolError(String toolId, Throwable error) {
    String prefix = "Error executing tool '" + toolId + "': ";
    for (Throwable e = error; Objects.nonNull(e); e = e.getCause() == e ? null : e.getCause()) {
      if (e instanceof IllegalArgumentException
          || e instanceof WebApplicationException webError
              && webError.getResponse().getStatusInfo().getFamily() == Family.CLIENT_ERROR) {
        // an error in the request, not of the server: like the API, only the message, without the
        // stacktrace that LogContext would log regardless of the level
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug("Error in the call of MCP tool '{}': {}", toolId, e.getMessage());
        }
        return prefix + argumentErrorMessage(e);
      }
      if (e instanceof VolatileUnavailableException) {
        LogContext.errorAsWarn(LOGGER, error, "Error executing MCP tool '{}'", toolId);
        return prefix + "the data is currently not available. Please try again later.";
      }
    }
    long id = ThreadLocalRandom.current().nextLong();
    LogContext.error(
        LOGGER,
        error,
        "Error executing MCP tool '{}', error ID {}",
        toolId,
        String.format("%016x", id));
    return prefix
        + String.format(
            "an error of the server, not caused by the arguments of the call; it has been logged"
                + " (error ID %016x). The data may be temporarily unavailable, trying again later"
                + " may help.",
            id);
  }

  // a result above the configured size would fill the context of the model, or exceed it, so the
  // call fails instead with a message the model can act on: how large the result is, how to ask for
  // less, when paging makes sense, and where all objects are in one document, for a client that can
  // load it without the model, for example on a map
  static Optional<String> tooLarge(
      McpTool tool,
      Map<String, Object> result,
      int size,
      Optional<Integer> maxResultSize,
      Optional<Integer> maximumPageSize) {
    if (maxResultSize.isEmpty() || size <= maxResultSize.get()) {
      return Optional.empty();
    }
    Optional<Integer> features =
        result.get("features") instanceof List<?> list
            ? Optional.of(list.size())
            : Optional.empty();
    Optional<Long> numberMatched =
        result.get("numberMatched") instanceof Number number
            ? Optional.of(number.longValue())
            : Optional.empty();
    return Optional.of(
        "Error executing tool '"
            + tool.getId()
            + "': the result has "
            + size
            + " characters"
            + features.map(n -> " (" + n + " features)").orElse("")
            + ", more than the "
            + maxResultSize.get()
            + " characters this server returns. Ask for less: leave out properties that are not"
            + " needed, especially the geometry, or select a smaller area or fewer objects. For"
            + " counts, sums or a distribution over an area, use a tool that aggregates, if there is"
            + " one."
            + features
                .filter(n -> n > 0 && hasArgument(tool, "limit"))
                .map(
                    n ->
                        paging(
                            tool,
                            n,
                            size,
                            maxResultSize.get(),
                            numberMatched.or(
                                () -> isPaged(result) ? Optional.empty() : Optional.of((long) n))))
                .orElse("")
            + oneDocument(result, maximumPageSize)
                .map(uri -> loading(uri, result, maximumPageSize, numberMatched))
                .orElse(""));
  }

  // the share of the maximum size that a page of a result should take, so that paging does not
  // fill the context of the model
  private static final int SMALL_PAGE_SHARE = 10;

  // a model that needs only the first objects can ask for a small limit; if the tool pages, the
  // number of calls it would take to read all objects shows that this is not the way to read all
  // of them; without numberMatched, the number of objects is known only if the result is complete
  private static String paging(
      McpTool tool, int features, int size, int maxResultSize, Optional<Long> objects) {
    int limit = (int) Math.max(1, (long) features * maxResultSize / SMALL_PAGE_SHARE / size);
    long all = objects.orElse((long) features);
    return " If only the first objects are needed"
        + (hasArgument(tool, "sortby") ? ", for example sorted with sortby," : ",")
        + " use a small limit, such as "
        + limit
        + (hasArgument(tool, "offset")
            ? "; reading all "
                + (objects.isPresent() ? "" : "of at least ")
                + all
                + " objects that way would take "
                + (all + limit - 1) / limit
                + " calls, so do not page through all of them."
            : ".");
  }

  private static boolean hasArgument(McpTool tool, String name) {
    return Objects.nonNull(tool.getInputSchema().getProperties())
        && tool.getInputSchema().getProperties().containsKey(name);
  }

  private static String loading(
      String uri,
      Map<String, Object> result,
      Optional<Integer> maximumPageSize,
      Optional<Long> numberMatched) {
    String client =
        "; a client can load it from there directly, for example to show it on a map, without"
            + " passing it through the model.";
    if (!isPaged(result) || maximumPageSize.isEmpty()) {
      return isPaged(result)
          ? " This page of the result is available at "
              + uri
              + ", the other pages through the links \"next\" and \"prev\" of each page"
              + client
          : " The complete result is available at " + uri + client;
    }
    if (numberMatched.isEmpty()) {
      return " The result, up to "
          + maximumPageSize.get()
          + " objects, is available in one document at "
          + uri
          + client;
    }
    if (numberMatched.get() > maximumPageSize.get()) {
      return " Only the first "
          + maximumPageSize.get()
          + " of the "
          + numberMatched.get()
          + " objects are available in one document, at "
          + uri
          + "; to show all of them, for example on a map, select a smaller area or fewer objects.";
    }
    return " All "
        + numberMatched.get()
        + " objects are available in one document at "
        + uri
        + client;
  }

  // a result is one page of several when it links a next or a previous page
  private static boolean isPaged(Map<String, Object> result) {
    return result.get("links") instanceof List<?> links
        && links.stream()
            .anyMatch(
                link ->
                    link instanceof Map<?, ?> map
                        && ("next".equals(map.get("rel")) || "prev".equals(map.get("rel"))));
  }

  // the result in the HTTP API as one document: the result of the call, or, if it is one page of
  // several, the first page with the most objects a request returns, since a client such as a map
  // loads one document and does not follow the links to other pages; the page of the call, if the
  // request does not have the parameter limit, since the API rejects unknown parameters
  static Optional<String> oneDocument(
      Map<String, Object> result, Optional<Integer> maximumPageSize) {
    return selfLink(result)
        .map(link -> (String) link.get("href"))
        .map(
            href ->
                isPaged(result) && maximumPageSize.isPresent()
                    ? new URICustomizer(URI.create(href))
                        .removeParameters("offset", "limit")
                        .ensureParameter("limit", String.valueOf(maximumPageSize.get()))
                        .toString()
                    : href);
  }

  // of the links in a response, a client of a tool needs those to other pages and those to the same
  // result in the HTTP API: as data, for a client that downloads the result instead of reading it,
  // and as HTML, for the person, who can open it on a map; a model cannot follow a link, so the
  // offset of the next page is also stated as nextOffset, at the start of the result (see
  // McpToolUtils.PAGING_HINT); the links of the features are left out
  static Map<String, Object> forToolResult(Map<String, Object> result) {
    List<?> keptLinks =
        result.get("links") instanceof List<?> links
            ? links.stream().filter(McpServerImpl::isKeptLink).toList()
            : List.of();
    Optional<Long> nextOffset =
        keptLinks.stream()
            .map(link -> (Map<?, ?>) link)
            .filter(link -> "next".equals(link.get("rel")) && link.get("href") instanceof String)
            .flatMap(
                link ->
                    new URICustomizer(URI.create((String) link.get("href")))
                        .getQueryParams().stream()
                            .filter(param -> "offset".equals(param.getName()))
                            .map(param -> Long.parseLong(param.getValue())))
            .findFirst();

    Map<String, Object> forTool = new LinkedHashMap<>();
    result.forEach(
        (key, value) -> {
          if ("links".equals(key)) {
            if (!keptLinks.isEmpty()) {
              forTool.put(key, keptLinks);
            }
          } else if ("features".equals(key) && value instanceof List<?> features) {
            forTool.put(key, features.stream().map(McpServerImpl::withoutLinks).toList());
          } else {
            forTool.put(key, value);
          }
          if ("type".equals(key)) {
            nextOffset.ifPresent(offset -> forTool.put("nextOffset", offset));
          }
        });
    return forTool;
  }

  private static boolean isKeptLink(Object link) {
    return link instanceof Map<?, ?> map
        && (KEPT_RELS.contains(map.get("rel"))
            || "alternate".equals(map.get("rel")) && HTML.equals(map.get("type")));
  }

  // the result of the call in the HTTP API as a resource the client can read or store, for example
  // as a file, so that the data can be processed without copying it from the text content
  static Optional<ResourceLink> resourceLink(McpTool tool, Map<String, Object> result) {
    return selfLink(result).flatMap(link -> resourceLink(tool, result, (String) link.get("href")));
  }

  static Optional<ResourceLink> resourceLink(McpTool tool, Map<String, Object> result, String uri) {
    return selfLink(result)
        .map(
            link ->
                ResourceLink.builder()
                    .name(tool.getId())
                    .title(tool.getName())
                    .uri(uri)
                    .mimeType(link.get("type") instanceof String type ? type : null)
                    .description(
                        "The result of this call from the HTTP API, for example to save it as"
                            + " a file or to show it on a map; it includes the properties that the"
                            + " API returns by default, for example the geometry, unless the call"
                            + " selected the properties.")
                    .build());
  }

  private static Optional<Map<?, ?>> selfLink(Map<String, Object> result) {
    return result.get("links") instanceof List<?> links
        ? links.stream()
            .filter(link -> link instanceof Map<?, ?> map && "self".equals(map.get("rel")))
            .<Map<?, ?>>map(link -> (Map<?, ?>) link)
            .filter(link -> link.get("href") instanceof String)
            .findFirst()
        : Optional.empty();
  }

  private static Object withoutLinks(Object feature) {
    if (!(feature instanceof Map<?, ?> map) || !map.containsKey("links")) {
      return feature;
    }
    Map<Object, Object> copy = new LinkedHashMap<>(map);
    copy.remove("links");
    return copy;
  }

  @Override
  public void onStop() {
    servers.values().forEach(McpEraRouter::close);

    AppLifeCycle.super.onStop();
  }

  @Override
  public McpSchema getSchema(OgcApi api) {
    OgcApiDataV2 apiData = api.getData();
    String cacheKey = getCacheKey(schemas, api);

    if (!schemas.containsKey(cacheKey)) {
      removeOutdated(schemas, apiData.getId(), cacheKey, schema -> {});
      LOGGER.debug("Creating MCP schema for API {}", apiData.getId());

      McpConfiguration mcpConfiguration =
          apiData.getExtension(McpConfiguration.class).orElseThrow();

      schemas.put(
          cacheKey,
          new ImmutableMcpSchema.Builder()
              .addAllTools(
                  toolSources.stream()
                      .flatMap(source -> source.getTools(api, mcpConfiguration).stream())
                      .toList())
              .build());
    }
    return schemas.get(cacheKey);
  }

  // the tools are derived from the API and from values such as the stored queries, which can change
  // without a change of the API, for example when they are reloaded; an endpoint that is not
  // available, for example while its feature provider is starting, has an empty definition, so its
  // tools are missing; such an incomplete state has its own key and is only used until all
  // endpoints
  // are available; the complete state is kept when an endpoint is unavailable later, a call of one
  // of its tools then reports the error
  private String getCacheKey(Map<String, ?> cache, OgcApi api) {
    OgcApiDataV2 apiData = api.getData();
    String completeKey =
        String.format(
            "%s/%s/%s",
            api.getId(),
            apiData.getStableHash(),
            toolSources.stream()
                .map(source -> String.valueOf(source.getFingerprint(api)))
                .collect(Collectors.joining(",")));

    if (cache.containsKey(completeKey)) {
      return completeKey;
    }

    String unavailable =
        extensionRegistry.getExtensionsForType(EndpointExtension.class).stream()
            .filter(
                endpoint ->
                    TOOL_BUILDING_BLOCKS.contains(endpoint.getBuildingBlockConfigurationType()))
            .filter(endpoint -> endpoint.isEnabledForApi(apiData))
            .filter(
                endpoint ->
                    endpoint instanceof ApiExtensionHealth health
                        && !health.getComposedVolatile(apiData).isAvailable())
            .map(endpoint -> endpoint.getClass().getSimpleName())
            .sorted()
            .collect(Collectors.joining(","));

    return unavailable.isEmpty() ? completeKey : completeKey + "/" + unavailable;
  }

  // the server and the schema for a previous state of the API are no longer used
  private static <T> void removeOutdated(
      Map<String, T> cache, String apiId, String cacheKey, Consumer<T> onRemove) {
    cache
        .keySet()
        .removeIf(
            key -> {
              if (key.startsWith(apiId + "/") && !key.equals(cacheKey)) {
                Optional.ofNullable(cache.get(key)).ifPresent(onRemove);
                return true;
              }
              return false;
            });
  }
}
