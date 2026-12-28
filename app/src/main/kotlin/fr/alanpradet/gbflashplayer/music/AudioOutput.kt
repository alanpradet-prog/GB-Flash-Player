package fr.alanpradet.gbflashplayer.music

import android.content.Context
import android.content.Intent
import android.media.MediaRouter2
import android.os.Build
import android.provider.Settings

/**
 * [GB Flash Player] Choix de la sortie audio (enceinte / casque Bluetooth, appareils Cast reconnus par Android) :
 * ouvre la même fenêtre système que le bouton de la notification de musique. Ce n'est pas un envoi Google Cast
 * géré par l'appli : c'est Android qui propose les sorties disponibles sur l'appareil.
 */
object AudioOutput {
    /** Pas de fenêtre de sortie audio sur Android TV / Google TV : le bouton y est masqué. */
    fun available(ctx: Context): Boolean = !fr.alanpradet.gbflashplayer.data.Prefs.isTelevision(ctx)

    fun show(ctx: Context) {
        // Android 14+ : API officielle
        if (Build.VERSION.SDK_INT >= 34) {
            try { if (MediaRouter2.getInstance(ctx).showSystemOutputSwitcher()) return } catch (_: Exception) {}
        }
        // Android 12–13 : fenêtre « sortie multimédia » de l'interface système (même méthode qu'androidx.mediarouter)
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                ctx.sendBroadcast(Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG")
                    .setPackage("com.android.systemui").putExtra("package_name", ctx.packageName))
                return
            } catch (_: Exception) {}
        }
        // Android 11 : panneau « sortie multimédia » des Paramètres
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                ctx.startActivity(Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
                    .putExtra("com.android.settings.panel.extra.PACKAGE_NAME", ctx.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Exception) {}
        }
        // Android 8–10 : réglages Bluetooth
        try { ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }
}
