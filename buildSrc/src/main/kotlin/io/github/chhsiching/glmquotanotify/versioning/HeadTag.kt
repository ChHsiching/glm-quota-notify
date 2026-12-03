package io.github.chhsiching.glmquotanotify.versioning

import java.io.File

/**
 * The tag name HEAD sits on, from `git describe --tags --exact-match`, or
 * `null` when HEAD carries no tag (a branch) or git is not available. The
 * build script calls this for a local build; on the runner the workflow's
 * `GITHUB_REF` wins and this never runs.
 */
object HeadTag {

    fun of(projectDir: File): String? = runCatching {
        val p = ProcessBuilder("git", "describe", "--tags", "--exact-match", "HEAD")
            .directory(projectDir)
            .redirectErrorStream(true)
            .start()
        val out = p.inputStream.bufferedReader().readText().trim()
        p.waitFor()
        if (p.exitValue() == 0) out.takeIf { it.isNotEmpty() } else null
    }.getOrNull()
}
