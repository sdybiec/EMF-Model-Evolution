package com.humanfactor.emf.emodel.registry;

import java.security.AccessController;
import java.security.PrivilegedAction;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;

import com.humanfactor.emf.emodel.EModelPlugin;

/**
 * An implementation of a package registry that can delegate failed lookup to
 * another registry.
 */
public class IMigratorRegistry extends java.util.concurrent.ConcurrentHashMap<String, Object>
		implements IMigrator.Registry {
	private static final long serialVersionUID = 1L;

	/**
	 * Creates the {@link IMigrator.Registry#INSTANCE instance} of the global
	 * registry. If a {@link System#getSecurityManager() security manager} is
	 * active, and <code>"classLoader"</code> {@link RuntimePermission permission}
	 * is not granted, a secure delegator instance is created, i.e., a private
	 * registry implementation that securely accesses class loaders and keeps them
	 * private, will be used.
	 */
	public static IMigrator.Registry createGlobalRegistry() {
		try {
			if (!EModelPlugin.IS_ECLIPSE_RUNNING) {
				try {
					SecurityManager securityManager = System.getSecurityManager();
					if (securityManager != null) {
						securityManager.checkPermission(new RuntimePermission("classLoader"));
					}
					return new Delegator();
				} catch (Throwable throwable) {
					return new SecureDelegator();
				}
			} else {
				return new IMigratorRegistry();
			}
		} catch (Exception exception) {
			EModelPlugin.getPlugin().getLog()
					.log(new Status(IStatus.ERROR, EModelPlugin.getPlugin().getBundle().getSymbolicName(),
							"Could not create the migrator registry", exception));
			return new IMigratorRegistry();
		}
	}

	/**
	 * The delegate registry.
	 */
	protected IMigrator.Registry delegateRegistry;

	/**
	 * Creates a non-delegating instance.
	 */
	public IMigratorRegistry() {
		super();
	}

	/**
	 * Creates a delegating instance.
	 */
	public IMigratorRegistry(IMigrator.Registry delegateRegistry) {
		this.delegateRegistry = delegateRegistry;
	}

	@Override
	public IMigrator getMigrator(String id) {
		Object migrator = get(id);
		if (migrator instanceof IMigrator) {
			IMigrator result = (IMigrator) migrator;
			initialize(result);
			return result;
		} else if (migrator instanceof IMigrator.Descriptor) {
			IMigrator.Descriptor migratorDescriptor = (IMigrator.Descriptor) migrator;
			IMigrator result = migratorDescriptor.getMigrator();
			if (result != null) {
				put(id, result);
				initialize(result);
			}
			return result;
		} else {
			return delegatedMigrator(id);
		}
	}

	/**
	 * Creates a delegating instance.
	 */
	protected void initialize(IMigrator migrator) {
		// Do nothing.
	}

	/**
	 * Returns the package from the delegate registry, if there is one.
	 *
	 * @return the package from the delegate registry.
	 */
	protected IMigrator delegatedMigrator(String id) {
		if (delegateRegistry != null) {
			return delegateRegistry.getMigrator(id);
		}

		return null;
	}

	/**
	 * Returns whether this map or the delegate map contains this key. Note that if
	 * there is a delegate map, the result of this method may <em><b>not</b></em> be
	 * the same as <code>keySet().contains(key)</code>.
	 *
	 * @param key
	 *            the key whose presence in this map is to be tested.
	 * @return whether this map or the delegate map contains this key.
	 */
	@Override
	public boolean containsKey(Object key) {
		return (key != null && super.containsKey(key)) || (delegateRegistry != null && delegateRegistry.containsKey(key));
	}

	/**
	 * A map from class loader to its associated registry.
	 */
	protected static Map<ClassLoader, IMigrator.Registry> classLoaderToRegistryMap = new WeakHashMap<ClassLoader, IMigrator.Registry>();

	/**
	 * Returns the package registry associated with the given class loader.
	 *
	 * @param classLoader
	 *            the class loader.
	 * @return the package registry associated with the given class loader.
	 */
	public static synchronized IMigrator.Registry getRegistry(ClassLoader classLoader) {
		IMigrator.Registry result = classLoaderToRegistryMap.get(classLoader);
		if (result == null) {
			if (classLoader != null) {
				result = new IMigratorRegistry(getRegistry(classLoader.getParent()));
				classLoaderToRegistryMap.put(classLoader, result);
			}
		}
		return result;
	}

	/**
	 * A package registry implementation that delegates to a class loader specific
	 * registry.
	 */
	public static class Delegator implements IMigrator.Registry {
		protected IMigrator.Registry delegateRegistry(ClassLoader classLoader) {
			return getRegistry(classLoader);
		}

		protected IMigrator.Registry delegateRegistry() {
			return delegateRegistry(getContextClassLoader());
		}

		protected ClassLoader getContextClassLoader() {
			return Thread.currentThread().getContextClassLoader();
		}

		protected ClassLoader getParent(ClassLoader classLoader) {
			return classLoader == null ? null : classLoader.getParent();
		}

		public IMigrator getMigrator(String key) {
			return delegateRegistry().getMigrator(key);
		}

		public int size() {
			return delegateRegistry().size();
		}

		public boolean isEmpty() {
			return delegateRegistry().isEmpty();
		}

		public boolean containsKey(Object key) {
			return delegateRegistry().containsKey(key);
		}

		public boolean containsValue(Object value) {
			return delegateRegistry().containsValue(value);
		}

		public Object get(Object key) {
			return delegateRegistry().get(key);
		}

		public Object put(String key, Object value) {
			// TODO Binary incompatibility; an old override must override
			// putAll.
			Class<?> valueClass = value.getClass();
			if (valueClass == NoOpEObjectMigrator.class) {
				return delegateRegistry().put(key, value);
			} else {
				String valueClassName = valueClass.getName();

				// Find the uppermost class loader in the hierarchy that can
				// load the class.
				//
				ClassLoader result = getContextClassLoader();
				for (ClassLoader classLoader = getParent(result); classLoader != null; classLoader = getParent(
						classLoader)) {
					try {
						Class<?> loadedClass = classLoader.loadClass(valueClassName);
						if (loadedClass == valueClass) {
							result = classLoader;
						} else {
							// The class address was not equal, so we don't want
							// this class loader,
							// but instead want the last result that was able to
							// load the class.
							//
							break;
						}
					} catch (ClassNotFoundException exception) {
						// We can't find the class, so we don't want this class
						// loader,
						// but instead want the last result that was able to
						// load the class.
						//
						break;
					}
				}

				// Register with the upper most class loader that's able to load
				// the class.
				//
				return delegateRegistry(result).put(key, value);
			}
		}

		public Object remove(Object key) {
			return delegateRegistry().remove(key);
		}

		public void putAll(Map<? extends String, ? extends Object> map) {
			for (Map.Entry<? extends String, ? extends Object> entry : map.entrySet()) {
				put(entry.getKey(), entry.getValue());
			}
		}

		public void clear() {
			delegateRegistry().clear();
		}

		public Set<String> keySet() {
			return delegateRegistry().keySet();
		}

		public Collection<Object> values() {
			return delegateRegistry().values();
		}

		public Set<Entry<String, Object>> entrySet() {
			return delegateRegistry().entrySet();
		}
	}

	private static class ParentClassLoaderGetter implements PrivilegedAction<ClassLoader> {
		private ClassLoader classLoader;

		public ClassLoader run() {
			if (classLoader != null) {
				classLoader = classLoader.getParent();
			}
			return null;
		}

		public ClassLoader getParent(ClassLoader classLoader) {
			this.classLoader = classLoader;
			AccessController.doPrivileged(this);
			return this.classLoader;
		}
	}

	private static final ParentClassLoaderGetter PARENT_CLASS_LOADER_GETTER = new ParentClassLoaderGetter();

	private static final PrivilegedAction<ClassLoader> CONTEXT_CLASS_LOADER_ACTION = new PrivilegedAction<ClassLoader>() {
		public ClassLoader run() {
			return Thread.currentThread().getContextClassLoader();
		}
	};

	private static ClassLoader getContextClassLoaderSecurely() {
		return AccessController.doPrivileged(CONTEXT_CLASS_LOADER_ACTION);
	}

	private static final Map<ClassLoader, IMigrator.Registry> secureClassLoaderToRegistryMap = new WeakHashMap<ClassLoader, IMigrator.Registry>();

	private static synchronized IMigrator.Registry getRegistrySecurely(ClassLoader classLoader) {
		IMigrator.Registry result = secureClassLoaderToRegistryMap.get(classLoader);
		if (result == null) {
			if (classLoader != null) {
				result = new IMigratorRegistry(getRegistrySecurely(PARENT_CLASS_LOADER_GETTER.getParent(classLoader)));
				secureClassLoaderToRegistryMap.put(classLoader, result);
			}
		}
		return result;
	}

	private static final class SecureDelegator extends Delegator {
		private final ParentClassLoaderGetter parentClassLoaderGetter = new ParentClassLoaderGetter();

		@Override
		protected IMigrator.Registry delegateRegistry(ClassLoader classLoader) {
			return getRegistrySecurely(classLoader);
		}

		@Override
		protected ClassLoader getContextClassLoader() {
			return getContextClassLoaderSecurely();
		}

		@Override
		protected ClassLoader getParent(ClassLoader classLoader) {
			return parentClassLoaderGetter.getParent(classLoader);
		}
	}
}
