/**
 * <b>Runtime identity</b> — the small, dependency-free value types that name a versioned EMF package
 * and translate between its write-side and read-side identities.
 * <p>
 * {@link com.humanfactor.emf.tools.identity.PackageCoordinate} is the write-side coordinate a scaffold
 * stamps into an nsURI ({@code <base>/<segment>/<version>}); {@link com.humanfactor.emf.tools.identity.Version}
 * is the parsed {@code major.minor.micro}; {@link com.humanfactor.emf.tools.identity.Identifiers} derives the
 * Java names (package suffixes, class prefixes) a version implies; and
 * {@link com.humanfactor.emf.tools.identity.LegacyAliases} records the pre-adoption names a brown-field model
 * still answers to. These are the vocabulary the {@code spec}, {@code model} and {@code scaffold} layers share.
 */
package com.humanfactor.emf.tools.identity;
