package xyz.block.kotlinformatter

import java.io.File
import java.io.InputStream
import java.nio.file.FileVisitResult
import java.nio.file.Path
import kotlin.io.path.*

/** Configuration for the formatter. */
internal data class FormattingConfigs private constructor(val formattables: List<Formattable>, val dryRun: Boolean) {
  companion object {
    fun forWorkingDir(paths: List<String>, dryRun: Boolean = false): FormattingConfigs {
      val files = expandFileNamesFromWorkingDir(paths)
      return FormattingConfigs(files, dryRun)
    }

    fun forPreCommit(paths: List<String>, dryRun: Boolean = false): FormattingConfigs {
      val root = Path(GitProcessRunner.run("rev-parse", "--show-toplevel").trim())
      val filters = gitPathFilters(root, paths)
      val files = if (filters.isEmpty()) emptyList() else GitStagingService.getStagedFormattableObjects(root, filters)
      return FormattingConfigs(files, dryRun)
    }

    fun forPrePush(paths: List<String>, dryRun: Boolean = false, commitRef: String): FormattingConfigs {
      val root = Path(GitProcessRunner.run("rev-parse", "--show-toplevel").trim())
      val filters = gitPathFilters(root, paths)
      val files = if (filters.isEmpty()) emptyList() else GitStagingService.getCommittedBlobs(root, commitRef, filters)
      return FormattingConfigs(files, dryRun)
    }

    fun forStdStreams(inputStream: InputStream, output: (String) -> Unit): FormattingConfigs {
      return FormattingConfigs(listOf(FormattableStdStreams(inputStream, output)), false)
    }

    private fun gitPathFilters(root: Path, paths: List<String>): List<String> {
      if (paths.isEmpty()) return listOf(".")
      val workingDir = File(System.getProperty("user.dir"))
      return paths.mapNotNull { path ->
        val resolved = workingDir.resolve(path).canonicalFile.toPath()
        if (resolved == root) return listOf(".")
        if (resolved.startsWith(root)) resolved.relativeTo(root).invariantSeparatorsPathString else null
      }
    }

    @OptIn(ExperimentalPathApi::class)
    private fun expandFileNamesFromWorkingDir(args: List<String>): List<Formattable> {
      val result = mutableListOf<Formattable>()
      args
        // Filter out any arguments that don't exist on the file system, otherwise we get exceptions
        // during the tree walk later.
        .filter { Path(it).exists() }
        // Filter out any arguments that are already inside a gradle build dir. The visitor function
        // below will prevent traversing into gradle build directories, but doesn't catch the case
        // where we start the walk from inside the build directory, so this catches that case.
        .filterNot { Path(it).isInGradleBuildDir() }
        // Walk the file tree and add all .kt files to the result list. Skip subtrees that are
        // gradle build directories.
        .forEach { arg ->
          Path(arg).visitFileTree {
            onPreVisitDirectory { path, _ ->
              if (path.isGradleBuildDir()) {
                return@onPreVisitDirectory FileVisitResult.SKIP_SUBTREE
              }
              return@onPreVisitDirectory FileVisitResult.CONTINUE
            }
            onVisitFile { path, _ ->
              if (path.isKtFile()) {
                result.add(FormattableFile(path.toFile()))
              }
              return@onVisitFile FileVisitResult.CONTINUE
            }
          }
        }

      return result
    }

    private fun Path.isKtFile() = isRegularFile() && extension == "kt"

    /** Heuristic-based function to see if a given path is a gradle build directory. */
    private fun Path.isGradleBuildDir(): Boolean {
      return (name == "build" && isDirectory() && resolveSibling("build.gradle.kts").exists())
    }

    /** Recursive function to see if the given path or any of its parents are a gradle build directory. */
    private fun Path.isInGradleBuildDir(): Boolean {
      return isGradleBuildDir() || parent?.isInGradleBuildDir() == true
    }
  }
}
