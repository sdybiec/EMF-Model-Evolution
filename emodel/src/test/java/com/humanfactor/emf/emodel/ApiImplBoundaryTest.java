package com.humanfactor.emf.emodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Cambium's API does not use its internal implementation package, {@code com.humanfactor.emf.emodel.impl}, which the
 * bundle exports {@code x-internal}: no public or protected signature of a class outside it (its superclass, its
 * interfaces, a field, a method's or constructor's parameters, return type or exceptions) names a class in it. A
 * client could otherwise not use that API without depending on the internals, and the internals could not change
 * in a minor release.
 */
class ApiImplBoundaryTest {

	private static final String IMPL = "com.humanfactor.emf.emodel.impl.";

	/** Uses that are known, each with the release that ends it. */
	private static final Set<String> KNOWN = Set.of(
			// Deprecated in 1.3.0, for removal in 2.0.
			"com.humanfactor.emf.emodel.upgrade.copier.CopierMigratorOrig extends "
					+ "com.humanfactor.emf.emodel.impl.MigratorImpl");

	@Test
	void noPublicSignatureOutsideImplNamesAnImplClass() throws Exception {
		Set<String> uses = new TreeSet<String>();
		int checked = 0;
		for (String className : classesOutsideImpl()) {
			Class<?> type = Class.forName(className, false, getClass().getClassLoader());
			if (!isApi(type)) {
				continue;
			}
			checked++;
			check(type, type.getName() + " extends ", type.getGenericSuperclass(), uses);
			for (Type each : type.getGenericInterfaces()) {
				check(type, type.getName() + " implements ", each, uses);
			}
			for (Field field : type.getDeclaredFields()) {
				if (isApi(field.getModifiers())) {
					check(type, type.getName() + "." + field.getName() + ": ", field.getGenericType(), uses);
				}
			}
			for (Method method : type.getDeclaredMethods()) {
				if (isApi(method.getModifiers()) && !method.isSynthetic() && !method.isBridge()) {
					check(type, type.getName() + "." + method.getName() + " returns ", method.getGenericReturnType(),
							uses);
					checkParameters(type, method, uses);
				}
			}
			for (Constructor<?> constructor : type.getDeclaredConstructors()) {
				if (isApi(constructor.getModifiers()) && !constructor.isSynthetic()) {
					checkParameters(type, constructor, uses);
				}
			}
		}
		assertTrue(checked > 100, "checked " + checked + " classes");
		uses.removeAll(KNOWN);
		assertEquals(new TreeSet<String>(), uses, "API that names a class in the internal impl package");
	}

	private static void checkParameters(Class<?> type, Executable executable, Set<String> uses) {
		String name = type.getName() + "." + (executable instanceof Constructor ? "<init>" : executable.getName());
		for (Type parameter : executable.getGenericParameterTypes()) {
			check(type, name + " takes ", parameter, uses);
		}
		for (Type exception : executable.getGenericExceptionTypes()) {
			check(type, name + " throws ", exception, uses);
		}
	}

	private static void check(Class<?> owner, String where, Type type, Set<String> uses) {
		for (String name : names(type, new ArrayList<String>())) {
			if (name.startsWith(IMPL)) {
				uses.add(where + name);
			}
		}
	}

	/** The classes {@code type} names, its type arguments and bounds among them. */
	private static List<String> names(Type type, List<String> names) {
		if (type instanceof Class) {
			Class<?> c = (Class<?>) type;
			while (c.isArray()) {
				c = c.getComponentType();
			}
			names.add(c.getName());
		} else if (type instanceof ParameterizedType) {
			names((ParameterizedType) type).forEach(each -> names(each, names));
		} else if (type instanceof GenericArrayType) {
			names(((GenericArrayType) type).getGenericComponentType(), names);
		} else if (type instanceof WildcardType) {
			for (Type bound : ((WildcardType) type).getUpperBounds()) {
				names(bound, names);
			}
			for (Type bound : ((WildcardType) type).getLowerBounds()) {
				names(bound, names);
			}
		} else if (type instanceof TypeVariable) {
			for (Type bound : ((TypeVariable<?>) type).getBounds()) {
				if (bound != type) {
					names(bound, names);
				}
			}
		}
		return names;
	}

	private static List<Type> names(ParameterizedType type) {
		List<Type> parts = new ArrayList<Type>();
		parts.add(type.getRawType());
		for (Type argument : type.getActualTypeArguments()) {
			parts.add(argument);
		}
		return parts;
	}

	/** A class a client can see: public, or a protected member class, all the way out. */
	private static boolean isApi(Class<?> type) {
		for (Class<?> c = type; c != null; c = c.getEnclosingClass()) {
			if (c.isAnonymousClass() || c.isLocalClass() || c.isSynthetic() || !isApi(c.getModifiers())) {
				return false;
			}
		}
		return true;
	}

	private static boolean isApi(int modifiers) {
		return Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers);
	}

	/** Every class compiled from emodel's main sources outside the impl package. */
	private static List<String> classesOutsideImpl() throws IOException, URISyntaxException {
		Path classes = Paths.get(EModel.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		List<String> names = new ArrayList<String>();
		try (Stream<Path> files = Files.walk(classes)) {
			files.filter(file -> file.toString().endsWith(".class")).forEach(file -> {
				String relative = classes.relativize(file).toString().replace(java.io.File.separatorChar, '.');
				String name = relative.substring(0, relative.length() - ".class".length());
				if (!name.startsWith(IMPL) && !name.endsWith("package-info") && !name.endsWith("module-info")) {
					names.add(name);
				}
			});
		}
		return names;
	}
}
