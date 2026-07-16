package com.humanfactor.emf.emodel.epackage.util;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.BasicEList;
import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.common.util.UniqueEList;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EClassifier;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.EStructuralFeature.Setting;
import org.eclipse.emf.ecore.EcoreFactory;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.impl.EcorePackageImpl;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.Diagnostician;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;

import com.humanfactor.emf.emodel.EModelPlugin;


public class EPackageUtil {

	private static Logger logger = LoggerFactory.getLogger(EPackageUtil.class);

	/**
	 * Search all the classifiers recursively in a package.
	 *
	 * @param ePackage
	 *            is the container
	 * @return table of classifiers
	 */
	public static EClassifier[] computeAllClassifiers(EPackage ePackage) {
		List<EClassifier> classifiers = computeAllClassifiersList(ePackage);
		return (EClassifier[]) classifiers.toArray(new EClassifier[] {});
	}

	/**
	 * Search all the classifiers recursively in a package.
	 *
	 * @param ePackage
	 *            is the container
	 * @return list of classifiers
	 */
	public static List<EClassifier> computeAllClassifiersList(EPackage ePackage) {
		return computeAllClassifiersList(ePackage, false);
	}

	/**
	 * Search all the classifiers recursively in a package.
	 *
	 * @param ePackage
	 *            is the container
	 * @param classOnly
	 *            indicates that only the classes are kept
	 * @return list of classifiers
	 */
	public static List<EClassifier> computeAllClassifiersList(EPackage ePackage, boolean classOnly) {
		List<EClassifier> classifiers = new BasicEList<EClassifier>();
		if (ePackage != null)
			computeAllClassifiersList(ePackage, classifiers, classOnly);
		return classifiers;
	}

	private static void computeAllClassifiersList(EPackage ePackage, List<EClassifier> all, boolean classOnly) {
		Iterator<EClassifier> classifiers = ePackage.getEClassifiers().iterator();
		while (classifiers.hasNext()) {
			EClassifier classifier = (EClassifier) classifiers.next();
			if (!classOnly) {
				all.add(classifier);
			} else {
				if (classifier instanceof EClass && !((EClass) classifier).isAbstract()
						&& !((EClass) classifier).isInterface()) {
					all.add(classifier);
				}
			}
		}
		Iterator<EPackage> packages = ePackage.getESubpackages().iterator();
		while (packages.hasNext()) {
			computeAllClassifiersList(packages.next(), all, classOnly);
		}
	}

	/**
	 * Search a classifier recursively in a package.
	 * <p>
	 * Remarks :
	 * <li>It never returns classifier java.resources.Folder if name = "File"</li>
	 * <li>It never returns classifier java.resources.Folder if name = "older"</li>
	 * <li>It returns classifier java.resources.Folder for "Folder" or
	 * "resources.Folder"</li>
	 *
	 * @param ePackage
	 *            is the container
	 * @param name
	 *            is the classifier identifier
	 * @return classifier or null if not found
	 */
	public static EClassifier getEClassifier(EPackage ePackage, String name) {
		name = name.trim();
		EClassifier get = null;
		Iterator<EClassifier> classifiers = ePackage.getEClassifiers().iterator();
		while (get == null && classifiers.hasNext()) {
			EClassifier classifier = classifiers.next();
			String instanceClassName = "." + getEClassifierPath(classifier);
			String endsWith = "." + name;
			if (instanceClassName.endsWith(endsWith)) {
				get = classifier;
			}
		}
		Iterator<EPackage> packages = ePackage.getESubpackages().iterator();
		while (get == null && packages.hasNext()) {
			EClassifier classifier = getEClassifier(packages.next(), name);
			if (classifier != null)
				get = classifier;
		}
		return get;
	}

