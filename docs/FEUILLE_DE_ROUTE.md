# Feuille de route

## Avant la V1 (sortie publique)
- [ ] **Images sans « Nintendo » ni « Game Boy »** : icône de l'appli, bannière télé (`tv_banner`), logo de l'en-tête
  (`logo_appli`), fonds n° 1 et n° 7 (paysage et portrait), et l'icône de la fiche Google Play si c'est la même.
  Maquettes à valider par Alan avant de coder.
- [ ] Retours des testeurs sur la 0.9.6 (télé, téléphone, lecteurs de cartouches) : voir `docs/TESTS.md`.
- [ ] Passage du test fermé à la production dans la Play Console.
- [ ] README : retirer la mention « test fermé » quand le lien Google Play est ouvert à tous.
- [ ] `versionCode` +1, `versionName = "1.0.0"` (sans « Beta »), entrée `CHANGELOG.md`, étiquette `v1.0.0`.

## Prochaines étapes
1. **GB Operator — SDK officiel** : passer les écritures et l'horloge sur le protocole officiel quand un testeur a un
   firmware avec SDK (la 0.9.3 l'affiche dans le journal). GBA fait en 0.9.3.
1b. **Lecteur de musique** des jeux copiés (style Epilogue « Music ») : à étudier (jouer depuis la ROM de l'utilisateur,
   petite base de pistes par jeu, rien de copyrighté livré avec l'appli).
1c. **Refonte graphique** (transparences, effets modernes) en gardant la même architecture.
2. **GBxCart / Joey Jr — écriture des saves GBA EEPROM** (reprendre FlashGBX).
3. **Horloge MBC3** (Pokémon Or/Argent/Cristal) : lecture/écriture, synchro avec l'émulateur.
4. **GB Operator — flash de ROM** (capture à faire).
5. Dossier partagé dans le stockage du téléphone (ROM + saves accessibles, éviter les doublons) — en réflexion.
6. Options mises de côté : **résolution de rendu** (auto/1080p/native) et **latence du son** (normale/réduite).
7. Base de données des homebrews (GitHub + formulaire) — plus tard.
8. Hyperkin **SmartBoy** — après les autres lecteurs.
9. Version publique : vraie clé de publication (Play Store), au lieu de la clé debug.
