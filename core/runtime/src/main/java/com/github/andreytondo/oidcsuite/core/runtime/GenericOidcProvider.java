package com.github.andreytondo.oidcsuite.core.runtime;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;

/** A provider declared by properties only. */
record GenericOidcProvider(String id, ProviderConfig config) implements OidcSuiteProvider {
}
