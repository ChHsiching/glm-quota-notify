package io.github.chhsiching.glmquotanotify.versioning

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import org.junit.Test

class VersionFromTagTest {

    @Test
    fun `a three-part tag gives the name and the code`() {
        assertThat(VersionFromTag.fromTag("refs/tags/v1.2.3"))
            .isEqualTo(VersionFromTag.Version("1.2.3", 10203))
    }

    @Test
    fun `a two-digit minor encodes as two digits`() {
        assertThat(VersionFromTag.fromTag("refs/tags/v1.12.3"))
            .isEqualTo(VersionFromTag.Version("1.12.3", 11203))
    }

    @Test
    fun `a bare tag name parses like the runner ref`() {
        assertThat(VersionFromTag.fromTag("v1.2.3"))
            .isEqualTo(VersionFromTag.Version("1.2.3", 10203))
    }

    @Test
    fun `no reference gives no version`() {
        assertThat(VersionFromTag.fromTag(null)).isNull()
    }

    @Test
    fun `a branch reference is not a tag`() {
        assertThat(VersionFromTag.fromTag("refs/heads/v1.2.3")).isNull()
    }

    @Test
    fun `a non-numeric tag is malformed`() {
        assertThat(VersionFromTag.fromTag("refs/tags/v1.2.x")).isNull()
    }

    @Test
    fun `a two-part tag is malformed`() {
        assertThat(VersionFromTag.fromTag("refs/tags/v1.2")).isNull()
    }

    @Test
    fun `a four-part tag is malformed`() {
        assertThat(VersionFromTag.fromTag("refs/tags/v1.2.3.4")).isNull()
    }

    @Test
    fun `a leading zero is malformed so the name cannot differ from the tag`() {
        listOf("v01.2.3", "v1.02.3", "v1.2.03").forEach { tag ->
            assertWithMessage("tag: %s", tag).that(VersionFromTag.fromTag(tag)).isNull()
        }
    }

    @Test
    fun `components accept zero through 99 and reject 100`() {
        assertThat(VersionFromTag.fromTag("v0.0.0"))
            .isEqualTo(VersionFromTag.Version("0.0.0", 0))
        assertThat(VersionFromTag.fromTag("v99.99.99"))
            .isEqualTo(VersionFromTag.Version("99.99.99", 999999))
        listOf("v100.0.0", "v0.100.0", "v0.0.100").forEach { tag ->
            assertWithMessage("tag: %s", tag).that(VersionFromTag.fromTag(tag)).isNull()
        }
    }

    @Test
    fun `a directory without a repository gives no tag`() {
        val directory = File(System.getProperty("java.io.tmpdir"))
        assertThat(directory.isDirectory).isTrue()
        assertThat(HeadTag.of(directory)).isNull()
    }
}
