package io.github.oviron.libconcord

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.oviron.libconcord.example.CoreSession
import io.github.oviron.libconcord.example.ExampleVpnService
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** The library as an app has it, with the real core. */
@RunWith(AndroidJUnit4::class)
class CoreTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val profile = File(context.filesDir, "config.yaml")

    @Before
    fun load() {
        Concord.load(context.applicationInfo.nativeLibraryDir)
        Concord.assertReady()
    }

    @After
    fun clearHost() {
        Concord.setPlatformHost(null)
    }

    @Test
    fun theCoreAnswersForAndroid() = CoreSession().use { core ->
        val hello = core.call(
            "core.hello",
            JSONObject()
                .put("protocol", JSONObject().put("min", 1).put("max", 1))
                .put("client", JSONObject().put("name", "test").put("version", "0")),
        )
        assertEquals(1, hello.getInt("protocol"))
        assertEquals("android", hello.getJSONObject("platform").getString("os"))
    }

    @Test
    fun aConnectionAsksTheHostToProtectItAndWhoseItIs() {
        val host = RecordingHost(context.packageName)
        assertEquals(0, Concord.setPlatformHost(host))
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            thread { runCatching { server.accept().use { it.getOutputStream().write("hello".toByteArray()) } } }
            val port = freePort()
            CoreSession().use { core ->
                // Only a connection of the package the host names goes through.
                core.run(
                    """
                    mixed-port: $port
                    find-process-mode: always
                    rules:
                      - PROCESS-NAME,${context.packageName},DIRECT
                      - MATCH,REJECT
                    """,
                )
                val received = Socket(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", port))).use {
                    it.soTimeout = 10_000
                    it.connect(server.localSocketAddress, 10_000)
                    it.getInputStream().readBytes().decodeToString()
                }
                assertEquals("hello", received)
            }
            assertTrue("no socket was protected", host.protectedFds.isNotEmpty())
            assertEquals("the owner of the client's TCP connection", listOf("6 -> 127.0.0.1:$port"), host.lookups)
        }
    }

    @Test
    fun aFailedRequestLeavesTheSessionOpenAndAClosedOneTakesNothing() {
        val core = CoreSession()
        val failure = assertThrows(IllegalStateException::class.java) { core.call("no.such.method") }
        assertTrue(failure.message, "unsupported" in failure.message.orEmpty())
        core.call("core.stats")
        core.close()
        val refused = assertThrows(IllegalStateException::class.java) { core.call("core.stats") }
        assertEquals("The session is closed", refused.message)
    }

    @Test
    fun theVpnOfTheExampleResolvesNamesThroughTheCore() {
        instrumentation.uiAutomation.executeShellCommand("appops set ${context.packageName} ACTIVATE_VPN allow").use {
            FileInputStream(it.fileDescriptor).readBytes()
        }
        assertNull("the VPN is not allowed", VpnService.prepare(context))
        profile.writeText(
            """
            dns:
              enable: true
              enhanced-mode: fake-ip
              fake-ip-range: 198.18.0.1/16
              nameserver: [127.0.0.1]
            rules:
              - MATCH,REJECT
            """.trimIndent(),
        )
        val service = Intent(context, ExampleVpnService::class.java)
        context.startService(service)
        try {
            // No network answers for this name: the address is the core's.
            assertTrue(eventually { resolve("name.example")?.startsWith("198.18.") == true })
            assertTrue(isVpnUp())
        } finally {
            context.startService(service.setAction(ExampleVpnService.ACTION_STOP))
        }
        assertTrue("the VPN is still up", eventually { !isVpnUp() })
    }

    private fun CoreSession.run(yaml: String) {
        profile.writeText(yaml.trimIndent())
        call("core.init", JSONObject().put("home", context.filesDir.path).put("sdkInt", Build.VERSION.SDK_INT))
        val whole = JSONObject().put("path", profile.path)
        val applied = call("config.apply", JSONObject().put("source", JSONObject().put("whole", whole)))
        assertEquals("[]", applied.getJSONArray("warnings").toString())
        call("engine.start")
    }

    private fun resolve(name: String): String? = runCatching { InetAddress.getByName(name).hostAddress }.getOrNull()

    private fun isVpnUp(): Boolean = NetworkInterface.getByName("tun0") != null

    private fun freePort(): Int = ServerSocket(0).use { it.localPort }

    private fun eventually(condition: () -> Boolean): Boolean {
        val deadline = System.nanoTime() + 30_000_000_000
        while (System.nanoTime() < deadline) {
            if (condition()) return true
            Thread.sleep(250)
        }
        return false
    }

    private class RecordingHost(private val packageName: String) : PlatformHost {
        val protectedFds = CopyOnWriteArrayList<Int>()
        val lookups = CopyOnWriteArrayList<String>()

        override fun protect(fd: Int): Boolean = protectedFds.add(fd)

        override fun resolveUid(protocol: Int, source: String, target: String): Int {
            lookups += "$protocol -> $target"
            return Process.myUid()
        }

        override fun resolvePackage(uid: Int): String = if (uid == Process.myUid()) packageName else ""
    }
}
