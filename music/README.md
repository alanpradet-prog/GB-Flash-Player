# GBMusicTest

Module musical de Smalink (GBMusicTest), intégré à GB Flash Player (historique de ses versions plus bas). L’interface de la bibliothèque lui transmet un instantané en mémoire d’une ROM déjà importée. Aucun accès aux sauvegardes ni à l’USB. La grille et la liste utilisent un cache indexé par chemin, taille et date de modification. La lecture revérifie le MD5. Le panneau Diagnostics permet de couper les quatre canaux. L’avancement automatique par détection de silence est désactivé si un canal est coupé.

## Construction (GB Flash Player)

Module Android `:music` construit avec l'appli (Android Studio, rien à télécharger). Les sources tierces sont copiées
dans `src/main/cpp/third_party/` aux révisions indiquées dans `src/main/assets/music-notices.txt` : Game Music Emu
(format GBS seul), SameBoy Core, Maxmod (avec les deux corrections de Smalink : masque à 32 voies, lecture
d'échantillon bornée). La musique GBA du commerce (MP2K) n'est PAS jouée ici : elle l'est par `libgbfpgba` de l'appli
(`app/src/main/cpp/gba`). Tests sur ordinateur : `bash music/test-host.sh` (JDK, CMake, compilateur C/C++).

Intégration dans l'appli : `app/.../music/Specialized.kt` (profils dédiés essayés en premier, recherche générique
SameBoy en dernier recours, après le moteur gbsplay de l'appli).

## Détection GB et GBC

Le profil LADX garde la priorité. Pour les autres fichiers .gb et .gbc, LibraryIndex vérifie taille et checksum de l’en-tête puis sonde le PCM de SameBoy à 8192 Hz sur 24 secondes émulées au maximum. Le résultat est mis en cache par chemin, taille et mtime. Cette vérification agit uniquement sur la note musicale. Les fichiers inconnus de GB2MID restent éligibles. Une détection positive peut correspondre à un bruitage. Les intros longues, certaines cartouches spéciales et les jeux exigeant une interaction particulière peuvent être manqués.

Le démarrage utilise les registres de fin de démarrage décrits dans [Pan Docs](https://gbdev.io/pandocs/Power_Up_Sequence.html). Pas de BIOS commercial ni d’accès aux données de sauvegarde. La sortie est stéréo à 44100 Hz. Les repères utilisent exclusivement des états de l’instance audio en mémoire, jusqu’à 16 par session. Les séquences supplémentaires sont des positions de reprise après silence, sans nom de morceau supposé.

La commande `python3 music/catalog.py GAMELIST.XML > music/src/main/assets/gb2mid.tsv` produit le catalogue à partir de la révision 4c5909b de GB2MID. Le changement de morceau repose sur la lecture effective d’une entrée de table pendant le démarrage. Le lecteur substitue les octets du descripteur sélectionné dans une copie privée avant de relancer l’émulation. Seule la première table observée est explorée. Certains jeux indexent séparément les instruments, le tempo ou les banques, changent de moteur pendant le jeu ou vérifient leur propre code. Le résultat peut être incomplet ou incorrect. Aucun fichier MIDI intermédiaire.

Les 27 familles de SongTables sont testées sur des tables synthétiques. Le test Hudson exécute aussi un programme LR35902 qui consulte deux descripteurs et contrôle les fréquences obtenues. Un autre programme réagit à Start et A, vérifie les reprises après silence et le chargement d’un repère.

## Sources et hypothèses

[LADX 2a5c2c0](https://github.com/zladx/LADX-Disassembly/tree/2a5c2c0) fournit les dix MD5 de ladx.md5, et les ID de src/constants/sfx.asm de 01 à 61 hexadécimal. 00 et FF exclus. Dans src/code/bank0.asm, PlayAudioStep à 08A4 appelle 1F, 1B puis 1E à 4006. Dans src/code/audio/sfx_entry_point.asm, 1F:4000 initialise D300–D3FF et NR52/50/51. music_1.asm et music_2.asm utilisent D368. Le pilote GBS applique le rythme normal VBlank uniquement, sans logique de scène ni effets externes. 0400 et 0420 sont les emplacements du nouveau pilote en mémoire. La compatibilité des dix versions et des 97 sélections reste expérimentale. Le code brut à 013F peut faire partie du titre des anciens en-têtes.

[GB2MID 4c5909b](https://github.com/turboboy215/GB2MID/tree/4c5909b) contient 3425 entrées rom et 138 chaînes format distinctes, dont les dix éditions DX sous Hirokazu_Tanaka. Champs name, gamecode, rev, checksum, crc32, format, part, banks et parameters. CRC32 prioritaire puis repli sur checksum. Les entrées US 1.0 et 1.2 ont le même CRC dans le XML. Les deux françaises indiquent 1C,1F et paramètre 4. La numérotation à partir de 1 correspond à 1B et 1E. Les pilotes de conversion produisent des événements MIDI et demandent des paramètres particuliers. La version 100004 intègre un index dérivé et des méthodes de repérage de tables sous GPLv3. La présence dans la base ne prouve aucune compatibilité audio.

[gbsplay e2cf246](https://github.com/mmitch/gbsplay/tree/e2cf246) documente l’en-tête GBS et les adresses de chargement, init, play et pile. GPLv1+. [Nelly 9e09537](https://github.com/Thysbelon/Nelly-GB-synth/tree/9e09537) convertit notes et pitch bend en fréquences et pilote les registres APU, GPLv3. [SameBoy ea667ad](https://github.com/LIJI32/SameBoy/tree/ea667ad) propose CPU et APU complets sous licence Expat dans Core. SameBoy Core est compilé dans librom_audio.so. [libgme](https://github.com/libgme/game-music-emu) exécute directement le CPU et l’APU GBS et produit du PCM stéréo 44100 Hz. Ce moteur reste dédié au profil LADX.

## Tests hôte

tests/Test.java génère en mémoire un programme original qui relie trois banques, transmet l’ID et joue une impulsion. Les fréquences sont contrôlées par comptage des passages par zéro. Ces tests ne valident aucune musique commerciale.

## Livraison sans accès aux secrets

En attendant les secrets, le workflow peut publier une APK déjà signée localement et envoyée dans le stockage Git du fork privé. Le fichier signed-release.txt contient le code de version, la révision source du commit parent, l’identifiant du blob Git et le SHA-256. Aucun secret. La compilation et les tests restent obligatoires. La publication vérifie aussi le certificat dédié, les deux ABI, le nom du paquet et la révision inscrite par Gradle dans l’APK. Une livraison antérieure ne peut pas être réutilisée pour un nouveau numéro de build.

## Sélection directe en version 100005

Avant la sonde générique, deux profils supplémentaires sont prioritaires.

- [pret/pokered](https://github.com/pret/pokered/tree/1982c0c) fournit les SHA-1 et la formule de calcul des 45 identifiants. Les [symboles](https://github.com/pret/pokered/tree/c88672b) de Red et Blue anglais concordent. Un programme original en mémoire efface la WRAM, place la banque dans hLoadedROMBank et C, l’identifiant dans A, appelle PlayMusic à 23A1 puis Audio1, 2 ou 3 à chaque VBlank. Les routines et les morceaux sont ceux de la ROM importée. Aucun code ni morceau de Pokémon distribué.
- [GB Studio](https://github.com/chrismaltby/gb-studio/blob/develop/src/shared/lib/uge/ugeHelper.ts) exporte un descripteur hUGESong_t de 21 octets. On vérifie les quatre listes contiguës, les pointeurs et les motifs de 64 lignes dans une seule banque. Le lecteur copie cette banque dans une image de travail à 4000 et exécute [hUGEDriver](https://github.com/SuperDisk/hUGEDriver/tree/d6863d2) à chaque VBlank. Le fichier huge.bin ne contient que le moteur du domaine public. Depuis une copie propre de cette révision et avec RGBDS 0.9.4 sur le PATH, exécuter `bash music/build-huge.sh /chemin/vers/hUGEDriver`. Limites actuelles de 256 descripteurs, 1 à 64 ticks par ligne, sans routines personnalisées ni tempo par timer spécifique au jeu.

Le mode générique compare les passages par zéro de deux canaux sur douze fenêtres de 250 ms, y compris face au démarrage original et à la même position non modifiée. Jusqu’à 64 entrées candidates. Ce filtre peut masquer deux morceaux qui commencent de façon similaire ou conserver des variations sonores du même thème.

## Version 100006

- Le fichier gb2mid.tsv garde les 3 425 lignes dans l’ordre du XML. Les cinq premières colonnes alimentent SongTables. Suivent le titre, le type de prise en charge, le code, la révision, le checksum, la partie, les banques et les paramètres bruts et enfin le CRC32 original. Le [DAT No-Intro](https://github.com/libretro/libretro-database/blob/master/metadat/no-intro/Nintendo%20-%20Game%20Boy.dat) attribue 337FCE11 à Rouge FR et D03426E9 à Jaune FR. Le XML attribue D03426E9 aux deux. Le filtre « Profils dédiés » désigne un pilote disponible, sans validation implicite.
- Kanto reconnaît huit SHA-1 européens supplémentaires issus de ce DAT. Les séquences d’instructions de PlayMusic, du changement de banque et des trois AudioN_UpdateMusic doivent être retrouvées sans ambiguïté. Les identifiants supposent la même organisation des en-têtes que les éditions anglaises. Les profils régionaux exigent une validation physique.
- Les libellés de LadxTitles suivent les constantes MUSIC_ de LADX. Les noms français décrivent le contexte de jeu.
- Le lecteur hUGE utilise le modèle DMG ou CGB de l’en-tête et une horloge de 64 Hz d’après [GBVM](https://github.com/chrismaltby/gbvm/tree/8627ba7), include/music_manager.h et src/core/music_manager.c. Le test vérifie la hauteur après 60 ticks. Les scripts du jeu et événements personnalisés ne sont pas exécutés.
- [agbplay](https://github.com/ipatix/agbplay/tree/a6032f1) est compilé en bibliothèque partagée LGPLv3 avec fmt 11.2.0. Les adaptations reproductibles sont dans prepare-gme.sh et agb.cpp. MP2KScanner vérifie les tables, les lecteurs et le mode audio. MP2KContext synthétise en stéréo à 44 100 Hz à partir des octets de la ROM. Aucun lecteur de fichiers externe. Les profils manuels et formats GSF restent exclus. La détection en bibliothèque est mise en cache. Chaque lecture reconstruit son propre contexte.
- Pour reconstruire les dépendances, lancer `bash music/prepare-gme.sh`, puis `bash music/test-host.sh` et `bash gradlew :app:assembleMusicTest` avec JDK 21, CMake, GCC compatible C++20 et le SDK indiqué dans le workflow. Les tests utilisent uniquement des données générées.

## Version 100007

- [Tetris](https://github.com/meithecatte/gbtetris/tree/5b2a33f) fournit les deux MD5, les dix identifiants documentés de constants.asm, hDemoNumber en FFE4, wPlaySong en DFE8 et les sauts de mise à jour et de réinitialisation en 7FF0 et 7FF3. La pile est déplacée sous la RAM audio. Le test utilise ses propres routines.
- [Make Software](https://github.com/turboboy215/GB2MID/blob/4c5909b/GBMLIB/MAKE.C) couvre notamment DuckTales 2 en banque 03. Le lecteur recherche le chargeur, élimine les pointeurs hors banque et les masques de bruitage puis essaie les descripteurs sur une copie de la ROM. Ce mécanisme dépend du premier accès musical du jeu.
- GB Studio 3.0.3 exporte des instruments de 4, 4 et 8 octets. Les versions plus récentes étudiées en utilisent 6 pour chaque type. Le mode Auto privilégie les fonctions de la ROM si leurs signatures et leurs références croisées en WRAM concordent dans la banque fixe (ROM simple ou MBC5). Sinon il compare les masques de déclenchement des instruments utilisés. Les boutons Ancien et Récent forcent les pilotes externes. Le script build-huge-legacy.sh reconstruit le moteur du domaine public dd94884 depuis un clone complet de SuperDisk/hUGEDriver avec RGBDS 0.9.4. Les deux pilotes externes omettent les rappels de scripts. Les séquences sans masque plausible dans aucun des deux formats sont écartées.
- [Butano](https://github.com/GValiente/butano/tree/d09cd35) peut intégrer une banque MSL générée par mmutil. Le lecteur vérifie les objets et les tables, normalise les anciens en-têtes dans une copie et joue le module choisi avec [Maxmod headless](https://github.com/blocksds/maxmod/tree/d02017c) sous licence ISC. Le script de préparation corrige le masque à 32 canaux et borne la lecture des échantillons. Le mixeur est global et exclusif. Les banques compressées, la lecture AAS ou GBT et les commandes dynamiques du jeu ne sont pas prises en charge. La détection MP2K reste disponible.

### music-merge 100009

- Les points d’entrée de la banque 0x39 des deux Oracle sont documentés dans [code/audio.s](https://github.com/Drenn1/oracles-disasm/blob/21c924afdc8a13225e849214479d5113da2ec226/code/audio.s). Voir aussi code/bank0.s, include/hram.s et constants/common/music.s à la même révision. Le lanceur reproduit le timer à vitesse normale. Les profils vérifient les vecteurs et le code AZ8/AZ7 ou le CRC32. Les identifiants vides et les deux entrées inutilisées de Seasons sont exclus. Les tests emploient des vecteurs synthétiques.
- Quand les tables échouent, CallDriver observe dans SameBoy les chargements de registres suivis d’un appel, d’un saut ou d’une écriture en mémoire de travail. La sélection agit une seule fois dans le processeur émulé. Dix emplacements au plus sont essayés autour du premier signal soutenu. La recherche compare trois secondes de PCM et les fréquences écrites dans l’APU. Il faut trois résultats distincts. Huit échecs consécutifs terminent une direction de recherche. Les bruitages, logos, jeux nécessitant des entrées particulières et morceaux avec une introduction commune restent des limites.
- La route CALL exporte dans le XML l’offset physique décimal site, l’identifiant id, le bloc de départ block et la limite inputEnd en seizièmes de seconde. La banque affichée est celle du site de sélection. Aucun état de l’émulateur ni octet de ROM dans le XML.
- Les 3 425 fiches se répartissent entre 28 profils dédiés, 1 563 tables expérimentales et 1 834 fiches sans profil spécialisé. Ce décompte mesure le catalogue. Seules les ROM importées permettent d’établir la compatibilité réelle.
