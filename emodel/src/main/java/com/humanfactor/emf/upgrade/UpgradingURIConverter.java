package com.humanfactor.emf.upgrade;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.DecimalFormat;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.Collection;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.ContentHandler;
import org.eclipse.emf.ecore.resource.URIConverter;
import org.eclipse.emf.ecore.resource.URIHandler;
import org.eclipse.emf.ecore.resource.impl.ExtensibleURIConverterImpl;

import com.humanfactor.emf.util.progress.SubMonitor;

public class UpgradingURIConverter extends ExtensibleURIConverterImpl {
	private static Logger logger = LoggerFactory.getLogger(UpgradingURIConverter.class);
	private static final int LOAD_PROGRESS_INCREMENT = 32768;
	public static final int SINGLE_WORK_UNIT = 10;
	public static String OPTION_PROGRESS_MONITOR = "progressMonitor";

	public static String OPTION_TARGET_MODEL_CONTENT_TYPE = "targetModelContentType";
	//public static String OPTION_PROGRESS_MONITOR = "progressMonitor";

	private IModelUpgrader modelUpgrader;

	public UpgradingURIConverter(IModelUpgrader modelUpgrader) {
		this(URIHandler.DEFAULT_HANDLERS, ContentHandler.Registry.INSTANCE.contentHandlers(),
				modelUpgrader);
	}

	public UpgradingURIConverter(Collection<URIHandler> uriHandlers,
			Collection<ContentHandler> contentHandlers, IModelUpgrader modelUpgrader) {
		super(uriHandlers, contentHandlers);
		this.modelUpgrader = modelUpgrader;
		// uriHandlers.add(new CDOURIHandler());
	}

	/**
	 * The upgrader driving this converter. Exposed so a caller that has just run a single upgrade through
	 * {@link #createInputStream} can read back per-run detail from it (e.g. an
	 * {@code EModelEvolutionModelUpgrader}'s {@code getLastRunMetrics()} / {@code getMigrationValidator()}).
	 */
	public IModelUpgrader getModelUpgrader() {
		return modelUpgrader;
	}

	// Monitor monitor;

