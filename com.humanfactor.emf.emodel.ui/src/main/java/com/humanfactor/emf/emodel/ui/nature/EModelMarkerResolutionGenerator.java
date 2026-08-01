package com.humanfactor.emf.emodel.ui.nature;

import org.eclipse.core.resources.IMarker;
import org.eclipse.ui.IMarkerResolution;
import org.eclipse.ui.IMarkerResolutionGenerator2;

import com.humanfactor.emf.tools.engine.ProjectCheckEngine;

import com.humanfactor.emf.emodel.ui.Messages;

/**
 * Supplies the quick-fixes for EModel Problem markers, keyed by the marker's {@code category}
 * attribute (set by {@link EModelBuilder} from the {@link ProjectCheckEngine} finding):
 * <ul>
 *   <li>missing migrator → open the <b>New Migrator</b> wizard for the step;</li>
 *   <li>coverage gap / unimplemented hook → open the step's copier;</li>
 *   <li>missing test → <b>Generate the migration test</b> for the step, or <b>Generate all</b> at once;</li>
 *   <li>runtime adapter not generated → <b>Generate Runtime Adapter</b>;</li>
 *   <li>stale/missing .evolution snapshot → <b>Write Evolution Resource</b>;</li>
 *   <li>version-free baseline → <b>Assign a Version (Strategy B)</b> via the Adopt wizard;</li>
 *   <li>artifact drift → <b>Reconcile Project</b> (plugin.xml / MANIFEST.MF / build.properties back to canonical);</li>
 *   <li>generated tip code missing → <b>Generate Model Code</b>;</li>
 *   <li>lineage integrity / stale terminal uri / corpus integrity → explain the finding.</li>
 * </ul>
 * Every actionable finding proposes its own next step, so the tool pulls the developer to the fix.
 */
public class EModelMarkerResolutionGenerator implements IMarkerResolutionGenerator2 {

	public boolean hasResolutions(IMarker marker) {
		return getResolutions(marker).length > 0;
	}

	public IMarkerResolution[] getResolutions(IMarker marker) {
		String category = marker.getAttribute(EModelBuilder.ATTR_CATEGORY, "");
		if (ProjectCheckEngine.CAT_MISSING_MIGRATOR.equals(category)) {
			return new IMarkerResolution[] {
					new OpenWizardResolution(Messages.resolution_openMigrator_label,
							OpenWizardResolution.Kind.MIGRATOR) };
		}
		if (ProjectCheckEngine.CAT_BASELINE.equals(category)) {
			return new IMarkerResolution[] {
					new OpenWizardResolution(Messages.resolution_reversion_label,
							OpenWizardResolution.Kind.ADOPT, true) };
		}
		if (ProjectCheckEngine.CAT_STUB.equals(category) || ProjectCheckEngine.CAT_COVERAGE.equals(category)) {
			return new IMarkerResolution[] { new OpenCopierResolution() };
		}
		if (ProjectCheckEngine.CAT_MISSING_TEST.equals(category)) {
			return new IMarkerResolution[] { new GenerateTestResolution(), new GenerateAllTestsResolution() };
		}
		if (ProjectCheckEngine.CAT_RUNTIME_ADAPTER.equals(category)) {
			return new IMarkerResolution[] { new GenerateRuntimeAdapterResolution() };
		}
		if (ProjectCheckEngine.CAT_EVOLUTION.equals(category)) {
			return new IMarkerResolution[] { new WriteEvolutionResolution() };
		}
		if (ProjectCheckEngine.CAT_ARTIFACT_DRIFT.equals(category)) {
			return new IMarkerResolution[] { new ReconcileResolution() };
		}
		if (ProjectCheckEngine.CAT_GENERATED_CODE.equals(category)) {
			return new IMarkerResolution[] { new GenerateModelCodeResolution() };
		}
		if (ProjectCheckEngine.CAT_FROZEN_CUSTOMIZATION.equals(category)) {
			// The copy fix is always available; the durable model fix is offered only when the finding names
			// EOperation members (the message carries the signal phrase from ProjectCheckEngine).
			if (marker.getAttribute(IMarker.MESSAGE, "").contains("Move operation bodies to the model")) {
				return new IMarkerResolution[] { new MigrateCustomizationsResolution(),
						new MoveOperationBodiesResolution() };
			}
			return new IMarkerResolution[] { new MigrateCustomizationsResolution() };
		}
		if (ProjectCheckEngine.CAT_LINEAGE.equals(category) || ProjectCheckEngine.CAT_TERMINAL_URI.equals(category)
				|| ProjectCheckEngine.CAT_CORPUS.equals(category)) {
			return new IMarkerResolution[] { new ExplainResolution() };
		}
		return new IMarkerResolution[0];
	}
}
