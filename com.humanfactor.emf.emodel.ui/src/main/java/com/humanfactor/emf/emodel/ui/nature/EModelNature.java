package com.humanfactor.emf.emodel.ui.nature;

import org.eclipse.core.resources.ICommand;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.resources.IProjectNature;
import org.eclipse.core.runtime.CoreException;

/**
 * The EModel project nature. Marks a project as EModel-managed and owns the {@link EModelBuilder}
 * lifecycle: {@link #configure()} installs the builder, {@link #deconfigure()} removes it. Adding or
 * removing the nature id (via {@code IProject.setDescription}) triggers these automatically.
 */
public class EModelNature implements IProjectNature {

	/**
	 * The registered nature id: {@code <plugin-id>.<extension-id>} = the {@code com.humanfactor.emf.emodel.ui}
	 * bundle's {@code nature} extension. It MUST include the {@code .ui} segment — {@code setDescription}
	 * validates the nature set against the registry, so a mismatched id fails with the opaque
	 * "Problems encountered while setting project description".
	 */
	public static final String NATURE_ID = "com.humanfactor.emf.emodel.ui.nature";

	private IProject project;

	public void configure() throws CoreException {
		IProjectDescription desc = project.getDescription();
		ICommand[] commands = desc.getBuildSpec();
		for (ICommand c : commands) {
			if (EModelBuilder.BUILDER_ID.equals(c.getBuilderName())) {
				return;
			}
		}
		ICommand command = desc.newCommand();
		command.setBuilderName(EModelBuilder.BUILDER_ID);
		ICommand[] with = new ICommand[commands.length + 1];
		System.arraycopy(commands, 0, with, 0, commands.length);
		with[commands.length] = command;
		desc.setBuildSpec(with);
		project.setDescription(desc, null);
	}

	public void deconfigure() throws CoreException {
		IProjectDescription desc = project.getDescription();
		ICommand[] commands = desc.getBuildSpec();
		for (int i = 0; i < commands.length; i++) {
			if (EModelBuilder.BUILDER_ID.equals(commands[i].getBuilderName())) {
				ICommand[] without = new ICommand[commands.length - 1];
				System.arraycopy(commands, 0, without, 0, i);
				System.arraycopy(commands, i + 1, without, i, commands.length - i - 1);
				desc.setBuildSpec(without);
				project.setDescription(desc, null);
				return;
			}
		}
	}

	public IProject getProject() {
		return project;
	}

	public void setProject(IProject project) {
		this.project = project;
	}
}
