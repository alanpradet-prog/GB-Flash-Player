package fr.alanpradet.gbflashplayer

import android.app.Application
import fr.alanpradet.gbflashplayer.i18n.Lang

/** [GB Flash Player] Démarrage de l'appli : prépare la langue de l'interface (voir i18n/Lang.kt). */
class GbFlashPlayerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Lang.init(this)
    }
}
