# AGENTS.md — GB Flash Player (Android)

Ce fichier est la **référence commune pour tout agent IA** (Claude, Codex, Copilot…) ou développeur qui reprend
le projet. Lis-le en entier avant de modifier quoi que ce soit, puis lis `CHANGELOG.md` et `docs/`.

## ⚡ Reprendre le travail (nouvelle IA ou nouvelle conversation)
1. Lis ce fichier en entier, puis **`docs/JOURNAL.md` (dernières entrées)**, `CHANGELOG.md` et `docs/LECTEURS.md`.
2. Vérifie l'état réel : `git status`, `git log --oneline -10`, version dans `app/build.gradle.kts`.
3. Résume au propriétaire en 3–5 lignes « où on en est » et **demande ce qu'il veut faire** avant de coder.
4. En fin de session : ajoute une entrée dans `docs/JOURNAL.md` (date, ce qui a été fait, ce qui reste, retours testeurs).
5. **GitHub est tenu par Claude** (demande d'Alan du 23/12/2026) : à chaque travail, Claude envoie le code sur GitHub et
   met à jour `CHANGELOG.md`, `docs/JOURNAL.md` et la feuille de route, sans qu'Alan ait à le demander. Alan ne s'occupe
   plus de Git, sauf *Git → Pull* sur son PC avant de compiler.
   Publier une **nouvelle version** (numéro + étiquette `vX.Y.Z`) demande toujours l'accord d'Alan. Si l'étiquette est
   refusée à Claude, il donne à Alan le lien GitHub pré-rempli.
6. **Deux dépôts** (demande d'Alan et de Smalink du 28/12/2026). `GB-Flash-Player` = **version publique** : code source
   seulement, sans APK, sans compilation automatique, sans clé ni secret, et uniquement des nouveautés **validées par
   Alan**. Le développement et les essais se font dans la version privée ; si `docs/PRIVE.md` existe, tu y es : lis-le.
   Ne jamais écrire le nom ni l'adresse de Smalink : son pseudonyme seulement.

## Le projet en bref
- **GB Flash Player** : appli Android **téléphone + Android TV** (Kotlin, Jetpack Compose).
- Lit / écrit les cartouches **Game Boy, Game Boy Color, Game Boy Advance** via 4 lecteurs USB-OTG :
  **GBxCart RW**, **BennVenn Joey Jr** (firmware FlashGBX), **ChisFlash Burner**, **Epilogue GB Operator**.
- **Émulateur intégré** : LibretroDroid (module local modifié) + cœurs **Gambatte** (GB/GBC) et **mGBA** (GBA, Super Game Boy).
- Éditeur : **AlanPradet** — distribué par le Discord « Game Boy - Jeux, Homebrews, Mods ». Licence **GNU GPL v3**.
- Testeurs principaux : Mister Chocos (Mi Box 4 / Android 9 32 bits, GBxCart v1.3 L1, GB Operator fw 10.x),
  AP89GP (Joey Jr V2++ L16), Mugen, GBrew (Smalink), Binc.

## Règles de travail (demandées par le propriétaire — à respecter)

<p><b><font color="red">🔴 RÈGLE N°1 — MAQUETTE VALIDÉE OU MODÈLE FOURNI = RESPECTÉ À 100 %, PAS À MOITIÉ.</font></b><br>
<font color="red">🔴 Quand le propriétaire valide une maquette, le code la reproduit <b>à la lettre</b> : mêmes proportions
(largeurs, colonnes — pas de 50/50 si la maquette ne l'est pas), mêmes marges, espacements, tailles, rayons, couleurs,
même ordre des blocs. Relever les valeurs dans le fichier de la maquette avant de coder. Seule adaptation permise :
réduire les tailles (polices comprises) à l'échelle sur un écran plus petit. Toute autre différence se demande
AVANT de coder.<br>
🔴 Pareil pour un <b>modèle donné par le propriétaire</b> (photo, dessin, capture, consigne précise) : on le reproduit
tel quel (forme, proportions, détails), sans « interpréter » ni inventer d'éléments. Seul ce qu'il demande d'enlever
est enlevé. Une règle donnée s'applique en entier, pas à moitié.</font></p>

<p><font color="red">🔴 <b>Toute nouvelle modification d'interface passe d'abord par des maquettes</b>, toujours <b>trois</b> :
<b>télé</b> (paysage, 960 × 540), <b>téléphone portrait</b> (390 × 844) et <b>téléphone paysage</b>. Le téléphone en
paysage reprend la disposition de la télé (même logique, adaptée à la hauteur plus faible). On code seulement après
validation des trois.<br>
🔴 <b>PR des contributeurs (Smalink…)</b> : tout ce qui sert le bien commun de l'appli est accepté. On demande à Alan
seulement en cas de doute, ou si la PR change quelque chose qu'Alan a décidé (il répond oui / non ; « regarde et
valide » = intégrer). <b>Exception absolue : tout ce qui touche au visuel</b> (écrans, boutons, menus, mise en page)
passe d'abord par une maquette en 3 formats validée par Alan, avant d'être intégré ou codé.<br>
🔴 <b>Écran À propos</b> : ses mentions (AlanPradet, Discord, Développement, Testeurs, crédits et sources) sont
<b>obligatoires</b> (CONDITIONS_SUPPLEMENTAIRES.md, article 7 de la GPL v3) : ne jamais les retirer ni les raccourcir ;
toute nouvelle brique utilisée est ajoutée aux crédits.<br>
🔴 <b>Équilibre visuel</b> : les espaces se répondent (autant au-dessus qu'au-dessous d'une rangée de boutons, marges
égales de chaque côté). Les listes qui défilent s'arrêtent un peu au-dessus de la barre du bas, comme dans Accueil,
Bibliothèque et Paramètres. Un seul style de sélection télé partout (`tvFocusGlow` / `tvFocusGlowWhen`).</font></p>
1. **Si une demande n'est pas claire, demander** au lieu de produire quelque chose « à côté ».
2. **Quand le propriétaire pose une question, répondre sans modifier le code.** On ne code que sur demande.
3. **Ne jamais bloquer les homebrews / reproductions** à cause de l'en-tête (logo, sommes de contrôle) : avertir, pas refuser.
4. **Aucune écriture sur cartouche sans** : sauvegarde préalable de l'existant (`saves/anciennes/`), vérification que
   c'est le bon jeu, puis **relecture + comparaison**.
5. **Ne jamais deviner un protocole d'écriture** : seulement ce qui est documenté (FlashGBX, gbopyrator) ou relevé sur une
   capture USB (`docs/PROTOCOLE_GB_OPERATOR.md`). Une mauvaise commande peut effacer une save.
6. Chaque livraison = **une version** (`versionCode` / `versionName` dans `app/build.gradle.kts`) + une entrée dans
   `CHANGELOG.md` + un message Discord court (< 2000 caractères) pour les testeurs.
7. L'appli doit rester **pilotable à la télécommande** (Android TV) : tout élément interactif doit être focusable
   (`tvFocusPill()`, `tvFocusGlow()` dans `ui/TvFocus.kt`), pas de fenêtre système non pilotable.
8. Textes de l'interface **en français ET en anglais**, clairs pour un non-technicien. **Aucun texte affiché en dur
   dans le code** : chaque texte va dans `res/values/strings.xml` (anglais, langue par défaut) **et**
   `res/values-fr/strings.xml` (français), même nom, puis `tr(R.string.nom)` / `tr(R.string.nom, valeur…)`
   (`i18n/Lang.kt`, utilisable partout). Ne jamais tester un texte affiché (`if (label == "…")`) : tester la donnée.
   Le **journal** (`log(…)`, messages des pilotes `hw/`) reste en français pour l'instant (diagnostic).
9. Le propriétaire compile lui-même dans Android Studio : livrer du code qui compile (imports, noms exacts).

## Façon de travailler avec le propriétaire (AlanPradet)
- Il **parle français**, écrit souvent en dictée vocale (mots approximatifs : « GPO opérateur » = GB Operator,
  « mode gris » = mode liste…). En cas de doute sur le sens, **demander**.
- Réponses **courtes et claires**, sans jargon inutile ; il est attentif au coût d'usage : pas de travail superflu.
- Il **compile lui-même** dans Android Studio et teste avec les testeurs Discord. S'il colle une erreur, corriger
  précisément le fichier et la ligne indiqués (lignes `e: file:///…:ligne:colonne`).
- Les modifications se font **directement dans ce dépôt** (plus de zips). Toujours livrer des fichiers complets et cohérents
  entre eux (un ancien fichier non remplacé a déjà cassé la compilation).
- Messages Discord pour les testeurs : **< 2000 caractères**, emojis sobres, sections « Nouveautés / Corrections / À tester ».
- Les testeurs envoient leur **journal** via le bouton « Partager » de l'appli ; Mister Chocos teste sur Mi Box 4
  (Android 9, 32 bits, un seul port USB → hub : attention aux soucis d'alimentation).

## Arborescence
```
app/src/main/kotlin/fr/alanpradet/gbflashplayer/
  AppViewModel.kt        état de l'appli, connexion USB, toutes les opérations cartouche (GBX/Joey, CHIS, GBO)
  MainActivity.kt        point d'entrée, retour de l'émulateur
  ui/App.kt              toute l'interface Compose (onglets Cartouche / Bibliothèque / Réglages, dialogues)
  ui/TvFocus.kt          focus visible télécommande       ui/Theme.kt  thème
  emu/EmulatorActivity.kt  émulateur (LibretroDroid), menu, shaders, SGB, turbo, états
  hw/GbxCartRw.kt        protocole LK (FlashGBX) : GBxCart RW + Joey Jr (identifyJoey)
  hw/ChisFlashBurner.kt  protocole beggar_socket       hw/GbOperator.kt  GB Operator (USB bulk, voir docs)
  hw/Flashcart.kt        flash de ROM (profils FlashGBX)   hw/CartInfo.kt  en-têtes, mappers
  hw/SaveMemoryTest.kt   test SRAM/FRAM                hw/UsbLink.kt  port série tamponné
  i18n/Lang.kt     langue (auto / français / anglais) + tr()   GbFlashPlayerApplication.kt  démarrage (langue)
  data/Library.kt  ROM + saves (stockage privé)  data/BoxArt.kt  base No-Intro + jaquettes  data/Prefs.kt  réglages
  data/CustomMeta.kt  nom/jaquette perso   data/Backup.kt  export/import ZIP
app/src/main/assets/       bases db_DMG.json / db_AGB.json (FlashGBX / No-Intro)
app/src/main/jniLibs/<abi>/ cœurs libretro (gambatte, mgba) arm64-v8a + armeabi-v7a (voir CORES_32BITS.md)
libretrodroid/             LibretroDroid 0.13.0 modifié (audio : rééchantillonneur sinc, limiteur, SGB ; shader « Aucun »)
docs/                      protocoles, état des lecteurs, tests, feuille de route, publication
```

## Garde-fous techniques (ne pas casser ce qui marche)
- **Audio** (`libretrodroid/src/main/cpp/audio.cpp`, `gbflashplayer_sinc_resampler.h`) : réglé finement avec les testeurs
  (rééchantillonneur sinc, limiteur, -6 dB SGB, filtre désactivé en GBA). Ne pas toucher sans demande explicite.
- **Cœurs libretro** (`app/src/main/jniLibs/`) : arm64-v8a ET armeabi-v7a obligatoires (box TV 32 bits). `useLegacyPackaging = true`.
- **Signature** : release signé avec la clé debug (`signingConfig = signingConfigs.getByName("debug")`) → mises à jour
  sans désinstaller. Ne jamais committer de clé (`.gitignore`). Aucune clé dans GitHub, même en secret.
- **Préférences** : nouveaux choix de liste (ex. shaders) toujours **ajoutés à la fin** (index enregistrés).
- **Langue** : réglage `Prefs.language` (0 = auto, 1 = français, 2 = anglais). Auto = première langue de l'appareil
  parmi français / anglais, sinon anglais. Chaque Activity applique la langue dans `attachBaseContext` (`Lang.wrap`).
- **minSdk 26** : pas d'API plus récente sans vérification de version.
- **GB Operator** : n'utiliser que les commandes de `docs/PROTOCOLE_GB_OPERATOR.md`.

## Compiler / publier
- Deux canaux (flavors) : **discord** (APK hors Play, avec « Accès à tous les fichiers ») et **play** (.aab Google
  Play, sans cette permission ; `BuildConfig.PLAY`). targetSdk 36 (exigence Play), affichage bord à bord.
- Ouvrir le dossier dans **Android Studio**, variante **discordRelease**, *Build → Build APK(s)* →
  `app/build/outputs/apk/discord/release/app-discord-release.apk`. Signé avec les clés du PC d'Alan si elles y sont,
  sinon avec la clé de debug du PC utilisé.
- **Publier** : Claude augmente `versionCode`/`versionName`, complète `CHANGELOG.md`, met à jour GitHub et le PC ; Alan
  compile et envoie. Détails : `docs/PUBLIER_UNE_VERSION.md`.
- Une seule branche : **`main`**. Une étiquette par version publiée.

## Où en est-on
Voir `docs/LECTEURS.md` (état par lecteur), `docs/FEUILLE_DE_ROUTE.md` (à faire) et `docs/TESTS.md`.

## Git : branches de fonctionnalité (demande du 12/12/2026)
- On ne développe plus directement sur `main` : chaque gros chantier a sa branche (`music` pour la musique).
- Commit régulier sur la branche à chaque étape qui compile (message en français, ce qui a changé).
- La branche est fusionnée (merge) dans `main` seulement quand le chantier est fini ET validé par Alan.
