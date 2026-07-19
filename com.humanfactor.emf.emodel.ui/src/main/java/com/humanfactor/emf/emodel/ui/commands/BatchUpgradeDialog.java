package com.humanfactor.emf.emodel.ui.commands;

import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import com.humanfactor.emf.emodel.ui.Messages;

/** Collects the inputs for a batch-upgrade launch: configurer FQN, input/output folders, ext, strict. */
public class BatchUpgradeDialog extends Dialog {

	private Text configurer;
	private Text input;
	private Text output;
	private Text ext;
	private Button strict;

	private String configurerValue;
	private String inputValue;
	private String outputValue;
	private String extValue;
	private boolean strictValue;

	public BatchUpgradeDialog(Shell shell, String defaultConfigurer, String defaultExt) {
		super(shell);
		this.configurerValue = defaultConfigurer;
		this.inputValue = "data/old";
		this.outputValue = "data/upgraded";
		this.extValue = defaultExt;
	}

	@Override
	protected void configureShell(Shell shell) {
		super.configureShell(shell);
		shell.setText(Messages.batch_dialogTitle);
	}

	@Override
	protected Control createDialogArea(Composite parent) {
		Composite root = (Composite) super.createDialogArea(parent);
		root.setLayout(new GridLayout(2, false));
		configurer = field(root, Messages.batch_field_configurer, configurerValue);
		input = field(root, Messages.batch_field_input, inputValue);
		output = field(root, Messages.batch_field_output, outputValue);
		ext = field(root, Messages.batch_field_ext, extValue);
		new Label(root, SWT.NONE).setText(Messages.batch_field_strict);
		strict = new Button(root, SWT.CHECK);
		strict.setText(Messages.batch_check_failIsolate);
		return root;
	}

	private Text field(Composite parent, String label, String initial) {
		new Label(parent, SWT.NONE).setText(label);
		Text text = new Text(parent, SWT.BORDER);
		GridData gd = new GridData(SWT.FILL, SWT.CENTER, true, false);
		gd.widthHint = 320;
		text.setLayoutData(gd);
		text.setText(initial == null ? "" : initial);
		return text;
	}

	@Override
	protected void okPressed() {
		configurerValue = configurer.getText().trim();
		inputValue = input.getText().trim();
		outputValue = output.getText().trim();
		extValue = ext.getText().trim();
		strictValue = strict.getSelection();
		super.okPressed();
	}

	public String configurer() {
		return configurerValue;
	}

	public String input() {
		return inputValue;
	}

	public String output() {
		return outputValue;
	}

	public String ext() {
		return extValue;
	}

	public boolean strict() {
		return strictValue;
	}
}
