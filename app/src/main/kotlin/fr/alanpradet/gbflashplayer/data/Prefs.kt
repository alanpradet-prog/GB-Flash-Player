package fr.alanpradet.gbflashplayer.data

import fr.alanpradet.gbflashplayer.i18n.tr
import fr.alanpradet.gbflashplayer.R
import android.content.Context

enum class AppTheme(@androidx.annotation.StringRes val labelRes: Int) {
    ORANGE(R.string.theme_orange),
    BLUE(R.string.theme_blue),
    GBREWFR(R.string.theme_gbrewfr);

    /** Nom affiché (traduit). */
    val label: String get() = tr(labelRes)
}

/** Préférences de l'application : thème, position des boutons de l'émulateur, réglage manette. */
class Prefs(ctx: Context) {
    private val appCtx = ctx.applicationContext
    private val sp = ctx.applicationContext.getSharedPreferences("gbfp_prefs", Context.MODE_PRIVATE)

    var theme: AppTheme
        get() = runCatching { AppTheme.valueOf(sp.getString("theme", null) ?: "") }.getOrDefault(AppTheme.ORANGE)
        set(v) { sp.edit().putString("theme", v.name).apply() }

    // GBrewFR démarre sur le fond uni (index 5) sans écraser le choix des autres thèmes.
    private val wallpaperKey get() = if (theme == AppTheme.GBREWFR) "wallpaper_gbrewfr" else "wallpaper"
    /** Flou du fond d'écran, commun à tous les thèmes : 0 Aucun, 1 Léger (défaut), 2 Fort. */
    var wallpaperBlur: Int
        get() = sp.getInt("wallpaper_blur", 1).coerceIn(0, 2)
        set(v) { sp.edit().putInt("wallpaper_blur", v.coerceIn(0, 2)).apply() }

    var wallpaper: Int
        get() = sp.getInt(wallpaperKey, if (theme == AppTheme.GBREWFR) 5 else 0)
        set(v) { sp.edit().putInt(wallpaperKey, v).apply() }

    /** Langue de l'interface : 0 = automatique (langue de l'appareil), 1 = français, 2 = anglais (voir i18n/Lang.kt). */
    var language: Int
        get() = sp.getInt("language", 0)
        set(v) { sp.edit().putInt("language", v).commit() }

    /**
     * Dossier des ROM choisi pour une console (« gb », « gbc », « gba »), chemin absolu ; null = dossier de l'appli
     * (par défaut). Réglé dans Paramètres → Dossiers des ROM.
     */
    fun romDir(ext: String): String? = sp.getString("rom_dir_$ext", null)?.takeIf { it.isNotBlank() }
    fun setRomDir(ext: String, path: String?) {
        sp.edit().apply { if (path.isNullOrBlank()) remove("rom_dir_$ext") else putString("rom_dir_$ext", path) }.apply()
    }

    /** Manette Bluetooth : inverse les rôles A / B. */
    var swapAB: Boolean
        get() = sp.getBoolean("swap_ab", false)
        set(v) { sp.edit().putBoolean("swap_ab", v).apply() }

    /** Affiche le bouton TURBO à l'écran dans l'émulateur. */
    var showTurbo: Boolean
        get() = sp.getBoolean("show_turbo", true)
        set(v) { sp.edit().putBoolean("show_turbo", v).apply() }

    /** Bouton de manette (KeyEvent.KEYCODE_*) qui bascule le turbo ; 0 = aucun. */
    var turboPadKey: Int
        get() = sp.getInt("turbo_pad_key", 0)
        set(v) { sp.edit().putInt("turbo_pad_key", v).apply() }

    /** Dernier shader choisi : 0 = net, 1 = LCD, 2 = lissé, 3 = CRT, 4 = aucun, 5 = Dot + Pixel Transparency v1.1, 6 = GBA Color + Dot. */
    var shaderMode: Int
        get() = sp.getInt("shader_mode", 0)
        set(v) { sp.edit().putInt("shader_mode", v).apply() }

    /**
     * Shader de la GBA, mémorisé à part : le choix fait pour la Game Boy / Color ne s'applique plus à la GBA
     * (et inversement). Tant qu'aucun choix GBA n'est fait, on reprend l'ancien réglage commun.
     */
    var shaderModeGba: Int
        get() = sp.getInt("shader_mode_gba", shaderMode)
        set(v) { sp.edit().putInt("shader_mode_gba", v).apply() }

    /**
     * Affichage des jeux Game Boy (cœur Gambatte) : 0 = gris d'origine, 1 = couleurs GBC (auto),
      * 2 = DMG teinté vert, 3 = Pocket, 4 = Light, 5 = noir et blanc pur, 6 = BGB 0.3 (PixelShift 03).
     */
    var gbPalette: Int
        get() = sp.getInt("gb_palette", 0)
        set(v) { sp.edit().putInt("gb_palette", v).apply() }

    /**
     * Jeux Game Boy Color (cœur Gambatte) : correction des couleurs de l'écran GBC, mode « accurate ».
     * Activée par défaut, comme le cœur le faisait déjà avant que l'option soit dans le menu.
     */
    var gbcColorCorrection: Boolean
        get() = sp.getBoolean("gbc_color_correction", true)
        set(v) { sp.edit().putBoolean("gbc_color_correction", v).apply() }

