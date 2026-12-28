# Intégration ChisFlash Burner — GB Flash Player Android

## Fichiers à copier

1. `hw/ChisFlashBurner.kt`  
   → `app/src/main/kotlin/fr/alanpradet/gbflashplayer/hw/ChisFlashBurner.kt`

2. `res/xml/device_filter.xml`  
   → remplace `app/src/main/res/xml/device_filter.xml`  
   (ajoute le VID/PID ChisFlash **en plus** du GBxCart)

## Modifications dans `AppViewModel.kt`

### 1. Variables d’instance (près de `private var gbx`)

```kotlin
private var gbx: GbxCartRw? = null
private var chis: ChisFlashBurner? = null
private var readerKind: ReaderKind = ReaderKind.NONE

private enum class ReaderKind { NONE, GBX, CHIS }
```

### 2. Remplacer `connect()` entièrement

```kotlin
fun connect() {
    val prober = UsbSerialProber.getDefaultProber()
    val drivers = prober.findAllDrivers(usb)

    // 1) GBxCart RW (CH340)
    val gbxDriver = drivers.firstOrNull {
        it.device.vendorId == 0x1A86 && it.device.productId == 0x7523
    }
    // 2) ChisFlash Burner (STM32 CDC)
    val chisDriver = drivers.firstOrNull {
        it.device.vendorId == ChisFlashBurner.VID && it.device.productId == ChisFlashBurner.PID
    }

    val driver = gbxDriver ?: chisDriver
    if (driver == null) {
        log("Aucun lecteur détecté (GBxCart RW ou ChisFlash Burner). Branche-le en OTG.")
        return
    }

    val dev: UsbDevice = driver.device
    if (!usb.hasPermission(dev)) {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        val pi = PendingIntent.getBroadcast(ctx, 0, Intent(permAction).setPackage(ctx.packageName), flags)
        usb.requestPermission(dev, pi)
        return
    }

    val conn = usb.openDevice(dev) ?: run {
        log("Impossible d'ouvrir le périphérique USB.")
        return
    }

    viewModelScope.launch(Dispatchers.IO) {
        try {
            val port = driver.ports[0]
            port.open(conn)

            if (gbxDriver != null) {
                val link = UsbLink(port)
                link.setBaud(1_000_000)
                val g = GbxCartRw(link)
                g.identify()
                gbx = g
                chis = null
                readerKind = ReaderKind.GBX
                _ui.update {
                    it.copy(
                        connected = true,
                        deviceLabel = "${g.deviceName} — firmware ${g.firmwareLabel}"
                    )
                }
                log("Connecté : ${g.deviceName}, firmware ${g.firmwareLabel}.")
                try {
                    g.cancelled = false
                    g.onLog = { log(it) }
                    g.setMode(_ui.value.mode)
                    val info = identifyCartGbx(g)
                    log(
                        "Cartouche : ${info.title.ifBlank { "(sans titre)" }} — " +
                            "${info.mapperName}, ROM ${info.romSize / 1024} Ko, save ${info.saveSize / 1024} Ko."
                    )
                    try { g.powerOff() } catch (_: Exception) {}
                } catch (e: Exception) {
                    log("Identification auto : ${e.message} (tu pourras réessayer avec Jouer / Backup)")
                    try { g.powerOff() } catch (_: Exception) {}
                }
            } else {
                val c = ChisFlashBurner(port)
                c.open()
                c.identify()
                chis = c
                gbx = null
                readerKind = ReaderKind.CHIS
                _ui.update {
                    it.copy(
                        connected = true,
                        deviceLabel = "${c.deviceName} — ${c.firmwareLabel}"
                    )
                }
                log("Connecté : ${c.deviceName}.")
                try {
                    c.cancelled = false
                    c.onLog = { log(it) }
                    c.setMode(_ui.value.mode)
                    val info = identifyCartChis(c)
                    log(
                        "Cartouche : ${info.title.ifBlank { "(sans titre)" }} — " +
                            "${info.mapperName}, ROM ${info.romSize / 1024} Ko, save ${info.saveSize / 1024} Ko."
                    )
                    c.powerOff()
                } catch (e: Exception) {
                    log("Identification auto : ${e.message} (tu pourras réessayer avec Jouer / Backup)")
                    try { c.powerOff() } catch (_: Exception) {}
                }
            }
        } catch (e: Exception) {
            log("Connexion échouée : ${e.message}")
            gbx = null
            chis = null
            readerKind = ReaderKind.NONE
            _ui.update { it.copy(connected = false, deviceLabel = "Aucun lecteur connecté") }
        }
    }
}
```

