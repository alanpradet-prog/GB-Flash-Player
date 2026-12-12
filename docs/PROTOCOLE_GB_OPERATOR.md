# Protocole USB du GB Operator (Epilogue)

Sources : rétro-ingénierie publique (jaames/gb-operator-reverse-engineering, N0ciple/gbopyrator) **et captures USB
du logiciel officiel Playback** faites par Mister Chocos (7–8 décembre 2026, firmware 10.x, Wireshark + USBPcap) :
Super Mario Land 3, Wario Land, Pokémon Émeraude (GBA), Pokémon Argent.

## Identifiants USB
- Firmware 9.0+ : `16D0:123D` — ancien firmware : `1D50:6018`. Interface vendeur, endpoints BULK `0x01` (OUT) / `0x81` (IN).

## Documentation officielle (décembre 2026)
Epilogue publie un **SDK officiel** : https://www.epilogue.co/developers (protocole : `/developers/wire-protocol`).
Il ajoute des commandes `0xA0`–`0xBF` (sessions, `SAVE_WRITE 0xB2` avec feu vert « PROCEED », horloge `0xB4/0xB5`,
statut dans chaque fin de réponse). Seulement sur firmware avec SDK : sinon le lecteur répond « commande inconnue ».
La 0.9.3 **détecte** le SDK (`GET_INFO 0xA1`, lecture seule, résultat dans le journal) sans encore s'en servir.
Licence du SDK : pas de paiement exigé pour les fonctions Operator ; GPL et ré-implémentation non abordées.

## Commandes (hôte → lecteur)
Paquet de **64 octets** : `[0]` = commande, `[1..59]` = paramètres, `[60..63]` = **CRC32-MPEG2** (petit-boutiste) des 60 premiers octets.

**Paramètres des commandes 00 / 02 / 03** (confirmés par la capture GBA ET la doc officielle) :
`[1]` = code du type de save (GB : `00` ; GBA : `01` EEPROM, `02` SRAM, `03` Flash), `[2..5]` = **taille du jeu**,
`[6..9]` = taille de la save (petit-boutiste). ⚠ Avant la 0.9.3, on croyait que `[4]` était la taille de la save en Ko :
c'était la taille du jeu (SML3 512 Ko → `08`, Pokémon Argent 2 Mo → `20`, coïncidence avec 8 Ko / 32 Ko de save).

