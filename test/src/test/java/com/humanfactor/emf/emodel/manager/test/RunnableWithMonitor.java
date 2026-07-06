package com.humanfactor.emf.emodel.manager.test;

import java.lang.reflect.InvocationTargetException;

import org.eclipse.emf.common.util.Monitor;

public interface RunnableWithMonitor {
	public void run(Monitor monitor) throws InvocationTargetException, InterruptedException;
}
