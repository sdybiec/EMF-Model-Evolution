/**
 * The out-of-core migration spike: phase P0 of docs/EModel-Out-of-Core-Migration-Design.md, whose §10.1 reports
 * what it measured.
 * <p>
 * An ExtLibrary model (Tessera's workload metamodel, with Cambium-style nsURIs, versions 1.0.0, 1.1.0, 2.0.0 and
 * 2.1.0 under {@code outofcore/model/}) is generated and partitioned by Tessera, one partition per branch library,
 * then migrated 1.0.0 → 1.1.0 → 2.0.0 (→ 2.1.0, a second pass) one partition at a time:
 * <ul>
 * <li>{@link com.humanfactor.emf.emodel.outofcore.PartitionScopedVersionCopier}: the copier's partition-scoped
 * mode, which never resolves a proxy and translates each one into the next version;</li>
 * <li>{@link com.humanfactor.emf.emodel.outofcore.PartitionedMigrationDriver}: the driver, in passes, with staging,
 * resume and an all-or-nothing publish;</li>
 * <li>{@link com.humanfactor.emf.emodel.outofcore.MigrationLocality}: each step's declared locality;</li>
 * <li>{@link com.humanfactor.emf.emodel.outofcore.LruNeighbourReader} and
 * {@link com.humanfactor.emf.emodel.outofcore.TesseraNeighbourReader}: read access to other partitions for the L1
 * step.</li>
 * </ul>
 * The steps themselves ({@code migrator}) are ordinary {@code CopierMigrator}s, found by the usual classpath scan
 * and run through the unchanged {@code prepare}/{@code upgrade}/{@code finalize} of {@code CopierMigrator}.
 * {@link com.humanfactor.emf.emodel.outofcore.OutOfCoreMigrationTest} checks the result against the stock
 * full-DOM engine on the same files; {@link com.humanfactor.emf.emodel.outofcore.OutOfCoreHeapTest} checks memory
 * in forked JVMs. None of this is in {@code emodel}: it is a prototype to measure the design before building it.
 * <p>
 * The testing beyond the spike (the design's §10.2) is here too:
 * {@link com.humanfactor.emf.emodel.outofcore.PartitionOracle}, which checks a model one partition at a time; the
 * shape, metamorphic and failure tests; and {@link com.humanfactor.emf.emodel.outofcore.OutOfCoreHeapSweep}, the
 * scheduled heap search.
 */
package com.humanfactor.emf.emodel.outofcore;
