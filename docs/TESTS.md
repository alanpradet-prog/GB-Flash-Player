# Tests à faire par les testeurs

**[Envoyer un retour de test](https://github.com/alanpradet-prog/GB-Flash-Player/issues/new?template=retour_test.yml)** (formulaire, compte GitHub gratuit nécessaire).

État au 28/12/2026, version 1.0.2. Pour chaque test : lecteur, version de son firmware, jeu, résultat, et le journal
(Accueil > Journal > Partager). **Faire d'abord un backup de la save, et tester l'écriture sur une cartouche sans valeur.**

## Lecteurs
**Joey Jr (firmware FlashGBX)** — seule la connexion est validée, tout le reste est à tester
- [ ] Backup ROM GB, GBC, GBA
- [ ] Backup save, puis flasher la save
- [ ] Jouer depuis la cartouche, avec retour de la save
- [ ] Test mémoire (Paramètres > Outils avancés)
- [ ] Flasher une ROM (cartouche réinscriptible)

**GB Operator**
- [ ] Flasher la save GB / GBC (commande corrigée en 0.9.3)
- [ ] GBA : identification et jaquette, backup ROM
- [ ] GBA : backup puis flash d'une save EEPROM, SRAM et Flash
- [ ] GBA : jouer depuis la cartouche, avec retour de la save
- [ ] Test mémoire
- [ ] Journal : ligne « SDK officiel Epilogue »

**GBxCart RW**
- [ ] v1.4 : Pokémon Or / Argent / Cristal (backup et flash de la save), jeu MBC2, ROM GBC de 4 à 8 Mo
- [ ] v1.4 : saves GBA SRAM et Flash (backup et flash)
- [ ] v1.4 : flash de ROM et test mémoire
- [ ] v1.3 (ancien firmware L1) : GBA sans hub USB (instable avec un hub), flash de ROM (mode test, cartouche sans valeur)

**ChisFlash Burner**
- [ ] Flashcart GB : flasher une save, la relire, vérifier qu'elle est identique
- [ ] La même save après 1 h débranchée
- [ ] Backup GB, GBC, GBA et test mémoire

## Application (1.0.2)
- [ ] Boutons tactiles : taille, pincer, A/B inversés, tournés, séparés ; portrait et paysage ; L / R en GBA
- [ ] Shader « GBA Color + Dot » et option « Correction des couleurs GBC »
- [ ] Mi Box 4 et télés anciennes : installation depuis Google Play, jeu et shaders
- [ ] Télé : tout à la télécommande (connexion, menu du jeu, partage, réglages, lecteur de musique en haut à droite)

## Pas encore possible (inutile de tester)
- GB Operator : flash de ROM.
- ChisFlash Burner : saves GBA EEPROM.
- GBxCart RW et Joey Jr : saves GBA EEPROM (lecture et écriture).
- Tous : heure des cartouches Pokémon Or / Argent / Cristal.