	@Override
	public InputStream createInputStream(URI uri, Map<?, ?> options) throws IOException {

		InputStream inputStream = super.createInputStream(uri, options);
		final Monitor monitor;
		Object monitorObject = options.get(OPTION_PROGRESS_MONITOR);
		if (monitorObject != null && (monitorObject instanceof Monitor)) {
			monitor = (Monitor) monitorObject;
		} else {
			monitor = new BasicMonitor();
		}

		Map<String, ?> contentFeatures = contentDescription(uri, null);
		String sourceContentType = (String) contentFeatures
				.get(ContentHandler.CONTENT_TYPE_PROPERTY);
		//logger.debug("Content type: " + sourceContentType);

		int uriContentLength;
		Map<String, ?> attributes = getAttributes(uri, options);
		Object value = attributes.get(URIConverter.ATTRIBUTE_LENGTH);

		if (value != null) {
			if (value instanceof Integer) {
				uriContentLength = (Integer) value;
			} else if (value instanceof Number) {
				uriContentLength = new Integer(((Number) value).intValue());
			} else {
				uriContentLength = -1;
			}
		} else {
			uriContentLength = -1;
		}

		logger.debug("Source model file is " + uriContentLength + " bytes");

		boolean needsUpgrade;

		String modelLoadMessage;
		int modelLoadSize;

		try {
			needsUpgrade = modelUpgrader.needsUpgrade(sourceContentType);

			// Upgrade subtasks
			// 1. Load the source file (10 ticks)
			// 2. Series of upgrades (10 ticks per upgrade needed)
			// 3. Load the upgraded file (10 ticks)

			// one unit for each major operation. Start with one unit for
			// loading the initial source file
			int totalWork = SINGLE_WORK_UNIT;
			// int upgradeWork;

			if (needsUpgrade) {

				Object targetContentTypeObject = (options != null ? options
						.get(OPTION_TARGET_MODEL_CONTENT_TYPE) : null);
				String targetContentType = null;
				if (targetContentTypeObject != null) {
					if (targetContentTypeObject instanceof String) {
						targetContentType = (String) targetContentTypeObject;
					} else {
						logger.error("UpgradingURIConverter.TARGET_MODEL_CONTENT_TYPE option must be a String");
					}
				} else {
					targetContentType = modelUpgrader.getMostRecentContentType(sourceContentType);
				}

				int upgradeWork;

				// an upgrade is needed so add work for loading the upgraded
				// file after the upgrade
				totalWork += SINGLE_WORK_UNIT;
				logger.debug("Upgrading content type '" + sourceContentType + "'");

				upgradeWork = modelUpgrader.getNumberOfUpgradesNeeded(sourceContentType,
						targetContentType);

				// Add units of work for each upgrade task
				totalWork += upgradeWork * SINGLE_WORK_UNIT;

				monitor.beginTask("Loading model and checking version...", totalWork);

				if (uriContentLength != -1) {
					SubMonitor sourceFileReadSubMonitor = new SubMonitor(monitor, SINGLE_WORK_UNIT);
					InputStream progressStream = new MyProgressMonitorInputStream(inputStream,
							uriContentLength, LOAD_PROGRESS_INCREMENT, sourceFileReadSubMonitor,
							"Reading model content type " + sourceContentType + "...");
					// InputStream progressStream = wrapWithProgressMonitorInputStream(inputStream,
					// uriContentLength,
					// sourceFileReadSubMonitor, "Reading model content type " + sourceContentType +
					// "...", false);
					inputStream = progressStream;
				} else {
					monitor.subTask("Loading model...");
					monitor.worked(SINGLE_WORK_UNIT);
				}

				try {
					SubMonitor upgradeSubMonitor = new SubMonitor(monitor, upgradeWork);
					
					// With the document's URI, so its references to other documents are kept as they are.
					InputStream upgradedInputStream = modelUpgrader.upgradeModel(inputStream, uri,
							sourceContentType, targetContentType, upgradeSubMonitor);
					inputStream = upgradedInputStream;
					modelLoadMessage = "Upgrade successful. Loading upgraded model...";
					modelLoadSize = modelUpgrader.getUpgradedFileSize();
				} catch (ResourceLoadException rle) {
					String errorMessage = "Unable to parse and load version content type "
							+ sourceContentType + " model file (" + rle.getDiagnostics().length
							+ " errors)";
					IOException ioe = new IOException(errorMessage);
					ioe.initCause(rle);
					throw ioe;
				}

			} else {
				logger.debug("No upgrade needed for content type '" + sourceContentType + "'");
				modelLoadMessage = "Parsing RML...";
				modelLoadSize = uriContentLength;
				monitor.beginTask("Loading model ...", totalWork);
			}

			if (modelLoadSize != -1) {
				SubMonitor upgradedFileReadSubMonitor = new SubMonitor(monitor, SINGLE_WORK_UNIT);
				InputStream progressStream = new MyProgressMonitorInputStream(
						new BufferedInputStream(inputStream), modelLoadSize,
						LOAD_PROGRESS_INCREMENT, upgradedFileReadSubMonitor, modelLoadMessage) {

					@Override
					public void close() throws IOException {
						super.close();
						monitor.done();
					}
				};
				// InputStream progressStream = wrapWithProgressMonitorInputStream(inputStream,
				// modelLoadSize,
				// upgradedFileReadSubMonitor, modelLoadMessage, true);
				inputStream = progressStream;
			} else {
				monitor.worked(SINGLE_WORK_UNIT);
			}
		} catch (ModelEvolutionException e) {
			monitor.done();
			IOException ioe = new IOException(e.getMessage());
			ioe.initCause(e);
			throw ioe;
		} finally {
			// Now closed by the ProgressStream
			// monitor.done();
		}

		return inputStream;
	}

	private ProgressMonitorInputStream wrapWithProgressMonitorInputStream(InputStream inputStream,
			int contentLength, Monitor fileReadSubMonitor, String loadMessage,
			final boolean closeMainMonitorWhenComplete) {

		final NumberFormat percentFormat = new DecimalFormat("#0");
		final String subTaskMessage = "Loaded {0} of {1} bytes ({2}%)";

		ProgressMonitorInputStream progressStream = new ProgressMonitorInputStream(inputStream,
				contentLength, LOAD_PROGRESS_INCREMENT, fileReadSubMonitor, loadMessage) {

			@Override
			protected void updateMonitor(long bytesRead, long size, Monitor monitor) {
				double percent = bytesRead * 100 / size;
				String message = MessageFormat.format(subTaskMessage, new Object[] {
						new Long(bytesRead), new Long(size), percentFormat.format(percent) });
				monitor.subTask(message);
				monitor.worked(LOAD_PROGRESS_INCREMENT);
			}
		};

		return progressStream;
	}

	public static class MyProgressMonitorInputStream extends ProgressMonitorInputStream {

		public static final NumberFormat percentFormat = new DecimalFormat("#0");
		public static final String subTaskMessage = "Loaded {0} of {1} bytes ({2}%)";

		public MyProgressMonitorInputStream(InputStream in, long bytesTotal, int updateIncrement,
				Monitor monitor, String taskName) {
			super(in, bytesTotal, updateIncrement, monitor, taskName);
		}

		@Override
		protected void updateMonitor(long bytesRead, long size, Monitor monitor) {
			// NumberFormat percentFormat = new DecimalFormat("#0");
			// String subTaskMessage = "Loaded {0} of {1} bytes ({2}%)";
			double percent = bytesRead * 100 / size;
			String message = MessageFormat.format(subTaskMessage, new Object[] {
					new Long(bytesRead), new Long(size), percentFormat.format(percent) });
			monitor.subTask(message);
			//System.out.println("Update monitor with message: " + message);
			monitor.worked(LOAD_PROGRESS_INCREMENT);
		}
	}

}
