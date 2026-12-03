package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeyCipher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The owner's accounts at rest (ticket #4): the store keeps the name the
 * owner typed and the key only through the cipher — what the phone holds on
 * disk never carries the key in clear, and nothing else written by the store
 * does either. Robolectric supplies the app's private directory; the cipher
 * is a stand-in, because the JVM has no Android Keystore — the real cipher
 * is [io.github.chhsiching.glmquotanotify.store.KeystoreCipher] and runs on
 * the phone only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoreAccountsTest {

    /** A reversible stand-in for the Keystore cipher: xor against a fixed pad,
     *  then base64. Nothing of it is Android's; it only lets the JVM prove the
     *  store's at-rest bytes, not the cipher's strength. */
    private class XorCipher : KeyCipher {
        private val pad = "gqn-test-pad".toByteArray()
        override fun encrypt(plain: ByteArray): ByteArray {
            val xored = ByteArray(plain.size) { i -> plain[i].toInt().xor(pad[i % pad.size].toInt()).toByte() }
            return java.util.Base64.getEncoder().encode(xored)
        }

        override fun decrypt(blob: ByteArray): ByteArray {
            val xored = java.util.Base64.getDecoder().decode(blob)
            return ByteArray(xored.size) { i -> xored[i].toInt().xor(pad[i % pad.size].toInt()).toByte() }
        }
    }

    private fun store(dir: File): FileAccountStore = FileAccountStore(dir, XorCipher())

    @Test
    fun `the store keeps the name the owner typed and never the key in clear`() = runTest {
        val dir = File(System.getProperty("java.io.tmpdir"), "gqn-store-${System.nanoTime()}")
        val key = "5f2c8e91d4a7b3f0e6c1a9d8b2f4e7c3.aB3xY9kL2mQ5wR7t"
        store(dir).addAccount("小明的作业机", key)

        // the account round-trips: the name is what was typed, the key decodes
        val accounts = store(dir).accounts()
        assertThat(accounts).hasSize(1)
        assertThat(accounts[0].name).isEqualTo("小明的作业机")
        assertThat(accounts[0].key).isEqualTo(key)
        // the plan's name is never the account's name
        assertThat(accounts[0].name).isNotEqualTo("Pro")

        // what the phone keeps: no file in the app's private storage holds the
        // key, whole or in a run long enough to be the key
        dir.walkTopDown().filter { it.isFile }.forEach { f ->
            val text = f.readText()
            assertThat(text).doesNotContain(key)
            assertThat(text).doesNotContain(key.take(20))
        }
    }

    @Test
    fun `a second account joins the first and both survive a reopen`() = runTest {
        val dir = File(System.getProperty("java.io.tmpdir"), "gqn-store-${System.nanoTime()}")
        store(dir).addAccount("小明的作业机", "key-one-aaaaaaaaaaaaaaaaaaaa")
        store(dir).addAccount("138 0013 8000", "key-two-bbbbbbbbbbbbbbbbbbbb")

        val accounts = store(dir).accounts()
        assertThat(accounts.map { it.name }).containsExactly("小明的作业机", "138 0013 8000").inOrder()
    }
}