    /** Pixels entiers (« upscale parfait ») : l'image du jeu grandit d'un nombre entier de fois. */
    var integerScale: Boolean
        get() = sp.getBoolean("integer_scale", false)
        set(v) { sp.edit().putBoolean("integer_scale", v).apply() }

    /** Pixels entiers pour la GBA, mémorisés à part de la Game Boy / Color. */
    var integerScaleGba: Boolean
        get() = sp.getBoolean("integer_scale_gba", false)
        set(v) { sp.edit().putBoolean("integer_scale_gba", v).apply() }

    /** Jeux GB / GBC : mode Super Game Boy (cœur mGBA, cadre SGB). */
    var sgbMode: Boolean
        get() = sp.getBoolean("sgb_mode", false)
        set(v) { sp.edit().putBoolean("sgb_mode", v).apply() }

    /** Super Game Boy : true = avec le cadre SGB (256×224), false = plein écran (jeu seul, couleurs SGB). */
    var sgbBorder: Boolean
        get() = sp.getBoolean("sgb_border", true)
        set(v) { sp.edit().putBoolean("sgb_border", v).apply() }

    /** Outils avancés (test mémoire de la save…) visibles. Activé par défaut pendant la bêta. */
    var advancedTools: Boolean
        get() = sp.getBoolean("advanced_tools", true)
        set(v) { sp.edit().putBoolean("advanced_tools", v).apply() }

    /** Mode console portable (Retroid Pocket…) : 0 = auto, 1 = forcé, 2 = désactivé. */
    var handheldMode: Int
        get() = sp.getInt("handheld_mode", 0)
        set(v) { sp.edit().putInt("handheld_mode", v).apply() }

    /** true = plein écran sans boutons tactiles (manette intégrée). */
    fun handheld(): Boolean = when (handheldMode) {
        1 -> true
        2 -> false
        else -> isRetroidDevice() || isTelevision(appCtx)
    }

    /** Décalages (en pixels) des boutons de l'émulateur, par orientation ("port" / "land"). */
    fun loadLayout(orient: String): Map<String, Pair<Float, Float>> {
        val raw = sp.getString("layout_$orient", "") ?: ""
        val out = HashMap<String, Pair<Float, Float>>()
        raw.split(';').forEach { part ->
            val p = part.split(':')
            if (p.size == 3) {
                val x = p[1].toFloatOrNull()
                val y = p[2].toFloatOrNull()
                if (x != null && y != null) out[p[0]] = x to y
            }
        }
        return out
    }

    fun saveLayout(orient: String, offsets: Map<String, Pair<Float, Float>>) {
        val raw = offsets.entries.joinToString(";") { "${it.key}:${it.value.first}:${it.value.second}" }
        sp.edit().putString("layout_$orient", raw).apply()
    }

    /** Taille des boutons de l'émulateur (1 = taille d'origine), par orientation ("port" / "land"). */
    fun loadScales(orient: String): Map<String, Float> {
        val raw = sp.getString("scale_$orient", "") ?: ""
        val out = HashMap<String, Float>()
        raw.split(';').forEach { part ->
            val p = part.split(':')
            if (p.size == 2) p[1].toFloatOrNull()?.let { out[p[0]] = it }
        }
        return out
    }

    fun saveScales(orient: String, scales: Map<String, Float>) {
        val raw = scales.entries.joinToString(";") { "${it.key}:${it.value}" }
        sp.edit().putString("scale_$orient", raw).apply()
    }

    /** Bloc A/B de l'émulateur, par orientation : séparé ou non, et direction de B vers A (null = d'origine). */
    fun abSplit(orient: String): Boolean = sp.getBoolean("ab_split_$orient", false)

    fun abAngle(orient: String): Float? =
        if (sp.contains("ab_angle_$orient")) sp.getFloat("ab_angle_$orient", 0f) else null

    fun saveAbBlock(orient: String, split: Boolean, angle: Float?) {
        val e = sp.edit().putBoolean("ab_split_$orient", split)
        if (angle == null) e.remove("ab_angle_$orient") else e.putFloat("ab_angle_$orient", angle)
        e.apply()
    }

    companion object {
        /** Android TV / Google TV : pas d'écran tactile -> même mode que la console portable. */
        fun isTelevision(ctx: Context): Boolean = try {
            val ui = ctx.getSystemService(Context.UI_MODE_SERVICE) as android.app.UiModeManager
            ui.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
        } catch (_: Exception) { false }

        /** Détecte une console portable Retroid (Retroid Pocket 3+/4/5/Flip/Mini/Classic…). */
        fun isRetroidDevice(): Boolean {
            val id = listOf(
                android.os.Build.MANUFACTURER, android.os.Build.BRAND, android.os.Build.MODEL,
                android.os.Build.DEVICE, android.os.Build.PRODUCT
            ).joinToString("|").lowercase()
            return id.contains("retroid") || Regex("(^|\\|)rp\\d").containsMatchIn(id)
        }
    }
}