### 3. `disconnect()`

```kotlin
fun disconnect() {
    try { gbx = null } catch (_: Exception) {}
    try { chis?.close(); chis = null } catch (_: Exception) {}
    readerKind = ReaderKind.NONE
    _ui.update { it.copy(connected = false, deviceLabel = "Aucun lecteur connecté", cart = null) }
}
```

### 4. Remplacer `run()` + helpers identify

Renommer l’ancien `identifyCart(g: GbxCartRw)` en `identifyCartGbx`, et ajouter :

```kotlin
private fun identifyCartGbx(g: GbxCartRw): CartInfo {
    var info = g.readHeader()
    if (!info.headerOk) log("⚠ En-tête invalide : cartouche mal insérée, sale ou mauvais mode ?")
    _ui.update {
        if (info.mode == CartMode.AGB && info.gbaSave != GbaSave.NONE)
            it.copy(cart = info, gbaSave = info.gbaSave)
        else
            it.copy(cart = info)
    }
    return info
}

private fun identifyCartChis(c: ChisFlashBurner): CartInfo {
    val info = c.readHeader()
    if (!info.headerOk) log("⚠ En-tête invalide : cartouche mal insérée, sale ou mauvais mode ?")
    _ui.update {
        if (info.mode == CartMode.AGB && info.gbaSave != GbaSave.NONE)
            it.copy(cart = info, gbaSave = info.gbaSave)
        else
            it.copy(cart = info)
    }
    return info
}

private fun run(label: String, blockGbx: suspend (GbxCartRw) -> Unit, blockChis: suspend (ChisFlashBurner) -> Unit) {
    when (readerKind) {
        ReaderKind.GBX -> {
            val g = gbx ?: run { log("Connecte d'abord le lecteur."); return }
            if (_ui.value.busy) return
            g.cancelled = false
            g.onLog = { log(it) }
            g.onProgress = { d, t -> if (t > 0) _ui.update { it.copy(progress = d.toFloat() / t) } }
            _ui.update { it.copy(busy = true, busyLabel = label, progress = 0f) }
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    g.setMode(_ui.value.mode)
                    blockGbx(g)
                } catch (e: Exception) {
                    log("Erreur : ${e.message}")
                } finally {
                    try { g.powerOff() } catch (_: Exception) {}
                    _ui.update { it.copy(busy = false, busyLabel = "", progress = 0f, games = library.list()) }
                }
            }
        }
        ReaderKind.CHIS -> {
            val c = chis ?: run { log("Connecte d'abord le lecteur."); return }
            if (_ui.value.busy) return
            c.cancelled = false
            c.onLog = { log(it) }
            c.onProgress = { d, t -> if (t > 0) _ui.update { it.copy(progress = d.toFloat() / t) } }
            _ui.update { it.copy(busy = true, busyLabel = label, progress = 0f) }
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    c.setMode(_ui.value.mode)
                    blockChis(c)
                } catch (e: Exception) {
                    log("Erreur : ${e.message}")
                } finally {
                    try { c.powerOff() } catch (_: Exception) {}
                    _ui.update { it.copy(busy = false, busyLabel = "", progress = 0f, games = library.list()) }
                }
            }
        }
        ReaderKind.NONE -> log("Connecte d'abord le lecteur.")
    }
}

// Surcharge pratique : même corps pour les deux lecteurs quand l’API est identique
private fun runBoth(label: String, block: suspend (Any) -> Unit) =
    run(label, { block(it) }, { block(it) })
```

### 5. Adapter les actions publiques

Exemples (le pattern est le même partout) :

