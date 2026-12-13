# Musique GBA (libgbfpgba.so)

Moteur **MP2K** (« Sappy », le moteur son du SDK Nintendo utilisé par la plupart des jeux GBA du commerce),
lu et synthétisé par **agbplay** (© ipatix, LGPL v3) — https://github.com/ipatix/agbplay, révision `a6032f1`.
Texte formaté par **fmt** (© Victor Zverovich, MIT) — révision `40626af`.

Intégration d'après le travail de **Smalink (GBrew.fr)**, module `music` de GBMusicTest.

## Retouches de agbplay (les mêmes que Smalink)
- `Resampler.cpp` : `boost::math::sinc_pi` remplacé par une petite fonction sinc (pas de Boost sur Android).
- `SequenceReader.cpp` : au plus 4096 événements d'affilée sans délai (une séquence cassée ne bloque plus).

Fichiers non repris : lecture de fichiers, GSF, interface, export, AVX2. `Rom.cpp` est remplacé par deux fonctions
dans `gba_musique.cpp` : rien n'est lu sur le disque, tout vient de la copie de la ROM passée par l'appli.

## Ce que fait gba_musique.cpp
- **Liste des musiques** : la table MP2K mélange musiques et bruitages. On garde les morceaux du lecteur dont les
  morceaux ont le plus de pistes (le lecteur « BGM » ; les bruitages en ont 1 ou 2), sans doublon, et on écoute
  chacun 16 s (synthèse à 8 kHz) : jingle s'il s'arrête seul avant 12 s, écarté si rien d'audible.
  Pokémon Rouge Feu (FR) : 73 musiques (dont 4 jingles) en 8 s sur PC.
- **Lecture** : stéréo 16 bits, numéro = (table << 16) | n° du morceau.

Limite connue : certaines versions modifiées (ex. Pokémon Éclat Pourpre, Heart & Soul) ne sont pas reconnues par
le scanner d'agbplay.

La bibliothèque est séparée de l'appli (libgbfpgba.so) : elle peut être remplacée, comme le prévoit la LGPL.
