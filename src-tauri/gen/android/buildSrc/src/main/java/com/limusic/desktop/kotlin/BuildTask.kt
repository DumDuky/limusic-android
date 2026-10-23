import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import org.apache.tools.ant.taskdefs.condition.Os
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction
import javax.inject.Inject
import org.gradle.process.ExecOperations

/**
 * Builds `libapp_lib.so` for one Android ABI and copies it into `jniLibs`.
 *
 * Upstream this task shells out to `tauri android android-studio-script`, which creates a symlink
 * from `target/<triple>/<profile>/libapp_lib.so` into `jniLibs`. On Windows that needs Developer
 * Mode (SeCreateSymbolicLinkPrivilege), and a build on a normal account fails with "Creation
 * symbolic link is not allowed for this system". A copy is what the APK needs anyway, so this runs
 * the same cargo invocation the Tauri CLI would and copies the artifact.
 */
abstract class BuildTask : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @Input
    var rootDirRel: String? = null
    @Input
    var projectDir: String? = null
    @Input
    var target: String? = null
    @Input
    var release: Boolean? = null

    @TaskAction
    fun assemble() {
        runBuild()
    }

    fun runBuild() {
        val rootDirRel = rootDirRel ?: throw GradleException("rootDirRel cannot be null")
        val target = target ?: throw GradleException("target cannot be null")
        val release = release ?: throw GradleException("release cannot be null")
        val appDir = File(projectDir ?: throw GradleException("projectDir cannot be null"))
        val projectRoot = File(appDir, rootDirRel).canonicalFile

        val triple = when (target) {
            "aarch64" -> "aarch64-linux-android"
            "armv7" -> "armv7-linux-androideabi"
            "i686" -> "i686-linux-android"
            "x86_64" -> "x86_64-linux-android"
            else -> throw GradleException("unknown android target: $target")
        }
        val abi = when (target) {
            "aarch64" -> "arm64-v8a"
            "armv7" -> "armeabi-v7a"
            "i686" -> "x86"
            "x86_64" -> "x86_64"
            else -> throw GradleException("unknown android target: $target")
        }

        val cargo = if (Os.isFamily(Os.FAMILY_WINDOWS)) "cargo.exe" else "cargo"
        val args = mutableListOf(
            cargo,
            "build",
            "--package",
            "limusic-app",
            "--manifest-path",
            "Cargo.toml",
            "--target",
            triple,
            "--features",
            "tauri/custom-protocol",
            "--lib",
        )
        if (release) args.add("--release")

        execOperations.exec {
            workingDir(projectRoot)
            commandLine(args)
        }.assertNormalExitValue()

        val profile = if (release) "release" else "debug"
        // The Cargo workspace target directory is the repository root's, one level above src-tauri.
        val built = File(projectRoot, "../target/$triple/$profile/libapp_lib.so")
        if (!built.isFile) {
            throw GradleException("cargo did not produce ${built.path}")
        }
        val jniDir = File(appDir, "src/main/jniLibs/$abi")
        jniDir.mkdirs()
        Files.copy(
            built.toPath(),
            File(jniDir, "libapp_lib.so").toPath(),
            StandardCopyOption.REPLACE_EXISTING,
        )
    }
}
