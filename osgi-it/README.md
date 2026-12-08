# osgi-it — the OSGi resolution check

A build-only module, not published. `OsgiResolutionTest` starts Equinox with Cambium's runtime bundles and what
they import, and fails the build if a bundle does not resolve, does not start, or holds a class that its imports
cannot load. It names the bundle and the requirement. A wrong version range, an import of a package nobody
exports, or a reflective load that bnd could not see is caught in the build, not in an application.

It checks two setups:

- **With Eclipse:** Eclipse's runtime and EMF's code generator are present, so the optional imports are wired.
  Every Cambium bundle must resolve and start, and every class in it must load through the bundle's class loader,
  with its members' types.
- **Plain OSGi:** without them, as an application outside Eclipse has it. The optional imports stay unwired, and
  `emodel`, `emodel-partitioning`, the evolution builder and, since 2.0, the standalone project map must still
  resolve and start. The project map and its evolution builder need Eclipse's workspace and are left out.

Both setups have what slf4j 2 needs in OSGi, as an application must: a Service Loader Mediator (Apache Aries SPI
Fly) and a provider (`slf4j-simple` here).

It runs in the default build, after the bundles it checks. The JDT it resolves EMF's code generator with is pinned to
the last one for Java 17, since the one Maven picks needs Java 25. A new runtime bundle goes in the POM's
dependencies and in the test's list.
