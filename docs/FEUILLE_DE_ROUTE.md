# Feuille de route

## Avant la V1 (sortie publique)
- [x] **Images sans « Nintendo » ni « Game Boy »** : icône, bannière télé, logo de l'en-tête, fonds bleu et gris foncé
  (maquette validée par Alan le 24/12).
- [x] Icône de la fiche Google Play sans les inscriptions (vérifié le 27/12).
- [ ] Retours des testeurs sur la 0.9.6 (télé, téléphone, lecteurs de cartouches) : voir `docs/TESTS.md`.
- [ ] Play Console : activer Android TV (ajouté le 27/12, il manque une capture d'écran télé ; bannière prête).
- [ ] 12 testeurs inscrits au test fermé (9 le 28/12), puis 14 jours de test.
- [ ] Passage du test fermé à la production dans la Play Console.
- [x] README en anglais (28/12).
- [x] Dépôt GitHub en public, code source seulement, sans clé ni compilation automatique (28/12).
- [ ] README : retirer la mention « test fermé » quand le lien Google Play est ouvert à tous.
- [x] `versionCode` 98, `versionName = "1.0.0"`, entrée `CHANGELOG.md` ouverte.
- [ ] Compiler et tester la 1.0.2 (100) : boutons tactiles, shader GBA, couleurs GBC.
- [ ] Étiquette `v1.0.0`, après accord d'Alan.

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
