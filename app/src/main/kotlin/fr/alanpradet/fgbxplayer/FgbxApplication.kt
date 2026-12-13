package fr.alanpradet.fgbxplayer

import android.app.Application
import fr.alanpradet.fgbxplayer.i18n.Lang

/** [GB Flash Player] Démarrage de l'appli : prépare la langue de l'interface (voir i18n/Lang.kt). */
class FgbxApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Lang.init(this)
    }
}
