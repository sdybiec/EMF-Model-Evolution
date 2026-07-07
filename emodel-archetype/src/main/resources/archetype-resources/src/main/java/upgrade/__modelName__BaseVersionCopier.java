package ${package}.upgrade;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.emodel.upgrade.copier.NameMatchingVersionCopier;

/**
 * Base copier for ${modelName} version steps. It matches source and target features by
 * name and reads the version from the root nsURI (segment 1 of the URI path). Each
 * per-step copier extends this and overrides only the hooks its schema delta requires:
 * {@code copyAttribute}, {@code copyContainment}, {@code finalize},
 * {@code getTargetEPackage}.
 *
 * <p>Generate a per-step copier + migrator with the emodel-maven-plugin:
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:new-migrator \
 *     -Demf.modelName=${modelName} -Demf.sourceVersion=${initialVersion} -Demf.targetVersion=<next> \
 *     -Demf.basePackage=${package} -Demf.outputDirectory=src/main/java
 * }</pre>
 */
public abstract class ${modelName}BaseVersionCopier extends NameMatchingVersionCopier {

	private static final long serialVersionUID = 1L;

	private MetadataExtractor extractor;

	public ${modelName}BaseVersionCopier(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	protected MetadataExtractor getMetadataExtractor() {
		if (extractor == null) {
			// Read the version from URI path segment 1, e.g. .../${modelName}/1.0.0 -> 1.0.0
			extractor = new URISegmentMetadataExtractor(0, 0, 1, "http");
		}
		return extractor;
	}
}
