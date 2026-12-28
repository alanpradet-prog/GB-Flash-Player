# Moteur de musique (onglet Musique)

- **gbsplay** (https://github.com/mmitch/gbsplay, GPL v1 ou ultérieure) : émulation du processeur et du son de la
  Game Boy. Fichiers d'origine modifiés, chaque modification est marquée `[GB Flash Player]` :
  - `gbcpu.c/h` : crochet sur les instructions CALL (repérer et détourner l'appel qui lance une musique) ;
  - `gbs.c` / `libgbs.h` : ouverture d'une ROM entière en mémoire avec ses propres vecteurs, mode « moteur seul » ;
  - `gbhw.c/h` : LY / STAT / interruptions d'écran, banques de RAM CGB, VRAM, OAM, double vitesse, manette ;
  - `mapper.c` : vrais contrôleurs MBC1 / MBC3 / MBC5, banques ramenées à la taille de la ROM.
- `musique.c/h` : recherche automatique (aucune donnée par jeu) — le jeu tourne seul, on repère l'appel qui démarre
  sa musique et le numéro passé, puis on liste les morceaux en changeant ce numéro.
- `gbfp_jni.c` : pont vers Kotlin (`fr.alanpradet.gbflashplayer.music.GbsNative`).
