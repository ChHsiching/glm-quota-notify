package io.github.chhsiching.glmquotanotify.versioning

/**
 * The release version derived from the pushed tag.
 *
 * A tag `vMAJOR.MINOR.PATCH` (three numbers, two digits each) gives the
 * versionName `MAJOR.MINOR.PATCH` and the versionCode
 * `MAJOR*10000 + MINOR*100 + PATCH`, so `v1.2.3` is the name `1.2.3` and the
 * code `10203`. Anything else — a branch reference, no reference, or a tag
 * that does not parse — yields `null`; the caller decides what a null means.
 */
object VersionFromTag {

    data class Version(val name: String, val code: Int)

    // Leading zeros would make the name differ from the tag's spelling, so they
    // are not accepted; each part is 0..99, three parts, nothing more.
    private val TAG = Regex("""^(?:refs/tags/)?v(0|[1-9]\d?)\.(0|[1-9]\d?)\.(0|[1-9]\d?)$""")

    fun fromTag(ref: String?): Version? {
        val m = ref?.let { TAG.matchEntire(it) } ?: return null
        val (major, minor, patch) = m.destructured.let { (a, b, c) -> Triple(a.toInt(), b.toInt(), c.toInt()) }
        return Version("$major.$minor.$patch", major * 10000 + minor * 100 + patch)
    }
}