| Cmd | Rôle | Paramètres relevés (firmware 10.x) |
|---|---|---|
| `04` | infos cartouche (Playback l'envoie toutes les 0,1–0,5 s) | aucun |
| `00` | lecture ROM (le lecteur envoie **toute** la ROM, taille détectée par lui) | GB : `00 00 00 00 <saveKo> 00 <saveTaille LE24>` — GBA : `00 00 00 00 00 01 00 <saveTaille LE24>` |
| `02` | lecture save | GB : `02 00 00 00 <Ko> 00 <taille LE24>` — GBA : `02 <type> 00 00 00 01 00 <taille LE24>` (`type 03` = Flash 128 Ko, Émeraude) |
| `03` | **écriture save** | GB : `03 00 00 00 <Ko> 00 <taille LE24>` |
| `09` | lecture horloge (RTC) | aucun |
| `10` | écriture horloge (RTC) | aucun, puis 64 octets de données |
| `15` | inconnu (envoyé avant les lectures) | aucun |

Exemples : SML3 (8 Ko) `03 00 00 00 08 00 00 20 00` ; Pokémon Argent (32 Ko) `03 00 00 00 20 00 00 80 00`.

## Réponses (firmware 10.x)
Chaque réponse est encadrée de **blocs marqueurs de 512 octets** : début `C0 DE 00 <cmd> <~cmd>`, fin `C0 DE 01 <cmd> <~cmd>`.
Entre les deux : les données, en flux continu (pas d'accusé à envoyer).

### Écriture de save (`03`) — séquence exacte
1. OUT commande `03 …` (64 octets + CRC)
2. IN bloc `C0 DE 00 03 FC`
3. OUT la save **brute** en paquets de 64 octets (**sans** CRC), d'un trait
4. IN bloc `C0 DE 01 03 FC`
Playback relit ensuite la save (`02`) pour vérifier. GB Flash Player fait pareil (`writeSaveDmg` + relecture).

### Horloge (MBC3, `09` / `10`)
Données = 5 registres × 4 octets (s, min, h, jour bas, jour haut) + les mêmes « verrouillés » + horodatage Unix 8 octets
(format des `.sav` BGB/VBA). Ex. lu : `07 00 00 00 28 00 00 00 19 00 00 00 f8 00 00 00 81 00 00 00 …`.
Écrire la save ne touche pas l'horloge : la cartouche continue de compter.

## Firmware 9.x (d'après gbopyrator, NON testé)
Accusés à envoyer (64 zéros), données en 60 + 4 ; écriture save : `03 00 00 00 00 <taille>`, puis chaque paquet de 64
octets est suivi d'un accusé de 64 octets à lire.

## Pièges connus
- La lecture courte « début de ROM » (`00 02 <taille>`) renvoie parfois les infos cartouche au lieu de la ROM :
  l'appli le détecte (en-tête incohérent) et redemande (`readRomStart`).
- Hub USB non alimenté / cartouche à vibreur / GBA : chutes d'alimentation → le lecteur se débranche ou « perd » la cartouche.

## GBA (capture « session 2 » de Mister Chocos, 10/12/2026, firmware 10.x, 13 jeux)
- **Infos (`04`)** = signature de la doc officielle : `[2]` plateforme `0x30` (+ drapeaux en bits bas : `0x0B` flashcart,
  `0x04` contrefaçon), `[3]` en-tête valide, `[5]` taille jeu 2^n (souvent **0** : prendre la base No-Intro),
  `[6]` taille save 2^n, `[7]` type détaillé (`0x10` EEPROM 512 o, `0x12` EEPROM 8 Ko, `0x22` SRAM 32 Ko, `0x30` Flash 64 Ko),
  `[13]` 1re lettre du titre, `[14..16]` code jeu, `[19]` somme d'en-tête (= ROM `0xBD`).
- Type détaillé → code commande : `0x1x`→`01`, `0x2x`→`02`, `0x3x`→`03`, `0x40`→`40`, `0x41`→`02`, `0x42`→`01`, `0x43`→`03`.
- Lecture ROM : `00 00 <jeu> <save>` ; save : `02 <code> <jeu> <save>` ; écriture : `03 <code> <jeu> <save>`, même
  séquence que le GB (bloc `C0 DE 00 03`, save brute par 64 octets, bloc `C0 DE 01 03`). Relue identique pour les 11 jeux.
- Exemples : Mario Kart SC `03 03 00 00 40 00 00 00 01 00` ; Rayman 10th `03 01 00 00 00 01 00 20 00 00` ;
  Yoshi U.G. `03 01 00 00 80 00 00 02 00 00` ; Metroid Fusion `03 02 00 00 80 00 00 80 00 00`.
- Commande `15` (avant chaque lecture) : réponse `38 00 00 01…`, rôle inconnu, **non utilisée** par l'appli.
- Pendant la session le lecteur s'est **déconnecté 3 fois** (ré-énumération USB) : alimentation.
- Les commandes des 11 jeux avec save ont été recalculées par le code de l'appli : **identiques** à celles de Playback.

## Manque encore
- Flash 128 Ko GBA : type détaillé supposé `0x31` (Pokémon Émeraude a été vu avec le code `03`) — à confirmer.
- Écriture de ROM sur cartouche flashable (capture à faire).
- Bascule des écritures et de l'horloge sur le SDK officiel (quand un testeur aura un firmware avec SDK).
