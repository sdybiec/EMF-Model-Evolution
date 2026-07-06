package com.humanfactor.emf.emodel.manager.test.util;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ParseOptions {

	/**
	 * @param args
	 */
	public static void main(String[] args) throws Exception {
		File optionsFile = new File("temp/options.txt");
		// String optionsText = readTextFile(optionsFile, null);

		String[] textFileLines = null;

		String textLine;
		ArrayList<String> lines = new ArrayList<String>();
		BufferedReader bufferedReader = null;

		try {
			bufferedReader = new BufferedReader(new FileReader(optionsFile));

			while ((textLine = bufferedReader.readLine()) != null) {
				lines.add(textLine);
			}

		} catch (IOException e) {
		} finally {
			try {
				if (bufferedReader != null)
					bufferedReader.close();
			} catch (Exception e) {
			}
		}
		// Convert array list to array of strings.

		textFileLines = new String[lines.size()];

		for (int i = 0; i < lines.size(); i++) {
			textFileLines[i] = (String) lines.get(i);
		}

		System.out.println("Options file has " + textFileLines.length + " lines.");

		int count = 0;
		for (int i = 0; i < textFileLines.length; i++) {
			String regExPatternString = "(^\\w+) \\((\\w+), ([a-zA-Z]+)[/]*([a-zA-Z]*)\\)";
			Pattern regExPattern = Pattern.compile(regExPatternString);
			Matcher matcher = regExPattern.matcher(textFileLines[i]);
			if (matcher.find()) {

				MatchResult matchResult = matcher.toMatchResult();

				String optionKey = matchResult.group(1);
				String optionKeyLiteral = optionKey.replaceAll("OPTION_", "");
				// System.out.println(optionKey + " = " + optionKeyLiteral);
				String valueClass = matchResult.group(2);
				String loadSaveType1 = matchResult.group(3);
				String loadSaveType2 = "";
				//System.out.println("group count = " + matchResult.groupCount());
				if (matchResult.groupCount() > 3) {
					//System.out.println("Found");
					loadSaveType2 = matchResult.group(4);
				}

				System.out.println(optionKey + ", " + loadSaveType1 + ", " + loadSaveType2);
				if (valueClass.equals("Boolean")) {
					// System.out.println("<eLiterals name=\"" + optionKey +
					// "\" value=\"" + count++ + "\" literal=\""
					// + optionKeyLiteral + "\"/>");
					// System.out.println("optionKeys.add(createLoadOptionKey(LoadOptionKeyType."
					// + optionKey + ", OptionDataType.BOOLEAN));");
				} else if (valueClass.equals("Integer")) {
					// System.out.println("<eLiterals name=\"" + optionKey +
					// "\" value=\"" + count++ + "\" literal=\""
					// + optionKeyLiteral + "\"/>");
					// System.out.println("optionKeys.add(createLoadOptionKey(LoadOptionKeyType."
					// + optionKey + ", OptionDataType.INTEGER));");
				} else if (valueClass.equals("String")) {
					// System.out.println("<eLiterals name=\"" + optionKey +
					// "\" value=\"" + count++ + "\" literal=\""
					// + optionKeyLiteral + "\"/>");
					// System.out.println("optionKeys.add(createLoadOptionKey(LoadOptionKeyType."
					// + optionKey + ", OptionDataType.STRING));");
				} else {

				}

				for (int j = 0; j < matchResult.groupCount() + 1; j++) {
					//System.out.println(matchResult.group(j));
				}

			} else {

			}
		}
	}

	public static String readTextFile(java.io.File file, String encoding) throws IOException {
		StringBuffer contents = new StringBuffer((int) file.length());

		BufferedReader bufferedReader;

		String safeEncoding = (encoding == null) ? "" : encoding;

		if (safeEncoding.length() > 0) {
			bufferedReader = new BufferedReader(new InputStreamReader(new FileInputStream(file), safeEncoding));
		} else {
			bufferedReader = new BufferedReader(new InputStreamReader(new FileInputStream(file)));
		}

		boolean eof = false;

		String contentLine = "";
		String eolChar = "\n";

		while (!eof) {
			contentLine = bufferedReader.readLine();

			if (contentLine == null) {
				eof = true;
			} else {
				contents.append(contentLine);
				contents.append(eolChar);
			}
		}

		bufferedReader.close();

		return contents.toString();
	}

}
