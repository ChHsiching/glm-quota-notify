package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmApi
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.api.OkHttpGlmApi
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger

/**
 * A key that goes through the real GlmApi must never reach the log: what is
 * logged during a run with the key holds no key, while the mock server proves
 * the key was actually sent (so the assertion is not vacuous).
 */
class GlmApiNeverLogsKeyTest {

    private lateinit var server: MockWebServer
    private lateinit var api: GlmApi

    private val key = "5f2c8e91d4a7b3f0e6c1a9d8b2f4e7c3.aB3xY9kL2mQ5wR7t"
    private val body = """
        {"code":200,"msg":"操作成功","data":{"limits":[
          {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":12000,"currentValue":4560,"remaining":7440,"percentage":38,"nextResetTime":1795686120000},
          {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":31800,"remaining":28200,"percentage":53,"nextResetTime":1796045700000}],
          "level":"pro"},"success":true}
    """.trimIndent()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = OkHttpGlmApi(key = key, host = server.url("/").toString().trimEnd('/'))
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `a run with the key logs nothing that holds the key`() = runTest {
        // Capture everything the JVM writes while the calls run: the java.util
        // logging tree and the standard streams.
        val logRecords = CopyOnWriteArrayList<LogRecord>()
        val root = Logger.getLogger("")
        val originalRootLevel = root.level
        val handler = object : Handler() {
            override fun publish(record: LogRecord) {
                record.level != Level.OFF && logRecords.add(record)
            }

            override fun flush() {}
            override fun close() {}
        }
        val originalOut = System.out
        val originalErr = System.err
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        root.addHandler(handler)
        root.level = Level.ALL
        System.setOut(PrintStream(out, true, Charsets.UTF_8))
        System.setErr(PrintStream(err, true, Charsets.UTF_8))
        try {
            server.enqueue(MockResponse().setResponseCode(200).setBody(body))
            server.enqueue(MockResponse().setResponseCode(200).setBody(body))
            api.allowances()
            api.resets()
        } finally {
            System.setOut(originalOut)
            System.setErr(originalErr)
            root.removeHandler(handler)
            root.level = originalRootLevel
        }

        // The key really flowed on the wire, twice.
        assertThat(server.requestCount).isEqualTo(2)
        assertThat(server.takeRequest().getHeader("Authorization")).isEqualTo(key)

        // Neither the logging tree nor the standard streams hold the key, its
        // halves, or an Authorization header at all.
        val logged = buildString {
            append(out.toString("UTF-8"))
            append(err.toString("UTF-8"))
            logRecords.forEach { append(it.getMessage()); append(' ') }
        }
        assertThat(logged).doesNotContain(key)
        assertThat(logged).doesNotContain(key.substringBefore('.'))
        assertThat(logged).doesNotContain(key.substringAfter('.'))
        assertThat(logged).doesNotContain("Authorization")
    }
}
