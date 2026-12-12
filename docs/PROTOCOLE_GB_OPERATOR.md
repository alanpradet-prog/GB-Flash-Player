# Protocole USB du GB Operator (Epilogue)

Sources : rétro-ingénierie publique (jaames/gb-operator-reverse-engineering, N0ciple/gbopyrator) **et captures USB
du logiciel officiel Playback** faites par Mister Chocos (7–8 décembre 2026, firmware 10.x, Wireshark + USBPcap) :
Super Mario Land 3, Wario Land, Pokémon Émeraude (GBA), Pokémon Argent.

## Identifiants USB
- Firmware 9.0+ : `16D0:123D` — ancien firmware : `1D50:6018`. Interface vendeur, endpoints BULK `0x01` (OUT) / `0x81` (IN).

## Commandes (hôte → lecteur)
Paquet de **64 octets** : `[0]` = commande, `[1..59]` = paramètres, `[60..63]` = **CRC32-MPEG2** (petit-boutiste) des 60 premiers octets.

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

## Manque encore (captures à demander)
- **Upload Save GBA** (aucune capture) et les autres types de save GBA (SRAM, Flash 64, EEPROM) pour connaître le code `type`.
- Écriture de ROM sur cartouche flashable.
