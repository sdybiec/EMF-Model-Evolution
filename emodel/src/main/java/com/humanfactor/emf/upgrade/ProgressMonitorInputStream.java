package com.humanfactor.emf.upgrade;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

import org.eclipse.emf.common.util.Monitor;

/**
 * A {@link FilterInputStream} that reports read progress to a {@link Monitor} as
 * the underlying stream is consumed. Every {@code updateIncrement} bytes it calls
 * {@link #updateMonitor}, which subclasses override to translate bytes-read into
 * monitor sub-tasks / worked units.
 */
public class ProgressMonitorInputStream extends FilterInputStream {

	private final long size;
	private final int updateIncrement;
	private final Monitor monitor;

	private long bytesRead;
	private long nextUpdate;

	public ProgressMonitorInputStream(InputStream in, long bytesTotal, int updateIncrement, Monitor monitor,
			String taskName) {
		super(in);
		this.size = bytesTotal;
		this.updateIncrement = updateIncrement <= 0 ? 1 : updateIncrement;
		this.monitor = monitor;
		this.nextUpdate = this.updateIncrement;
		if (monitor != null && taskName != null) {
			monitor.subTask(taskName);
		}
	}

	@Override
	public int read() throws IOException {
		int c = super.read();
		if (c >= 0) {
			bytesRead++;
			reportProgress();
		}
		return c;
	}

	@Override
	public int read(byte[] b, int off, int len) throws IOException {
		int n = super.read(b, off, len);
		if (n > 0) {
			bytesRead += n;
			reportProgress();
		}
		return n;
	}

	private void reportProgress() {
		if (monitor == null || size <= 0) {
			return;
		}
		while (bytesRead >= nextUpdate) {
			updateMonitor(Math.min(bytesRead, size), size, monitor);
			nextUpdate += updateIncrement;
		}
	}

	/**
	 * Called every {@code updateIncrement} bytes. Default is a no-op; subclasses
	 * report to the monitor.
	 */
	protected void updateMonitor(long bytesRead, long size, Monitor monitor) {
		// no-op by default
	}
}
