/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.markdown.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.foundation.domain.ApiBuildingBlock;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.markdown.domain.ImmutableMarkdownConfiguration;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * @title Markdown
 * @langEn Markdown encoding of the API overview, the landing page, the conformance declaration, the
 *     API definition and the collections, a compact representation for agents.
 * @langDe Markdown-Kodierung der API-Übersicht, der Landing Page, der Konformitätserklärung, der
 *     API-Definition und der Collections, eine kompakte Darstellung für Agenten.
 * @scopeEn The representation (`text/markdown`, `f=md`) contains what an agent needs to use the
 *     API: titles, descriptions, the implemented standards, extents, links and short hints how to
 *     query the data, without the markup of HTML or the structure of JSON. Clients that accept any
 *     media type still receive HTML or JSON; Markdown is only returned if it is requested
 *     explicitly.
 *     <p>The API overview in Markdown is the same text as `/llms.txt` of the building block
 *     [Discovery](discovery.md), restricted to the APIs that the user may see. Whether Markdown is
 *     offered on the API overview is decided by the defaults of this building block.
 *     <p>The API definition in Markdown is a summary of the OpenAPI definition: the operations by
 *     tag with their parameters, and each parameter once with its type, description and allowed
 *     values. The resources of the collections are listed once with `{collectionId}`. A collection
 *     lists its queryables, if the building block [Queryables](queryables.md) is enabled.
 * @scopeDe Die Darstellung (`text/markdown`, `f=md`) enthält, was ein Agent zur Nutzung der API
 *     braucht: Titel, Beschreibungen, die implementierten Standards, Ausdehnungen, Links und kurze
 *     Hinweise zur Abfrage der Daten, ohne das Markup von HTML oder die Struktur von JSON. Clients,
 *     die jeden Medientyp akzeptieren, erhalten weiterhin HTML oder JSON; Markdown wird nur
 *     geliefert, wenn es ausdrücklich angefordert wird.
 *     <p>Die API-Übersicht in Markdown ist derselbe Text wie `/llms.txt` des Bausteins
 *     [Discovery](discovery.md), beschränkt auf die APIs, die der Nutzer sehen darf. Ob die
 *     API-Übersicht Markdown anbietet, bestimmen die Voreinstellungen dieses Bausteins.
 *     <p>Die API-Definition in Markdown ist eine Zusammenfassung der OpenAPI-Definition: die
 *     Operationen nach Tag mit ihren Parametern, und jeder Parameter einmal mit seinem Typ, seiner
 *     Beschreibung und den zulässigen Werten. Die Ressourcen der Collections werden einmal mit
 *     `{collectionId}` aufgeführt. Eine Collection führt ihre Queryables auf, sofern der Baustein
 *     [Queryables](queryables.md) aktiviert ist.
 * @limitationsEn Only the resources *API Overview*, *Landing Page*, *Conformance Declaration*, *API
 *     Definition*, *Feature Collections* and *Feature Collection* support Markdown. Error responses
 *     are JSON or HTML.
 * @limitationsDe Nur die Ressourcen *API-Übersicht*, *Landing Page*, *Conformance Declaration*,
 *     *API-Definition*, *Feature Collections* und *Feature Collection* unterstützen Markdown.
 *     Fehlerantworten sind JSON oder HTML.
 * @ref:cfg {@link de.ii.ogcapi.markdown.domain.MarkdownConfiguration}
 * @ref:cfgProperties {@link de.ii.ogcapi.markdown.domain.ImmutableMarkdownConfiguration}
 */
@Singleton
@AutoBind
public class MarkdownBuildingBlock implements ApiBuildingBlock {

  @Inject
  public MarkdownBuildingBlock() {}

  @Override
  public ExtensionConfiguration getDefaultConfiguration() {
    return new ImmutableMarkdownConfiguration.Builder().enabled(false).build();
  }
}
