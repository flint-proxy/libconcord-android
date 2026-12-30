package io.github.oviron.libconcord.example

import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.util.Log
import io.github.oviron.libconcord.Concord
import io.github.oviron.libconcord.PlatformHost
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread

/** Runs the profile in `filesDir/config.yaml` for the whole device. */
class ExampleVpnService : VpnService(), PlatformHost {
    private var core: CoreSession? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        thread {
            if (intent?.action == ACTION_STOP) {
                disconnect()
            } else {
                runCatching(::connect).onFailure {
                    Log.e("Example", "Not connected", it)
                    disconnect()
                }
            }
        }
        return START_NOT_STICKY
    }

    // The person turned the VPN off in the settings, or started another one.
    override fun onRevoke() {
        thread(block = ::disconnect)
    }

    @Synchronized
    private fun connect() {
        // 1. Load the libraries and start the core, once per process.
        Concord.load(applicationInfo.nativeLibraryDir)
        Concord.assertReady()

        // 2. Let the core keep its own connections out of the VPN.
        check(Concord.setPlatformHost(this) == 0) { "The core took no host" }

        // 3. Open a session, name the core's home directory, apply the profile.
        val core = CoreSession().also { core = it }
        core.call("core.init", JSONObject().put("home", filesDir.path).put("sdkInt", Build.VERSION.SDK_INT))
        val profile = JSONObject().put("path", File(filesDir, "config.yaml").path)
        core.call("config.apply", JSONObject().put("source", JSONObject().put("whole", profile)))
        core.call("engine.start")

        // 4. Create the VPN and hand its descriptor over; the core closes it.
        val tun = Builder()
            .setSession("Example")
            .setMtu(MTU)
            .addAddress("172.19.0.1", 30)
            .addRoute("0.0.0.0", 0)
            .addDnsServer(DNS)
            .establish() ?: error("The person has not allowed the VPN")
        val source = JSONObject().put("kind", "inherited").put("handle", Concord.adoptFd(tun.detachFd()))
        core.call(
            "tun.start",
            JSONObject()
                .put("source", source)
                .put("mtu", MTU)
                .put("address", JSONArray().put("172.19.0.1/30"))
                .put("dns", JSONArray().put(DNS)),
        )
    }

    // The system holds the service while the VPN is up: stopService alone does
    // not end it, stopping the TUN does.
    @Synchronized
    private fun disconnect() {
        core?.use {
            runCatching { it.call("tun.stop") }
            runCatching { it.call("engine.stop") }
        }
        core = null
        if (Concord.isLoaded()) Concord.setPlatformHost(null)
        stopSelf()
    }

    // VpnService.protect(fd) already answers for PlatformHost.protect(fd).

    override fun resolveUid(protocol: Int, source: String, target: String): Int = -1

    override fun resolvePackage(uid: Int): String = packageManager.getNameForUid(uid).orEmpty()

    companion object {
        const val ACTION_STOP = "stop"
        private const val MTU = 1500
        private const val DNS = "172.19.0.2"
    }
}