	/**
	 * Returns the feature with this classifier and this name.
	 *
	 * @param currentEClassifier
	 *            is the classifier
	 * @param name
	 *            is the feature name
	 * @return the feature
	 */
	public static EStructuralFeature getEStructuralFeature(EClassifier currentEClassifier, String name) {
		if (currentEClassifier != null && currentEClassifier instanceof EClass) {
			return getEStructuralFeature((EClass) currentEClassifier, name);
		} else {
			return null;
		}
	}

	/**
	 * Returns the feature with this class and this name.
	 *
	 * @param currentEClass
	 *            is the class
	 * @param name
	 *            is the feature name
	 * @return the feature
	 */
	public static EStructuralFeature getEStructuralFeature(EClass currentEClass, String name) {
		name = name.trim();
		if (currentEClass != null) {
			return currentEClass.getEStructuralFeature(name);
		} else {
			return null;
		}
	}

	/**
	 * Returns a factory path for a classifier. There is a factory by package.
	 * The factory is used to create instances of classifiers.
	 * <p>
	 * Sample : "java.resources.ResourcesFactory" is the path of the factory
	 * java.resources.ResourcesFactory
	 *
	 * @param eClassifier
	 *            is the classifier
	 * @return the factory full path
	 */
	public static String getEClassifierFactoryPath(EClassifier eClassifier) {
		return getEClassifierPackageID(eClassifier) + "." + getEClassifierPackageName(eClassifier);
	}

	/**
	 * Returns a package ID for a classifier. There is a factory by package.
	 * <p>
	 * Sample : "java.resources" is the ID of the package
	 * java.resources.ResourcesPackage
	 *
	 * @param eClassifier
	 *            is the classifier
	 * @return the package ID
	 */
	public static String getEClassifierPackageID(EClassifier eClassifier) {
		if (eClassifier != null) {
			String path = eClassifier.getInstanceClassName();
			if (path != null) {
				int i = path.lastIndexOf(".");
				if (i > -1) {
					return path.substring(0, i);
				}
			} else {
				if (eClassifier.getEPackage() != null) {
					return getEClassifierPackageID(eClassifier.getEPackage());
				}
			}
		}
		return "";
	}

	/**
	 * Returns a package ID for an EPackage. There is a factory by package.
	 * <p>
	 * Sample : "java.resources" is the ID of the package
	 * java.resources.ResourcesPackage
	 *
	 * @param eClassifier
	 *            is the classifier
	 * @return the package ID
	 */
	public static String getEClassifierPackageID(EPackage ePackage) {
		String name = ePackage.getName();
		EPackage container = (EPackage) ePackage.eContainer();
		while (container != null) {
			name = container.getName() + "." + name;
			container = (EPackage) container.eContainer();
		}
		return name;
	}

	/**
	 * Returns a factory name for a classifier. There is a factory by package.
	 * The factory is used to create instances of classifiers.
	 * <p>
	 * Sample : "ResourcesFactory" is the name of the factory
	 * java.resources.ResourcesFactory
	 *
	 * @param eClassifier
	 *            is the classifier
	 * @return the factory name
	 */
	public static String getEClassifierPackageName(EClassifier eClassifier) {
		return getEClassifierPackageShortName(eClassifier) + "Package";
	}

	/**
	 * Returns a factory short name for a classifier. There is a factory by
	 * package. The factory is used to create instances of classifiers.
	 * <p>
	 * Sample : "Resources" is the short name of the factory
	 * java.resources.ResourcesFactory
	 *
	 * @param eClassifier
	 *            is the classifier
	 * @return the factory short name
	 */
	public static String getEClassifierPackageShortName(EClassifier eClassifier) {
		if (eClassifier != null) {
			EPackage p = eClassifier.getEPackage();
			String name = p.getName();
			if (name.length() > 0)
				return name.substring(0, 1).toUpperCase() + name.substring(1);
			else
				return name;
		} else {
			return "";
		}
	}

