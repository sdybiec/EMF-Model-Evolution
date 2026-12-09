package com.humanfactor.emf.emodel.ui.docshots;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.ImageLoader;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable;

/**
 * Writes the documentation's captures: stills of a shell or of the whole screen, as PNG, and clips of the screen, as
 * WebM, recorded by ffmpeg from the X display the workbench runs on (Xvfb in CI). The captures go to
 * {@code -Ddocshots.out}; clips only with {@code -Ddocshots.clips=true} and ffmpeg on the path.
 */
final class Capture {

	static final Path OUT = Paths.get(System.getProperty("docshots.out", "target/docshots"));
	private static final boolean CLIPS = Boolean.getBoolean("docshots.clips");

	private static Process recording;
	private static Path recordingFile;
	private static final List<String> written = new ArrayList<String>();

	private Capture() {
	}

	/** A still of {@code shell}, as {@code name}.png. */
	static void shell(String name, Shell shell) {
		still(name, UIThreadRunnable.syncExec(() -> painted(shell)));
	}

	/** A still of the workbench window, as {@code name}.png. */
	static void screen(String name) {
		still(name, workbench());
	}

	/** The workbench window's area on the screen. */
	static Rectangle workbench() {
		return UIThreadRunnable.syncExec(
				() -> painted(org.eclipse.ui.PlatformUI.getWorkbench().getWorkbenchWindows()[0].getShell()));
	}

	/**
	 * The part of a shell that is painted, in even sizes (the video encoder needs them): from its corner (a menu
	 * bar included) to the end of its client area. Xvfb runs no window manager, and the bounds GTK reports then
	 * include a margin it never paints.
	 */
	private static Rectangle painted(Shell shell) {
		Rectangle bounds = shell.getBounds();
		Rectangle client = shell.getDisplay().map(shell, null, shell.getClientArea());
		Rectangle r = new Rectangle(bounds.x, bounds.y, client.x + client.width - bounds.x,
				client.y + client.height - bounds.y).intersection(shell.getDisplay().getBounds());
		return new Rectangle(r.x, r.y, r.width & ~1, r.height & ~1);
	}

	private static void still(String name, Rectangle bounds) {
		settle();
		Path file = OUT.resolve(name + ".png");
		UIThreadRunnable.syncExec(() -> {
			Display display = Display.getDefault();
			Image image = new Image(display, bounds.width, bounds.height);
			GC gc = new GC(display);
			try {
				gc.copyArea(image, bounds.x, bounds.y);
				ImageLoader loader = new ImageLoader();
				loader.data = new ImageData[] { image.getImageData() };
				try {
					Files.createDirectories(OUT);
				} catch (IOException e) {
					throw new IllegalStateException(e);
				}
				loader.save(file.toString(), SWT.IMAGE_PNG);
			} finally {
				gc.dispose();
				image.dispose();
			}
		});
		written.add(file.getFileName().toString());
	}

	/** Starts recording the screen to {@code name}.webm, if clips are on; {@link #stop()} ends it. */
	static void start(String name) {
		if (!CLIPS) {
			return;
		}
		stop();
		settle();
		Rectangle bounds = workbench();
		String display = System.getenv("DISPLAY");
		if (display == null) {
			throw new IllegalStateException("No DISPLAY to record: run under Xvfb (xvfb-run)");
		}
		recordingFile = OUT.resolve(name + ".webm");
		try {
			Files.createDirectories(OUT);
			recording = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "x11grab", "-draw_mouse", "0",
					"-framerate", "12", "-video_size", bounds.width + "x" + bounds.height, "-i", display + ".0+" + bounds.x + "," + bounds.y,
					"-c:v", "libvpx-vp9", "-b:v", "0", "-crf", "36", "-row-mt", "1", "-deadline", "realtime",
					"-cpu-used", "8", "-pix_fmt", "yuv420p", recordingFile.toString()).redirectErrorStream(true)
					.redirectOutput(OUT.resolve(name + ".ffmpeg.log").toFile()).start();
		} catch (IOException e) {
			throw new IllegalStateException("Could not start ffmpeg: " + e.getMessage(), e);
		}
		// Play the bot back at a pace a viewer can follow: a pause after every click, key and text entry.
		org.eclipse.swtbot.swt.finder.utils.SWTBotPreferences.PLAYBACK_DELAY = 450;
		pause(800); // let the recording start before the first action
	}

	/** Ends the recording {@link #start} began, if any. */
	static void stop() {
		if (recording == null) {
			return;
		}
		org.eclipse.swtbot.swt.finder.utils.SWTBotPreferences.PLAYBACK_DELAY = 0;
		pause(1500); // hold the last frame a moment
		try (OutputStream in = recording.getOutputStream()) {
			in.write("q".getBytes(StandardCharsets.US_ASCII));
		} catch (IOException e) {
			// ffmpeg already gone
		}
		try {
			if (!recording.waitFor(60, TimeUnit.SECONDS)) {
				recording.destroyForcibly();
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		Path log = recordingFile.resolveSibling(recordingFile.getFileName().toString().replace(".webm", ".ffmpeg.log"));
		try {
			if (Files.exists(log) && Files.size(log) == 0) {
				Files.delete(log);
			}
		} catch (IOException e) {
			// leave it
		}
		written.add(recordingFile.getFileName().toString());
		recording = null;
	}

	/** Lets the UI finish painting before a capture. */
	static void settle() {
		UIThreadRunnable.syncExec(() -> {
			Display display = Display.getDefault();
			// Park the pointer in the screen's corner, so no tooltip of what it last hovered covers the capture.
			Rectangle screen = display.getBounds();
			display.setCursorLocation(screen.x + screen.width - 1, screen.y + screen.height - 1);
			while (display.readAndDispatch()) {
				// drain
			}
		});
		pause(400);
	}

	static void pause(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	static List<String> written() {
		return written;
	}
}
