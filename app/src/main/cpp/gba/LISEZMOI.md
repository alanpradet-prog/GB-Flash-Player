# Musique GBA (libgbfpgba.so)

Moteur **MP2K** (« Sappy », le moteur son du SDK Nintendo utilisé par la plupart des jeux GBA du commerce),
lu et synthétisé par **agbplay** (© ipatix, LGPL v3) — https://github.com/ipatix/agbplay, révision `a6032f1`.
Texte formaté par **fmt** (© Victor Zverovich, MIT) — révision `40626af`.

Intégration d'après le travail de **Smalink (GBrew.fr)**, module `music` de GBMusicTest.

## Retouches de agbplay (les mêmes que Smalink)
- `Resampler.cpp` : `boost::math::sinc_pi` remplacé par une petite fonction sinc (pas de Boost sur Android).
- `SequenceReader.cpp` : au plus 4096 événements d'affilée sans délai (une séquence cassée ne bloque plus).

## Retouches GB Flash Player (pour reconnaître tous les jeux, même les versions modifiées)
- `MP2KScanner.cpp`, table des morceaux : les entrées vides (pointeur nul, morceau retiré par la version modifiée)
  ne terminent plus la table (au plus 16 à la suite). Pokémon Éclat Pourpre : 11 → 370 entrées.
- `MP2KScanner.cpp`, table des lecteurs : cherchée juste AVANT et juste APRÈS chaque référence à la table des
  morceaux (Pokémon Heart & Soul range les deux tables dans l'autre ordre).
- `MP2KScanner.cpp`, réglage du son : si m4aSoundInit() n'est pas reconnu, signature cherchée partout, puis réglage
  habituel du SDK (DAC 8 bits, 13379 Hz, 8 voies, volume 15) au lieu d'abandonner.

Fichiers non repris : lecture de fichiers, GSF, interface, export, AVX2. `Rom.cpp` est remplacé par deux fonctions
dans `gba_musique.cpp` : rien n'est lu sur le disque, tout vient de la copie de la ROM passée par l'appli.

## Ce que fait gba_musique.cpp
- **Liste des musiques** : la table MP2K mélange musiques et bruitages. On garde les morceaux du lecteur dont les
  morceaux ont le plus de pistes (le lecteur « BGM » ; les bruitages en ont 1 ou 2), sans doublon, et on écoute
  chacun 16 s (synthèse à 8 kHz) : jingle s'il s'arrête seul avant 12 s, écarté si rien d'audible.
  Écoute sur 4 cœurs au plus. Pokémon Rouge Feu (FR) : 73 musiques en 3 s sur PC ; Éclat Pourpre : 91 ;
  Heart & Soul : 342 en 18 s.
- **Lecture** : stéréo 16 bits, numéro = (table << 16) | n° du morceau.

La bibliothèque est séparée de l'appli (libgbfpgba.so) : elle peut être remplacée, comme le prévoit la LGPL.
