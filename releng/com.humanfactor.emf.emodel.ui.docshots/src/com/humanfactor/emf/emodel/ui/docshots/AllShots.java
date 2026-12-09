package com.humanfactor.emf.emodel.ui.docshots;

import org.junit.runner.RunWith;
import org.junit.runners.Suite;
import org.junit.runners.Suite.SuiteClasses;

/**
 * Every capture, in the order a developer meets the workflows: each builds on the project the one before it
 * left. A single class still runs on its own ({@code -Dtest=EvolveShots}); it then makes what it needs.
 */
@RunWith(Suite.class)
@SuiteClasses({ GoldenPathShots.class, EvolveShots.class, RunShots.class, AdoptShots.class })
public class AllShots {
}