	/**
	 * Returns the full path of the classifier.
	 * <p>
	 * Sample : "java.resources.JavaFile" is the full path for the classifier
	 * java.resources.JavaFile
	 *
	 * @param eClassifier
	 *            is the classifier
	 * @return full path of the classifier
	 */
	public static String getEClassifierPath(EClassifier eClassifier) {
		if (eClassifier != null) {
			String instanceClassName = eClassifier.getInstanceClassName();
			String name = eClassifier.getName();
			if (eClassifier.getEPackage() != null) {
				EPackage container = eClassifier.getEPackage();
				if (container != null && instanceClassName != null
						&& instanceClassName.endsWith(container.getName() + "." + name)) {
					return instanceClassName;
				}
				while (container != null) {
					name = container.getName() + "." + name;
					container = container.getESuperPackage();
				}
			}
			return name;
		} else {
			return null;
		}
	}

	/**
	 * Returns the short path of the classifier.
	 * <p>
	 * Sample : "resources.JavaFile" is the short path for the classifier
	 * java.resources.JavaFile
	 *
	 * @param eClassifier
	 *            is the classifier
	 * @return short path of the classifier
	 */
	public static String getEClassifierShortPath(EClassifier eClassifier) {
		String name = eClassifier.getName();
		if (eClassifier.getEPackage() != null)
			name = eClassifier.getEPackage().getName() + "." + name;
		return name;
	}

	/**
	 * Creates a package and his children in an ecore model. The children are
	 * separated by '.'
	 * <p>
	 * Sample : "a.b.c" is a package full path,
	 * <p>
	 * "a", "b", and "c" packages are created, the root package "a" is returned.
	 *
	 * @param path
	 *            is the package full path
	 * @return the root package
	 */
	public static EPackage createPackageHierarchy(String path) {
		EPackage ePackage = null;
		if (path != null && path.length() > 0) {
			EcorePackage p = EcorePackageImpl.init();
			EcoreFactory factory = p.getEcoreFactory();
			EPackage parent = null;
			StringTokenizer st = new StringTokenizer(path, ".");
			while (st.hasMoreTokens()) {
				String name = st.nextToken();
				EPackage child = factory.createEPackage();
				child.setName(name);
				if (parent != null)
					parent.getESubpackages().add(child);
				else
					ePackage = child;
				parent = child;
			}
		}
		return ePackage;
	}

	/**
	 * Get a package in a parent package.
	 * <p>
	 * Sample : "a.b" is a parent package and "c.d" is a relative path,
	 * <p>
	 * "a.b.c.d" package is returned.
	 *
	 * @param parent
	 *            is the parent package
	 * @param path
	 *            is the relative path of the required package
	 * @return the required package, null if not found
	 */
	public static EPackage getEPackage(EPackage parent, String path) {
		EPackage ePackage = parent;
		if (path != null && path.length() > 0) {
			StringTokenizer st = new StringTokenizer(path, ".");
			while (st.hasMoreTokens()) {
				String name = st.nextToken();
				boolean found = false;
				Iterator<EPackage> subPackages = ePackage.getESubpackages().iterator();
				while (!found && subPackages.hasNext()) {
					EPackage subPackage = (EPackage) subPackages.next();
					if (subPackage.getName().equals(name)) {
						found = true;
						ePackage = subPackage;
					}
				}
				if (!found)
					return null;
			}
		}
		return ePackage;
	}

	/**
	 * Indicates if an instance of the classifier is an instance of the type.
	 *
	 * @param classifier
	 *            is the classifier
	 * @param type
	 *            is the type
	 * @return true if an instance of the classifier is an instance of the type
	 */
	public static boolean ofType(EClassifier classifier, String type) {
		if (classifier instanceof EClass) {
			return ofType((EClass) classifier, type);
		} else {
			return ofClass(classifier, type);
		}
	}

