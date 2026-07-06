package com.humanfactor.emf.mirror;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import org.eclipse.emf.common.util.BasicEList;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EcoreFactory;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.junit.jupiter.api.Test;

/**
 * Smoke test proving the mirrored EMF runtime artifacts (common, ecore,
 * ecore.xmi) load and function when resolved <em>offline</em> from the local
 * emf-p2-mirror repository. If Maven resolved these dependencies at all, they
 * came from the mirror — the pinned versions (ecore 2.42.0 etc.) are not on
 * Maven Central.
 */
public class MirrorSmokeTest {

    /** ecore + common are on the classpath and initialise. */
    @Test
    void ecoreRuntimeLoads() {
        assertNotNull(EcorePackage.eINSTANCE, "EcorePackage should initialise");
        assertEquals("ecore", EcorePackage.eINSTANCE.getName());
        // Touch a class from org.eclipse.emf.common to confirm it resolved too.
        assertTrue(new BasicEList<String>().isEmpty(), "org.eclipse.emf.common must be on the classpath");
    }

    /** Build a tiny metamodel + instance and round-trip it through XMI (ecore.xmi). */
    @Test
    void xmiRoundTrips() throws Exception {
        EcoreFactory ef = EcoreFactory.eINSTANCE;

        EClass book = ef.createEClass();
        book.setName("Book");
        EAttribute title = ef.createEAttribute();
        title.setName("title");
        title.setEType(EcorePackage.eINSTANCE.getEString());
        book.getEStructuralFeatures().add(title);

        EPackage pkg = ef.createEPackage();
        pkg.setName("lib");
        pkg.setNsPrefix("lib");
        pkg.setNsURI("http://example.com/lib");
        pkg.getEClassifiers().add(book);

        EObject aBook = pkg.getEFactoryInstance().create(book);
        aBook.eSet(book.getEStructuralFeature("title"), "EMF");

        ResourceSet rs = new ResourceSetImpl();
        rs.getResourceFactoryRegistry().getExtensionToFactoryMap()
                .put("*", new XMIResourceFactoryImpl());
        // Register the dynamic package so the type resolves on reload.
        rs.getPackageRegistry().put(pkg.getNsURI(), pkg);

        Resource res = rs.createResource(URI.createURI("mem://smoke.xmi"));
        res.getContents().add(aBook);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        res.save(out, Collections.emptyMap());
        String xmi = out.toString(StandardCharsets.UTF_8.name());
        assertTrue(xmi.contains("title=\"EMF\""), "serialised XMI should carry the attribute: " + xmi);

        // Read it back.
        Resource in = rs.createResource(URI.createURI("mem://smoke-in.xmi"));
        in.load(new ByteArrayInputStream(xmi.getBytes(StandardCharsets.UTF_8)), Collections.emptyMap());
        EObject reloaded = in.getContents().get(0);
        assertEquals("EMF", reloaded.eGet(reloaded.eClass().getEStructuralFeature("title")));
    }
}
