package dev.caraalink

import android.content.Intent
import android.hardware.usb.UsbAccessory
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.caraalink.aa.AaSessionProbe
import dev.caraalink.aa.AaTlsReceiver
import dev.caraalink.aa.AaVersionProbe
import dev.caraalink.service.UsbLinkForegroundService
import dev.caraalink.settings.AppSettings
import dev.caraalink.service.CarConnector
import dev.caraalink.settings.ConnectMethod
import dev.caraalink.ui.AboutScreen
import dev.caraalink.ui.ChooseMethodScreen
import dev.caraalink.ui.HelpScreen
import dev.caraalink.ui.HomeScreen
import dev.caraalink.ui.NearbyCarsScreen
import dev.caraalink.ui.SettingsScreen
import dev.caraalink.ui.SetupScreen
import dev.caraalink.ui.SplashScreen
import dev.caraalink.ui.theme.DriveCastTheme

enum class Screen { SPLASH, SETUP, HOME, METHOD, SETTINGS, HELP, ABOUT, NEARBY }

/** The phone app: one Compose activity; also where Android sends the car's USB attach. */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "MainActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark, so the system bar icons stay light even in the phone's light mode.
        enableEdgeToEdge(
            androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        Log.i(TAG, "onCreate: launch intent action=${intent?.action} extras=${intent?.extras}")
        dev.caraalink.diagnostics.CrashMarker.consumeLastCrash(this)?.let { summary ->
            Toast.makeText(this, "Restarted after a crash: $summary", Toast.LENGTH_LONG).show()
        }
        maybeAutoStartOnAttach(intent, recreated = savedInstanceState != null)
        maybeStartAaTls(intent)
        maybeAutoConnectFromNotification(intent)
        val firstScreen = when {
            savedInstanceState == null -> Screen.SPLASH
            AppSettings.setupComplete(this) -> Screen.HOME
            else -> Screen.SETUP
        }
        setContent {
            DriveCastTheme {
                // A small back stack: each entry is a screen; Back pops one.
                var stack by rememberSaveable { mutableStateOf(arrayListOf(firstScreen)) }
                val screen = stack.last()
                val go = { to: Screen -> stack = ArrayList(stack + to) }
                val reset = { to: Screen -> stack = arrayListOf(to) }
                val back = { if (stack.size > 1) stack = ArrayList(stack.dropLast(1)) }
                BackHandler(enabled = stack.size > 1) { back() }
                when (screen) {
                    Screen.SPLASH -> SplashScreen { running ->
                        // A server that already runs means the one-time steps are done.
                        if (running) AppSettings.setSetupComplete(this, true)
                        reset(if (AppSettings.setupComplete(this)) Screen.HOME else Screen.SETUP)
                    }
                    Screen.SETUP -> SetupScreen(onDone = { reset(Screen.HOME) })
                    Screen.HOME -> HomeScreen(
                        onOpenSettings = { go(Screen.SETTINGS) },
                        onOpenNearby = { go(Screen.NEARBY) },
                        onChangeMethod = { go(Screen.METHOD) },
                        onTroubleshoot = { go(Screen.HELP) },
                    )
                    Screen.METHOD -> ChooseMethodScreen(onBack = back)
                    Screen.SETTINGS -> SettingsScreen(
                        onBack = back,
                        onSetupGuide = { go(Screen.SETUP) },
                        onTroubleshoot = { go(Screen.HELP) },
                        onAbout = { go(Screen.ABOUT) },
                    )
                    Screen.HELP -> HelpScreen(onBack = back, onRunSetup = { reset(Screen.SETUP) })
                    Screen.ABOUT -> AboutScreen(onBack = back)
                    Screen.NEARBY -> NearbyCarsScreen(onBack = back, onConnecting = { reset(Screen.HOME) })
                }
            }
        }
    }

    /** The "Your car is on" notification: connect now that the driver tapped it. */
    private fun maybeAutoConnectFromNotification(intent: Intent?) {
        if (intent?.getBooleanExtra(CarConnector.EXTRA_AUTO_CONNECT, false) != true) return
        intent.removeExtra(CarConnector.EXTRA_AUTO_CONNECT)
        CarConnector.clearTapToConnect(this)
        if (CarConnector.isIdle()) CarConnector.connect(this)
    }

    /**
     * Debug-build-only headless entry point for the AA TLS receiver, so it can
     * be driven over adb rather than by tapping Developer Tools:
     *
     *   adb shell am start -n com.drivecast.app/dev.caraalink.MainActivity --es aa_tls start \
     *       [--es aa_mode dial|listen] [--es aa_role server|client|auto] \
     *       [--ei aa_port 5277] [--es aa_host 127.0.0.1]
     *
     *   adb shell am start -n com.drivecast.app/dev.caraalink.MainActivity --es aa_tls stop
     *
     * Refuses to do anything outside a debuggable build, so a release APK
     * can't be poked into opening a listener from the shell.
     */
    private fun maybeStartAaTls(intent: Intent?) {
        val probe = intent?.getStringExtra("aa_probe")
        if (probe != null) {
            if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                when (probe) {
                    "stop" -> { AaVersionProbe.active?.stop(); AaSessionProbe.active?.stop() }
                    "session" -> if (AaSessionProbe.active == null) {
                        val cfg = AaSessionProbe.Config(
                            versionMajor = intent.getIntExtra("aa_vmajor", -1).takeIf { it >= 0 },
                            versionMinor = intent.getIntExtra("aa_vminor", -1).takeIf { it >= 0 },
                        )
                        AaSessionProbe(this, cfg).start()
                    }
                    else -> if (AaVersionProbe.active == null) AaVersionProbe(this).start()
                }
            }
            return
        }

        val op = intent?.getStringExtra("aa_tls") ?: return
        val debuggable = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!debuggable) {
            Log.w(TAG, "aa_tls='$op' ignored: not a debuggable build")
            return
        }

        if (op == "stop") {
            Log.i(TAG, "aa_tls: stopping receiver")
            AaTlsReceiver.active?.stop()
            Toast.makeText(this, "AA TLS receiver stopped", Toast.LENGTH_SHORT).show()
            return
        }

        if (AaTlsReceiver.active != null) {
            Log.w(TAG, "aa_tls: receiver already running, ignoring '$op'")
            Toast.makeText(this, "AA TLS receiver already running", Toast.LENGTH_SHORT).show()
            return
        }

        val mode = when (intent.getStringExtra("aa_mode")?.lowercase()) {
            "listen" -> AaTlsReceiver.Mode.LISTEN
            else -> AaTlsReceiver.Mode.DIAL
        }
        val role = when (intent.getStringExtra("aa_role")?.lowercase()) {
            "server" -> AaTlsReceiver.TlsRole.SERVER
            "client" -> AaTlsReceiver.TlsRole.CLIENT
            else -> AaTlsReceiver.TlsRole.AUTO
        }
        val config = AaTlsReceiver.Config(
            mode = mode,
            host = intent.getStringExtra("aa_host") ?: "127.0.0.1",
            port = intent.getIntExtra("aa_port", 5277),
            tlsRole = role,
        )
        Log.i(TAG, "aa_tls: starting receiver $config")
        AaTlsReceiver(this, config).start()
        Toast.makeText(this, "AA TLS receiver: ${mode.name}/${role.name}", Toast.LENGTH_SHORT).show()
    }

    private fun maybeAutoStartOnAttach(intent: Intent?, recreated: Boolean = false) {
        if (intent?.action != UsbManager.ACTION_USB_ACCESSORY_ATTACHED) return
        val fromRecents = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (dev.caraalink.ui.isRepeatedAttach(recreated || fromRecents, dev.caraalink.connection.ConnectionStateHolder.snapshot)) return
        @Suppress("DEPRECATION")
        val accessory = intent.getParcelableExtra<UsbAccessory>(UsbManager.EXTRA_ACCESSORY) ?: return
        Log.i(TAG, "maybeAutoStartOnAttach: launched via attach intent, starting car session")
        val serviceIntent = Intent(this, UsbLinkForegroundService::class.java)
            .setAction(UsbLinkForegroundService.ACTION_START_SESSION)
            .putExtra(UsbManager.EXTRA_ACCESSORY, accessory)
        startForegroundService(serviceIntent)
    }

    override fun onStart() {
        super.onStart()
        // "Prefer wireless": opening the app connects to a car that was reached wirelessly before.
        // The cable and a running attempt both win; Wi-Fi Direct also needs its scan permission.
        val method = AppSettings.connectMethod(this)
        val canScan = method != ConnectMethod.DIRECT ||
            checkSelfPermission(dev.caraalink.ui.NEARBY_PERMISSION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val remembered = AppSettings.wirelessCar(this) != null
        if (AppSettings.setupComplete(this) && AppSettings.preferWireless(this) && method.wireless && canScan &&
            dev.caraalink.ui.shouldAutoConnect(dev.caraalink.connection.ConnectionStateHolder.snapshot, remembered)
        ) {
            CarConnector.connect(this, method)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Log.i(TAG, "onNewIntent: action=${intent.action}")
        maybeAutoStartOnAttach(intent)
        maybeStartAaTls(intent)
        maybeAutoConnectFromNotification(intent)
    }

}