	/**
	 * Indicates if an instance of the class is an instance of the type.
	 *
	 * @param eClass
	 *            is the class
	 * @param type
	 *            is the type
	 * @return true if an instance of the class is an instance of the type
	 */
	public static boolean ofType(EClass eClass, String type) {
		if (ofClass(eClass, type))
			return true;
		Iterator<EClass> superTypes = eClass.getESuperTypes().iterator();
		while (superTypes.hasNext()) {
			EClassifier superType = superTypes.next();
			if (ofType(superType, type))
				return true;
		}
		return false;
	}

	/**
	 * Indicates if the type corresponds to the name of the classifier.
	 *
	 * @param classifier
	 *            is the classifier
	 * @param type
	 *            is the type
	 * @return true if the type corresponds to the name of the classifier
	 */
	public static boolean ofClass(EClassifier classifier, String type) {
		String path = getEClassifierPath(classifier);
		return ("." + path).endsWith("." + type);
	}

	/**
	 * Finds the {@link EClass} having the specified name within the namespace
	 * indicated by the URI. The class name may optionally be fully qualified
	 * (prefixed by its full package name) to support constraint providers that
	 * need to disambiguate like-named classes in different EPackages.
	 *
	 * @param namespaceUri
	 *            the provider-specified namespace URI of the EPackage
	 * @param className
	 *            the class name. May be a simple name within the package
	 *            namespace indicated by <code>namespaceUri</code> or a
	 *            fully-qualified class name
	 * @return the corresponding EMF class object, or <code>null</code> if it
	 *         could not be found
	 */
	public static EClass findClass(String namespaceUri, String className) {
		EClass result = null;

		EPackage epackage = findPackage(namespaceUri);

		if (epackage != null) {
			EClassifier classifier = null;

			List<String> packageNames = parsePackageNames(className);
			if (packageNames == null) {
				classifier = epackage.getEClassifier(className);
			} else if (packageHasName(epackage, packageNames)) {
				// strip off the package prefix from the class name
				className = className.substring(className.lastIndexOf('.') + 1); // known
				// BMP
				// code
				// point

				// look up the simple class name in this package
				classifier = epackage.getEClassifier(className);
			}

			if (classifier instanceof EClass) {
				// note that null is not an instance of any Java type!
				result = (EClass) classifier;
			}
		}

		return result;
	}

	/**
	 * Helper method to find an EMF package when looking up a class.
	 *
	 * @param namespaceUri
	 *            the provider-specified namespace URI of the EPackage
	 * @return the package, or <code>null</code> if it could not be found
	 *
	 * @see #findClass(String, String)
	 */
	private static EPackage findPackage(String namespaceUri) {
		Map<String, Object> registry = org.eclipse.emf.ecore.EPackage.Registry.INSTANCE;

		Object result = registry.get(namespaceUri);

		if (result instanceof EPackage.Descriptor) {
			// force initialization of the package
			result = ((EPackage.Descriptor) result).getEPackage();
		}

		return (EPackage) result;
	}

	/**
	 * Helper method that computes the package names in a qualified class name
	 * in reverse (right-to-left) order, and returns them as a list. If the
	 * class name is not qualified, then the result is <code>null</code>.
	 *
	 * @param qualifiedClassName
	 *            a possibly package-qualified class name
	 * @return the package names in right-to-left order, as a list of strings,
	 *         or <code>null</code> if the class name is not qualified
	 */
	private static List<String> parsePackageNames(String qualifiedClassName) {
		List<String> result = null;
		int end = qualifiedClassName.lastIndexOf('.'); // known BMP code point

		if (end >= 0) {
			result = new java.util.ArrayList<String>();

			// skip the class name part and collect other parts in
			// reverse order
			do {
				int start = qualifiedClassName.lastIndexOf('.', end - 1); // known
				// BMP
				// code
				// point
				result.add(qualifiedClassName.substring(start + 1, end));

				end = start;
			} while (end >= 0);
		}

		return result;
	}

