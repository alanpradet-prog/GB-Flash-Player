# Historique des versions — GB Flash Player (Android)

## 0.9.4 — décembre 2026 (refonte graphique, préparation de la V1)
- **Nouveau fond** : logo du Discord flouté (étoiles comprises), voile sombre pour la lisibilité.
- **Panneaux « verre »** semi-transparents à coins arrondis ; titre avec le logo et une police pixel (Silkscreen).
- **Barre du bas à 4 onglets** : Accueil, Bibliothèque, **Musique** (emplacement du futur lecteur), Paramètres.
  Téléphone portrait : icône + texte ; télé : barre plus fine ; téléphone paysage : icônes seules.
- Rien ne change dans le fonctionnement (mêmes écrans, mêmes boutons, même pilotage à la télécommande).

## 0.9.3 — décembre 2026
- **GB Operator : cartouches GBA** (firmware récent) — identification (titre, code, jaquette), backup de la ROM,
  backup / écriture de la save (**EEPROM 512 o et 8 Ko, SRAM 32 Ko, Flash 64 / 128 Ko**), jouer depuis la cartouche
  avec retour de la save, test mémoire (SRAM). Protocole relevé sur la capture USB de Mister Chocos (13 jeux) et recoupé
  avec la doc officielle d'Epilogue. Copie de sécurité avant chaque écriture, relecture + comparaison après.
- **GB Operator : correction** de la commande d'écriture de save GB/GBC : la taille du **jeu** est maintenant envoyée
  (comme Playback) ; avant, la taille de la save était envoyée à sa place (juste par hasard pour SML3 / Pokémon Argent).
- GB Operator : détection du **SDK officiel Epilogue** (lecture seule, affichée dans le journal) pour préparer la suite.
- Cartouches réinscriptibles / contrefaçons signalées par le GB Operator : simple information, jamais de blocage.

## 0.9.2 — décembre 2026
- **GB Operator : écriture de save GB/GBC** (protocole relevé sur captures USB de Playback) : « Flasher la save »,
  retour automatique de la save après une partie, test mémoire. Copie de sécurité avant, relecture + comparaison après.
- Messages clairs au retour de l'émulateur ; fonctions non prêtes grisées sur le GB Operator (flash ROM, GBA).
- Joey Jr : reconnexion après l'émulateur pour réécrire la save.
- Bouton « Connecter votre flasher (GBxCart RW, Joey Jr, Epilogue GB Operator, ChisFlash Burner) ».

## 0.9.1
- Joey Jr : lecture réelle du message d'accueil, réglage de vitesse USB toléré, DTR/RTS → connexion validée (V2++ L16).

## 0.9.0
- **Prise en charge du Joey Jr** (firmware FlashGBX, même protocole que le GBxCart). V2 : rappel de l'interrupteur de tension.
- Confirmation « Quitter GB Flash Player ? » sur l'écran principal (Rester par défaut).

## 0.8.9
- Télécommande : la touche Retour ouvre toujours le menu de l'émulateur sur TV / appareil sans tactile.
- Journal conservé dans un fichier (survit à la fermeture de l'appli par la box).
- « À propos » lisible jusqu'en bas à la télécommande ; remerciements aux testeurs.
- GB Operator : message clair en cas de manque d'alimentation (hub, cartouche à vibreur).

## 0.8.8
- APK release signé (clé debug) ; secours si un cœur libretro manque (copie depuis l'APK) + erreur dans le journal.
- Liste de partage maison pilotable à la télécommande (journal, ROM).
- GBxCart firmware L1 : test « cartouche officielle » désactivé (instable). Réglage « Outils avancés ».

## 0.8.7
- **Test de la mémoire de sauvegarde** (SRAM/FRAM) : 5 motifs, diagnostic (bits bloqués, puce plus petite…), remise en place vérifiée.

## 0.8.6
- GB Operator : réponse en double détectée → titre + jaquette dès la connexion, identification rapide.
- Bibliothèque : crayon pour personnaliser nom/jaquette (jeux hors base), même option en mode liste.
- Bouton « Partager » le journal.

## 0.8.5
- GB Operator : titre complet, « Jouer depuis la cartouche ». GBxCart L1 : octets parasites éliminés (en-têtes décalés).
- Jaquette : sélecteur d'image de secours pour les box TV. Vue liste de la bibliothèque. Barre du bas adaptée TV / téléphone.
- Menu émulateur : HAUT sur « Continuer » → « Quitter ».

## 0.8.4 et avant (octobre–novembre 2026)
- Fenêtre de progression avec avertissement ; shader « Aucun » ; GB Operator firmware 9.x/10.x (lecture) ;
  vérification des copies (No-Intro / somme globale / double lecture, sans bloquer les homebrews).
- Son : rééchantillonneur sinc + limiteur (fin des craquements GB/SGB), -6 dB SGB, filtre désactivé en GBA.
- Super Game Boy (mGBA) avec bordure, plein écran ; turbo stable ; navigation TV des cartes ; thème et icônes.
- Test « cartouche officielle » (indicatif) ; choix obligatoire du type de cartouche à la connexion ; À propos et licences.
- Lecteurs : GBxCart RW, ChisFlash Burner, puis GB Operator.
