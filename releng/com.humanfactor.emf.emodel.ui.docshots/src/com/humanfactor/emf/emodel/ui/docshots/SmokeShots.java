package com.humanfactor.emf.emodel.ui.docshots;

import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;
import org.eclipse.swtbot.swt.finder.junit.SWTBotJunit4ClassRunner;
import org.junit.Test;
import org.junit.runner.RunWith;

/** The harness alone: the workbench starts, and a still of it is written. */
@RunWith(SWTBotJunit4ClassRunner.class)
public class SmokeShots {

	@Test
	public void theWorkbench() {
		SWTWorkbenchBot bot = new SWTWorkbenchBot();
		Workbench.prepare(bot);
		Capture.screen("smoke-workbench");
	}
}