	/**
	 * Helper method to determine whether a package has the specified qualified
	 * <code>name</code>. The name is a list of strings in right-to-left order
	 * (bottom to top of package containment hierarchy) obtained from the
	 * {@link #parsePackageNames(String)} method.
	 *
	 * @param epackage
	 *            an EMF package
	 * @param name
	 *            a qualified package name, as a list of strings, ordered from
	 *            right to left
	 * @return <code>true</code> if the <code>names</code> match the name of the
	 *         package from bottom to top of the containment hierarchy;
	 *         <code>false</code>, otherwise
	 */
	private static boolean packageHasName(EPackage epackage, List<String> name) {
		boolean result = true;
		EPackage pkg = epackage;
		Iterator<String> iter = name.iterator();

		while (result && iter.hasNext() && (pkg != null)) {
			result = iter.next().equals(pkg.getName());

			pkg = pkg.getESuperPackage();
		}

		// if all available names matched, make sure that there are the same
		// number of names as packages!
		result = result && !iter.hasNext() && (pkg == null);

		return result;
	}

	public static EPackage getTopEPackage(EObject object) {
		return getTopEPackage(object.eClass().getEPackage());
	}

	public static void collectDependencies(EPackage ePackage, List<EPackage> dependencies) {
		Map<EObject, Collection<Setting>> m = EcoreUtil.ExternalCrossReferencer.find(ePackage.eResource());

		for (Object key : m.keySet()) {

			// System.err.println(key);

			if (key instanceof EClassifier) {
				EClassifier eClass = (EClassifier) key;
				EPackage referencedPackage = eClass.getEPackage();
				if (referencedPackage != null) {
					EPackage topEPackage = getTopEPackage(referencedPackage);
					if (!dependencies.contains(topEPackage)) {
						dependencies.add(topEPackage);
						collectDependencies(topEPackage, dependencies);
					}
				}
			}
		}
	}

	public static EPackage getTopEPackage(EPackage ePackage) {
		EPackage top = ePackage;
		while (top.getESuperPackage() != null) {
			top = top.getESuperPackage();
		}
		return top;
	}

	// protected HashMap<URI, List<EPackage>> cache = new HashMap<URI,
	// List<EPackage>>();

	public static List<EPackage> register(URI uri, EPackage.Registry registry) throws Exception {

		List<EPackage> ePackages = new ArrayList<EPackage>();

		// File f = new File(fileName);

		/*
		 * if (!f.isAbsolute()) { fileName =
		 * ResourcesPlugin.getWorkspace().getRoot()
		 * .getRawLocation().toPortableString() + fileName; }
		 */
		Map<String, Object> etfm = Resource.Factory.Registry.INSTANCE.getExtensionToFactoryMap();
		if (!etfm.containsKey("*")) {
			etfm.put("*", new XMIResourceFactoryImpl());
		}

		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getPackageRegistry().put(EcorePackage.eINSTANCE.getNsURI(), EcorePackage.eINSTANCE);
		Resource metamodel = resourceSet.createResource(uri);
		metamodel.load(Collections.EMPTY_MAP);

		Iterator<EObject> it = metamodel.getAllContents();
		while (it.hasNext()) {
			EObject next = it.next();
			if (next instanceof EPackage) {
				EPackage p = (EPackage) next;

				if (p.getNsURI() == null || p.getNsURI().trim().length() == 0) {
					if (p.getESuperPackage() == null) {
						p.setNsURI(p.getName());
					} else {
						p.setNsURI(p.getESuperPackage().getNsURI() + "/" + p.getName());
					}
				}

				if (p.getNsPrefix() == null || p.getNsPrefix().trim().length() == 0) {
					if (p.getESuperPackage() != null) {
						if (p.getESuperPackage().getNsPrefix() != null) {
							p.setNsPrefix(p.getESuperPackage().getNsPrefix() + "." + p.getName());
						} else {
							p.setNsPrefix(p.getName());
						}
					}
				}

				if (p.getNsPrefix() == null)
					p.setNsPrefix(p.getName());
				registry.put(p.getNsURI(), p);
				metamodel.setURI(URI.createURI(p.getNsURI()));
				ePackages.add(p);
			}
		}

		return ePackages;

	}

