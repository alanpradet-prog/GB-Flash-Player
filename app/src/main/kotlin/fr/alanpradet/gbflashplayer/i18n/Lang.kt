package fr.alanpradet.gbflashplayer.i18n

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.annotation.StringRes
import fr.alanpradet.gbflashplayer.data.Prefs
import java.util.Locale

/**
 * [GB Flash Player] Langue de l'interface (français / anglais).
 *
 * Les textes sont dans les ressources Android :
 *  - `res/values/strings.xml`    = ANGLAIS (langue par défaut, utilisée si l'appareil n'est pas en français) ;
 *  - `res/values-fr/strings.xml` = FRANÇAIS.
 * Chaque nouveau texte de l'interface s'ajoute dans LES DEUX fichiers (même nom), puis s'affiche avec
 * `tr(R.string.nom)` ou `tr(R.string.nom, valeur1, valeur2…)` (utilisable partout : écrans Compose, ViewModel…).
 *
 * Choix (Paramètres > Langue, enregistré dans [Prefs.language]) : 0 = automatique, 1 = français, 2 = anglais.
 * Automatique : la première langue de l'appareil qui est le français ou l'anglais ; ni l'une ni l'autre → anglais.
 * Le journal technique (bouton « Journal ») reste en français : il sert au diagnostic avec les développeurs.
 */
object Lang {
    const val AUTO = 0
    const val FRENCH = 1
    const val ENGLISH = 2

    @Volatile private var appCtx: Context? = null
    @Volatile private var res: Resources? = null

    /** À appeler au démarrage de l'appli (voir [fr.alanpradet.gbflashplayer.GbFlashPlayerApplication]). */
    fun init(ctx: Context) {
        val app = ctx.applicationContext ?: ctx
        appCtx = app
        wrap(app)
    }

    /** Langue choisie dans les Paramètres (0 = auto, 1 = français, 2 = anglais). */
    fun choice(ctx: Context): Int = Prefs(ctx).language

    /** Enregistre le choix ; l'écran doit ensuite être recréé (Activity.recreate()) pour s'afficher dans la langue. */
    fun setChoice(ctx: Context, choice: Int) {
        Prefs(ctx).language = choice
        init(ctx)
    }

    /** Langue effectivement utilisée pour un choix donné. */
    fun localeFor(choice: Int): Locale = when (choice) {
        FRENCH -> Locale.FRENCH
        ENGLISH -> Locale.ENGLISH
        else -> systemLocale()
    }

    /** Automatique : première langue de l'appareil parmi français / anglais ; sinon anglais. */
    private fun systemLocale(): Locale {
        val list = Resources.getSystem().configuration.locales
        for (i in 0 until list.size()) {
            when (list[i].language) {
                "fr" -> return Locale.FRENCH
                "en" -> return Locale.ENGLISH
            }
        }
        return Locale.ENGLISH
    }

    /**
     * Contexte dans la langue choisie : à utiliser dans attachBaseContext() de chaque Activity.
     * Met aussi à jour les textes de [tr] (ex. langue de l'appareil changée pendant que l'appli tournait, en Auto).
     */
    fun wrap(base: Context): Context {
        if (appCtx == null) appCtx = base.applicationContext
        val locale = localeFor(runCatching { choice(base) }.getOrDefault(AUTO))
        val conf = Configuration(base.resources.configuration)
        conf.setLocales(LocaleList(locale))
        val localized = base.createConfigurationContext(conf)
        res = localized.resources
        return localized
    }

    internal fun resources(): Resources =
        res ?: appCtx?.let { wrap(it).resources } ?: Resources.getSystem()
}

/** Texte traduit (fichiers strings.xml). Ex. : `tr(R.string.common_cancel)`, `tr(R.string.games_count, 12)`. */
fun tr(@StringRes id: Int, vararg args: Any?): String {
    val r = Lang.resources()
    return if (args.isEmpty()) r.getString(id) else r.getString(id, *args)
}

/** Texte accordé au nombre [count] (« 1 bande-son », « 2 bandes-son »), selon les règles de la langue choisie. */
fun trn(@androidx.annotation.PluralsRes id: Int, count: Int, vararg args: Any?): String =
    Lang.resources().getQuantityString(id, count, *args)
