package fr.alanpradet.gbflashplayer

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import fr.alanpradet.gbflashplayer.emu.EmulatorActivity
import fr.alanpradet.gbflashplayer.ui.GbFlashPlayerApp
import fr.alanpradet.gbflashplayer.ui.GbFlashPlayerTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    // [GB Flash Player] Langue de l'interface choisie dans les Paramètres (voir i18n/Lang.kt)
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(fr.alanpradet.gbflashplayer.i18n.Lang.wrap(newBase))
    }

    private val emuLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val path = result.data?.getStringExtra(EmulatorActivity.EXTRA_ROM)
        result.data?.getStringExtra(EmulatorActivity.EXTRA_ERROR)?.let { vm.logFromUi("⚠ $it") }
        vm.logFromUi("Retour de l'émulateur.")
        vm.refreshLibrary()
        // Laisser l'activité émulateur se détruire proprement avant le writeback USB
        if (!path.isNullOrBlank()) {
            val rom = File(path)
            if (rom.isFile) {
                lifecycleScope.launch {
                    delay(600)
                    vm.logFromUi("Sync save → cartouche…")
                    try {
                        vm.writeSaveToCartIfConnected(rom)
                    } catch (e: Exception) {
                        vm.logFromUi("Sync cartouche : ${e.message}")
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Android 15+ (targetSdk 35 et plus) affiche toujours l'appli sous les barres du système : même rendu sur
        // toutes les versions, icônes claires (fond sombre), et les écrans gardent leurs marges (barre du haut, du bas).
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            vm.launchEmulator.collectLatest { rom -> startEmulator(rom.absolutePath) }
        }
        setContent {
            val theme by vm.theme.collectAsStateWithLifecycle()
            GbFlashPlayerTheme(theme) { GbFlashPlayerApp(vm, onPlay = { startEmulator(it.absolutePath) }) }
        }
        if (intent?.action == android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED) vm.requestConnect()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED) vm.requestConnect()
    }

    override fun onResume() {
        super.onResume()
        vm.refreshLibrary()
    }

    private fun startEmulator(path: String) {
        fr.alanpradet.gbflashplayer.music.MusicPlayer.stop()   // [GB Flash Player] pas de musique pendant le jeu
        fr.alanpradet.gbflashplayer.music.MusicService.dismiss(this)   // ni de notification de musique
        emuLauncher.launch(
            Intent(this, EmulatorActivity::class.java)
                .putExtra(EmulatorActivity.EXTRA_ROM, path)
        )
    }
}