	public static class EPackageList extends UniqueEList.FastCompare<EPackage> {
		private static final long serialVersionUID = 1L;

		public EPackageList() {
			super();
		}

		public EPackageList(Collection<? extends EPackage> collection) {
			super(collection);
		}

		public EPackageList(int initialCapacity) {
			super(initialCapacity);
		}

		@Override
		protected Object[] newData(int capacity) {
			return new EPackage[capacity];
		}
	}

	public static List<EPackage> computeRequiredPackages(EPackage ePackage) {
		List<EPackage> referencedEPackages = new EPackageList();
		for (Iterator<EObject> j = ePackage.eAllContents(); j.hasNext();) {
			EObject eObject = j.next();
			for (Object o : eObject.eCrossReferences()) {
				if (o instanceof EClassifier) {
					EClassifier eClassifier = (EClassifier) o;
					referencedEPackages.add(eClassifier.getEPackage());
				}
			}
		}

		referencedEPackages.remove(ePackage);
		for (Iterator<EPackage> i = referencedEPackages.iterator(); i.hasNext();) {
			EPackage referencedEPackage = i.next();
			if (referencedEPackage.getNsURI().equals(ePackage.getNsURI())) {
				i.remove();
			}
		}
		return referencedEPackages.isEmpty() ? Collections.<EPackage> emptyList() : referencedEPackages;
	}

	public static String getQualifiedName(EPackage ePackage) {
		if (ePackage == null) {
			return null;
		} else {
			StringBuffer label = new StringBuffer(ePackage.getName());
			EPackage parentEPackage = ePackage.getESuperPackage();
			while (parentEPackage != null) {
				label.insert(0, ".").insert(0, parentEPackage.getName());
				parentEPackage = parentEPackage.getESuperPackage();
			}
			return label.toString();
		}
	}

	public static EPackage loadEcoreFile(URI ecoreURI) throws IOException {
		EPackage ePackage;
		Resource.Factory.Registry reg = Resource.Factory.Registry.INSTANCE;
		reg.getExtensionToFactoryMap().put("ecore", new EcoreResourceFactoryImpl());
		ResourceSet ecoreResourceSet = new ResourceSetImpl();
		Resource ecoreResource = ecoreResourceSet.createResource(ecoreURI);
		if (ecoreResource != null) {
			ecoreResource.load(null);
			EcoreUtil.resolveAll(ecoreResourceSet);
			EPackage result = (EPackage) ((ecoreResource.getContents().size() > 0) ? ecoreResource.getContents().get(0)
					: null);
			ePackage = (EPackage) validate(result, false, "You have to validate the ecore " + ecoreURI.toFileString());
		} else {
			ePackage = null;
			logger.debug("Unable to create resource for URI: '" + ecoreURI);
		}
		return ePackage;
	}

	/**
	 * It validates the given EMF object.
	 * <p>
	 * An error is put in the log if the validation failed.
	 * <p>
	 * <li>!blocker || Diagnostic.OK => root</li>
	 * <li>blocker && !Diagnostic.OK => null</li>
	 * <li>root == null => null</li>
	 *
	 * @param root
	 *            is the object to validate
	 * @param blocker
	 *            indicates if the result must be Diagnostic.OK
	 * @param message
	 *            is the error message to put in the log
	 * @return the given object or null
	 */
	public static EObject validate(EObject root, boolean blocker, String message) {
		if (root != null) {
			if (Diagnostician.INSTANCE.validate(root).getSeverity() != Diagnostic.OK) {
				EModelPlugin.INSTANCE.log(message);
				if (blocker) {
					return null;
				}
			}
		}
		return root;
	}
}
