/*
 * Copyright 2025 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.mcp.domain;

import de.ii.ogcapi.foundation.domain.OgcApi;
import jakarta.servlet.http.HttpServlet;
import java.util.List;

public interface McpServer {

  /** The attribute of the MCP HTTP request with the {@code ApiRequestContext} of the request. */
  String REQUEST_CONTEXT = "ldproxy.mcp.requestContext";

  McpSchema getSchema(OgcApi api);

  HttpServlet getServlet(OgcApi api);

  /**
   * @return the MCP protocol versions that the server endpoint of every API supports
   */
  List<String> getProtocolVersions();
}
