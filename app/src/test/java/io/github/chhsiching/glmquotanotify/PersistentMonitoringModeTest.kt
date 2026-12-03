package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeyCipher
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PersistentMonitoringModeTest {
    @Test
    fun `the selected mode survives reopening device storage`() = runTest {
        val dir = File("build/tmp/monitoring-mode-${System.nanoTime()}")
        val cipher = object : KeyCipher {
            override fun encrypt(plain: ByteArray) = plain
            override fun decrypt(blob: ByteArray) = blob
        }
        FileAccountStore(dir, cipher).saveMonitoringMode(MonitoringMode.ON_DEMAND)
        assertThat(FileAccountStore(dir, cipher).monitoringMode()).isEqualTo(MonitoringMode.ON_DEMAND)
    }
}
