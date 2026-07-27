// The archetype delegates the actual project layout to ProjectScaffold (the same JDK engine the
// Eclipse New Project wizard uses), so the reactor (parent + model bundle + consumer round-trip) is
// generated from ONE place and never drifts. The archetype's own templates are only a throwaway stub;
// this script Grape-resolves emodel-tools-core, then regenerates the project through ProjectScaffold.
import groovy.grape.Grape
import java.nio.file.Path

def props = request.properties
def emodelVersion = props['emodelVersion']
def artifactId = request.artifactId
def projectDir = new File(request.outputDirectory, artifactId)

// (1) Put emodel-tools-core on this script's classloader (resolves transitively; the SNAPSHOT resolves
//     from the local repo, a release from wherever the archetype itself came from). changing:true so a
//     SNAPSHOT is re-checked against the repo instead of served stale from Grape's cache — otherwise a
//     freshly-installed framework SNAPSHOT would be ignored on the next generate.
Grape.grab(group: 'com.humanfactor.emf', module: 'emodel-tools-core', version: emodelVersion,
        changing: true, classLoader: this.class.classLoader)
def specClass = Class.forName('com.humanfactor.emf.tools.EModelProjectSpec')
def scaffoldClass = Class.forName('com.humanfactor.emf.tools.ProjectScaffold')

// (2) Build the spec from the archetype properties.
def spec = specClass.getDeclaredConstructor().newInstance()
spec.setGroupId(props['groupId'])
spec.setArtifactId(artifactId)
spec.setBasePackage(props['package'])
spec.setModelName(props['modelName'])
spec.setInitialVersion(props['initialVersion'])
spec.setNsUriBase(props['nsUriBase'])
spec.setHost(props['host'])
spec.setModelFileBaseName(props['modelFileBaseName'])
spec.setEmodelVersion(emodelVersion)
spec.setExample(Boolean.parseBoolean(props['example'] ?: 'true'))
spec.setGenerated(Boolean.parseBoolean(props['generated'] ?: 'false'))
// Option B split takes precedence over 'example' (ProjectScaffold dispatches on isSplit first).
spec.setSplit(Boolean.parseBoolean(props['split'] ?: 'false'))
// Packaging of a split reactor's generated modules: 'tycho' for eclipse-plugin PDE projects, else Maven.
if ('tycho'.equalsIgnoreCase((props['packaging'] ?: 'maven').trim())) {
	def styleClass = Class.forName('com.humanfactor.emf.tools.EModelProjectSpec$PackagingStyle')
	spec.setPackaging(Enum.valueOf(styleClass, 'TYCHO'))
	// The framework runtime p2 site a Tycho split's .target resolves the framework bundles from.
	if (props['frameworkP2Repo']) {
		spec.setFrameworkP2Repo(props['frameworkP2Repo'])
	}
}

// (3) Replace the stub with ProjectScaffold's output. Delete the stub files first (ProjectScaffold is
//     non-destructive and would otherwise skip an existing pom.xml), then regenerate.
projectDir.eachFileRecurse { it.delete() }
projectDir.listFiles()?.each { it.deleteDir() }
scaffoldClass.getMethod('generate', specClass, Path).invoke(null, spec, projectDir.toPath())
def shape = spec.isSplit() ? 'a living/legacy/migration split reactor'
        : (spec.isExample() ? 'a reactor (model + consumer)' : 'a model project')
println "EModel archetype: generated ${shape} via ProjectScaffold into ${projectDir}"