```kotlin
fun identify() = run("Identification…",
    blockGbx = { g ->
        val info = identifyCartGbx(g)
        log("Cartouche : ${info.title.ifBlank { "(sans titre)" }} — ${info.mapperName}, ROM ${info.romSize / 1024} Ko, save ${info.saveSize / 1024} Ko.")
    },
    blockChis = { c ->
        val info = identifyCartChis(c)
        log("Cartouche : ${info.title.ifBlank { "(sans titre)" }} — ${info.mapperName}, ROM ${info.romSize / 1024} Ko, save ${info.saveSize / 1024} Ko.")
    }
)

fun dumpRom() = run("Lecture de la ROM…",
    blockGbx = { g -> dumpRomToGbx(g, identifyCartGbx(g)) },
    blockChis = { c -> dumpRomToChis(c, identifyCartChis(c)) }
)

private fun dumpRomToGbx(g: GbxCartRw, info: CartInfo): GameEntry { /* code existant dumpRomTo */ ... }

private fun dumpRomToChis(c: ChisFlashBurner, info: CartInfo): GameEntry {
    log("Lecture de la ROM (${info.romSize / 1024} Ko)…")
    val rom = c.dumpRom(info)
    val file = File(library.romsDir, "${info.fileBase}.${info.romExtension}")
    file.writeBytes(rom)
    log("ROM enregistrée : ${file.name}")
    if (info.mode == CartMode.AGB) {
        val t = CartHeaders.detectGbaSave(rom)
        log("Type de sauvegarde détecté : ${t.label}")
        _ui.update { it.copy(gbaSave = t) }
    }
    return GameEntry(file.nameWithoutExtension, file, library.saveFile(file))
}

fun backupSave() = run("Lecture de la sauvegarde…",
    blockGbx = { g ->
        val info = identifyCartGbx(g)
        backupSaveToGbx(g, info, findRomInLibrary(info))
    },
    blockChis = { c ->
        val info = identifyCartChis(c)
        val data = c.readSave(info, saveTypeFor(info))
        val rom = findRomInLibrary(info)
        val target = rom?.let { library.saveFile(it) } ?: File(library.savesDir, "${info.fileBase}.srm")
        library.backupSave(target)
        target.writeBytes(data)
        log("Sauvegarde lue (${data.size} o) → ${target.name}")
    }
)

fun restoreSave(entry: GameEntry? = null) = run("Écriture de la sauvegarde…",
    blockGbx = { g -> /* code existant */ },
    blockChis = { c ->
        val info = identifyCartChis(c)
        val file = entry?.save ?: findRomInLibrary(info)?.let { library.saveFile(it) }
            ?: File(library.savesDir, "${info.fileBase}.srm")
        if (!file.exists()) throw ChisFlashBurner.ChisException("Aucun fichier de sauvegarde trouvé.")
        c.writeSave(info, file.readBytes(), saveTypeFor(info))
        log("Sauvegarde écrite (${file.length()} o).")
    }
)

fun flashRom(entry: GameEntry) = run("Flash de la ROM…",
    blockGbx = { g ->
        // code existant flashRomToCart(g, …)
        val data = entry.rom.readBytes()
        flashRomToCart(g, data)
        log("ROM flashée ✓")
        g.setMode(_ui.value.mode)
        identifyCartGbx(g)
    },
    blockChis = { c ->
        val expectGba = entry.rom.extension.equals("gba", true)
        val modeIsGba = _ui.value.mode == CartMode.AGB
        if (expectGba != modeIsGba) {
            throw ChisFlashBurner.ChisException(
                "« ${entry.rom.name} » ne correspond pas au type de cartouche choisi (${_ui.value.mode.label})."
            )
        }
        val data = entry.rom.readBytes()
        if (data.isEmpty()) throw ChisFlashBurner.ChisException("ROM vide : ${entry.rom.name}")
        log("Flash de ${entry.rom.name} (${data.size / 1024} Ko)…")
        c.flashRom(data)
        log("ROM flashée ✓")
        c.setMode(_ui.value.mode)
        identifyCartChis(c)
    }
)
```

Même idée pour `playFromCartridge()` : brancher `blockChis` qui dump ROM + save via `c.dumpRom` / `c.readSave`.

### 6. `cancel()`

```kotlin
fun cancel() {
    gbx?.cancelled = true
    chis?.cancelled = true
}
```

---

## Comportement attendu

| Action UI              | GBxCart              | ChisFlash Burner              |
|------------------------|----------------------|-------------------------------|
| Connexion              | auto                 | auto                          |
| Identifier             | oui                  | oui                           |
| Dump ROM               | oui                  | oui                           |
| Backup / Restore save  | oui                  | oui                           |
| Flash ROM              | via profils FlashGBX | erase + program natif Burner  |
| Jouer depuis cartouche | oui                  | oui                           |

Le GBxCart existant **n’est pas modifié** dans sa logique interne.  
Le ChisFlash est un second chemin parallèle.

## Test rapide

1. Compiler / installer
2. Brancher le ChisFlash Burner en OTG
3. L’app doit afficher « ChisFlash Burner — beggar_socket »
4. Insérer une cartouche ChisFlash → Identifier / Dump / Backup

Si l’identification auto échoue au branchement, réessayer avec le bouton Identifier (contacts, mode DMG vs AGB).
