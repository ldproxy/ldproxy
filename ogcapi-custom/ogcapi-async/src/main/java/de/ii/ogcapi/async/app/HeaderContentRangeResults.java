/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.async.app;

import com.github.azahnen.dagger.annotations.AutoBind;
import de.ii.ogcapi.async.domain.AsyncConfiguration;
import de.ii.ogcapi.foundation.domain.ExtensionConfiguration;
import de.ii.ogcapi.foundation.domain.ExternalDocumentation;
import de.ii.ogcapi.foundation.domain.HeaderContentRange;
import de.ii.ogcapi.foundation.domain.OgcApiDataV2;
import de.ii.ogcapi.foundation.domain.SchemaValidator;
import de.ii.ogcapi.foundation.domain.SpecificationMaturity;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;

/** The header `Content-Range` of the stored result document of a job. */
@Singleton
@AutoBind
public class HeaderContentRangeResults extends HeaderContentRange {

  @Inject
  HeaderContentRangeResults(SchemaValidator schemaValidator) {
    super(schemaValidator, "/jobs/{jobId}/results");
  }

  // enabled with any building block that executes requests asynchronously
  @Override
  public boolean isEnabledForApi(OgcApiDataV2 apiData) {
    return AsyncBuildingBlock.isAsyncEnabled(apiData);
  }

  @Override
  public Class<? extends ExtensionConfiguration> getBuildingBlockConfigurationType() {
    return AsyncConfiguration.class;
  }

  @Override
  public Optional<SpecificationMaturity> getSpecificationMaturity() {
    return AsyncBuildingBlock.MATURITY;
  }

  @Override
  public Optional<ExternalDocumentation> getSpecificationRef() {
    return AsyncBuildingBlock.SPEC;
  }
}
