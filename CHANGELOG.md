# Historique des versions — GB Flash Player (Android)

> **Suivi du projet** : le dépôt GitHub (code, historique, journal, versions) est tenu à jour par **Claude**, à la
> demande d'AlanPradet (23/12/2026). Les nouvelles versions sont publiées avec son accord. Règle complète : `AGENTS.md`.

## 1.0.2 — décembre 2026
- **Émulateur, disposition des boutons** (Smalink) : « Déplacer les boutons » devient **Disposition des boutons
  (place et taille)** dans le menu du jeu, en mode tactile.
  - Toucher un bouton le sélectionne : une barre **− 120 % +** apparaît à côté (60 % à 160 %, par pas de 10 %).
    Toucher le pourcentage remet la taille d'origine. On peut aussi pincer le bouton à deux doigts.
  - **A et B** : par défaut, un seul bloc comme avant (le pouce glisse de B à A). Le bloc sélectionné propose
    **⇋ miroir** (A passe de l'autre côté), **⟳ rotation** par 45° (les lettres restent droites) et **Séparer** :
    A et B ont alors chacun leur place et leur taille, sans glissé de B à A. **Grouper A-B** remet le bloc.
  - Taille, miroir / rotation et A/B séparés sont gardés par orientation, comme la place. « Réinitialiser » remet
    tout d'origine.
  - L'entrée n'apparaît pas sur TV ni sur un appareil sans écran tactile.
- **Émulateur, nouveau shader « GBA Color + Dot »** (Smalink) : le préréglage GBA de Smalink. D'abord gba-color
  (couleurs de l'écran de la Game Boy Advance, Pokefan531 d'après Color Mangler de hunterk, domaine public), puis Dot
  avec les mêmes réglages que « Dot + Pixel Transparency v1.1 ». Une ligne de plus dans la liste des shaders ; à
  choisir dans le réglage du shader GBA (séparé de celui du GB/GBC). Crédits ajoutés dans « À propos » et les licences.
- **Émulateur, option « Correction des couleurs GBC »** (Smalink) dans le menu des jeux Game Boy / Color : la
  correction des couleurs de Gambatte (mode « accurate », qui imite l'écran de la Game Boy Color). Cochée par défaut,
  comme le cœur le faisait déjà : rien ne change tant qu'on n'y touche pas. Décochée, les couleurs sont brutes, plus
  saturées. Mémorisée, appliquée tout de suite ; cachée en GBA et en Super Game Boy.

## 1.0.1 — décembre 2026
- **Google Play : installation sur les box Android TV plus anciennes** (signalé par Mister Chocos sur Mi Box 4) : l'appli
  demandait OpenGL ES 3 alors que la version 2 suffit, et Google Play grisait la box.

## 1.0.0 — décembre 2026
- **Première version 1.0** : elle reprend toute la 0.9.6 (voir ci-dessous).
- **Icône, bannière télé, logo et fonds d'écran** : même dessin, sans les inscriptions « Nintendo » et « Game Boy ».

## 0.9.6 — décembre 2026
- **Télé : musique en cours** (idée de Mister Choco) : lecteur en haut à droite dans Accueil, Bibliothèque et Paramètres, avec pause et arrêt.
- **Accueil** : en paysage sur téléphone, « Tester la mémoire » n'est plus écrasé (la colonne défile) ; en portrait, le nom de l'appli n'est plus coupé.
- **Jukebox** : « 1 bande-son » au singulier.
- **Jukebox, page d'un jeu** : les pistes ne passent plus sous le lecteur ; elles s'effacent en dégradé juste au-dessus.
- **Fond d'écran** : nouveau fond « Gris foncé, logo Game Boy » et option **Flou du fond d'écran** (Aucun / Léger / Fort) dans les Paramètres, pour tous les thèmes. Fond Game Boy du thème Bleu centré en portrait.
- **Jukebox : durée réelle pour tous les jeux Game Boy** (Claude, à la demande de Smalink) :
  - Quand le format de la musique n'est pas connu (jeux du commerce, routes génériques), le morceau tourne sans être
    joué, dans une 2e copie du moteur. On relève ce que le jeu écrit dans la puce son : quand le morceau reboucle, il
    réécrit exactement la même chose. On en déduit 1 tour (intro + boucle), puis même règle qu'avant : 1 tour (2 sous
    30 s) et un fondu de 8 s.
  - La lecture démarre tout de suite ; la mesure se fait à côté (quelques secondes) et la fin s'ajuste quand elle
    arrive. Durées gardées sur le téléphone.
  - Si la boucle n'est pas trouvée (pilote qui ne se répète jamais à l'identique, morceau qui ne boucle pas), la durée
    fixe de 3 minutes reste. Les durées calculées (GB Studio, GBT, Maxmod, GBA MP2K) restent prioritaires.
  - Chaque canal est comparé séparément : certains pilotes (Konami, Castlevania II…) font avancer chaque canal à son
    propre rythme. Sur Castlevania II : 19 musiques sur 21 ont leur vraie durée (contre 9, dont des fausses).
  - Morceau qui ne boucle pas et s'arrête (le jeu cesse d'écrire dans la puce son) : sa vraie durée est affichée et la
    lecture s'arrête à sa fin, au lieu de 3:00.
  - Plus de coupure à 3 min pendant la mesure : tant qu'elle n'a pas répondu, le morceau continue (6 min au plus).
  - Vérifié sur les jeux de contrôle de Smalink : Pokémon Bleu (US et FR, 44 musiques sur 44, contre presque aucune),
    Tetris (les fins de morceau sont maintenant vues), Link's Awakening DX (mesuré aussi : environ 67 boucles et 27
    morceaux qui s'arrêtent), Oracle of Seasons (52 boucles, 4 sans durée), DuckTales (8 sur 9), Bomberman Quest.
    Corrections : les vibratos et les réglages de longueur de note ne cachent plus la boucle, une longue intro n'est
    plus prise pour une boucle courte, un canal qui répète une seule note est ignoré. Les routes génériques
    « Extraits » (DuckTales 2) ne sont pas mesurées : elles gardent 3 min.
- **Jukebox : musique figée sur certains jeux du commerce** (Claude, signalé par Smalink sur Final Fantasy Legend) :
  la recherche pouvait garder une mauvaise routine de mise à jour du son : la musique démarrait puis restait sur
  une note tenue (ou du silence). La routine choisie doit maintenant faire écrire le pilote dans la puce son
  pendant l'essai. Sur les 12 jeux de contrôle, seul Final Fantasy Legend change. Pour un jeu déjà trouvé :
  « Réinitialiser la bande-son ».
- **Jukebox : pilotes sans numéro de morceau** (Claude, à la demande de Smalink) : certains pilotes (Alberto José
  González : Schtroumpfs Nightmare…) n'ont pas de numéro de musique, chaque musique a sa propre entrée dans une table
  de sauts. Quand la recherche habituelle ne trouve presque rien, l'appel qui lance la musique est redirigé vers
  chaque entrée de la table. Schtroumpfs Nightmare : 3 musiques → 16 musiques et 3 jingles. Les autres jeux de
  contrôle ne changent pas. Pour un jeu déjà trouvé : « Réinitialiser la bande-son ».
- **Jukebox : listes vérifiées avec GB2MID** (Claude, à la demande de Smalink) : un son dont le jeu cesse de
  s'occuper avant 12 s est classé en jingle, même si une note reste tenue ensuite (Schtroumpfs Nightmare : un
  bruitage de 5 s n'est plus une musique). Les numéros lus après la fin de la table du jeu ne sont plus gardés
  (Final Fantasy Legend : 20 → 18 pistes, les 17 musiques que GB2MID trouve + 1). Les autres jeux de contrôle ne
  changent pas. Pour un jeu déjà trouvé : « Réinitialiser la bande-son ».
- **Jukebox : listes de musiques plus propres** (Claude) : un numéro qui rejoue une musique déjà trouvée avec ses
  parties passées d'un canal à l'autre, ou qui mélange les canaux de plusieurs musiques, n'est plus compté ; une
  piste dont le son reste figé (pilote planté, note tenue) est écartée, ainsi que les numéros qui ne jouent que
  quelques notes muettes relancées (données lues comme une musique). Final Fantasy Legend : 117 → 20 pistes ;
  Schtroumpfs Nightmare : 2 pistes cassées en moins. Aucun changement sur Astérix, DuckTales, Castlevania II,
  Bomberman Quest, Oracle of Seasons. Pour un jeu déjà trouvé : « Réinitialiser la bande-son ».
- **Jukebox : musiques GBT Player** (Smalink) :
  - Le Jukebox trouve le pilote GBT Player dans les ROM Game Boy et Game Boy Color (variantes GB Studio / GBVM,
    GBDK et RGBDS) et joue ses morceaux avec SameBoy. Chaque morceau candidat est vérifié à l'écoute avant d'être
    gardé.
  - The Mayor of Sanctuary DX v3.1 : les 18 morceaux de son menu musical, avec leurs titres.
  - Les jeux dont la bande-son n'avait pas été trouvée sont réexaminés une fois. Les albums déjà trouvés ne
    changent pas.
  - Durée réelle des morceaux GBT : un tour complet (intro + boucle) est calculé depuis les données du morceau
    (vitesse, sauts et coupures du pilote). Le lecteur joue 1 tour (2 sous 30 s) puis un fondu de 8 s, comme pour
    hUGEDriver. Si le tour n'est pas calculable, la durée fixe de 3 minutes reste utilisée.
- **Saves** : un jeu GBA et un jeu GB du même nom n'écrasent plus la save l'un de l'autre (dossier « (GBA) » à part).
- **Licences** : « À propos » donne l'adresse du code source (GPL v3) et un bouton **Licences open source**. Ce
  bouton affiche les auteurs, licences et sources de chaque composant repris, et le texte complet de chaque licence :
  GPL v1/v2/v3, LGPL v3, MPL 2.0, Apache 2.0, OFL de la police Silkscreen, MIT, et les licences du module musique.
  Les cœurs Gambatte et mGBA sont documentés comme la dernière version de leurs dépôts libretro. LibretroDroid a
  maintenant son fichier LICENSE et la liste datée de ses modifications (`libretrodroid/MODIFICATIONS.md`).
- **Android Auto, jeux sans jaquette** : la jaquette dessinée du Jukebox (dégradé, titre en écriture pixel, cartouche
  Game Boy) remplace le triangle d'avertissement de la voiture. Même image dans la notification, sur l'écran
  verrouillé et sur le lecteur de la voiture.
- **Émulateur, rendu Game Boy** (Smalink) :
  - Nouvelle palette **BGB 0.3 — un peu vert** (PixelShift 03 du cœur Gambatte) dans « Affichage Game Boy ».
  - Nouveau shader **Dot + Pixel Transparency v1.1** : grille de points LCD (Dot) puis transparence des pixels
    clairs, qui laissent voir le fond de l'écran comme sur une vraie Game Boy sans rétroéclairage.
  - Option **Pixels entiers (upscale parfait)** dans le menu : chaque pixel du jeu devient un carré de même taille.
    L'image est parfois un peu plus petite, avec un bord noir. Le choix est mémorisé.
  - Le **shader** et les **pixels entiers** sont mémorisés **à part pour la GBA** : le réglage choisi pour la
    Game Boy / Color ne s'applique plus aux jeux GBA, et inversement.
- **Dossiers des ROM : GB et GBC lus ensemble.** Le dossier GB lit aussi les .gbc et le dossier GBC les .gb : c'est la
  même console, et beaucoup de collections (dont celles de RetroArch) les mélangent. Le dossier GBA ne lit que les
  .gba. Une cartouche lue va toujours dans le dossier de son format (.gb ou .gbc). Une ROM déjà présente en .gb est
  reconnue quand on lit la même cartouche en .gbc, et inversement.
- **Jukebox : durée réelle des musiques GB Studio et GBA** (Smalink). Au lieu de 3 minutes pour toutes les musiques
  qui bouclent, l'appli calcule la durée d'un tour (intro + boucle) :
  - jeux GB Studio (hUGEDriver, pilotes Ancien et Récent) : d'après les données de la musique, à la seconde près ;
  - jeux GBA (moteur MP2K) : agbplay rejoue la musique en accéléré jusqu'à son premier retour de boucle.
  - homebrews GBA (Maxmod, jeux Butano) : le séquenceur de Maxmod avance seul, sans son, jusqu'au retour de boucle.
  On entend 1 tour complet (2 si le tour fait moins de 30 s), puis un fondu de 8 s sur le début du tour suivant.
  La durée affichée se met à jour dès qu'elle est connue. Les autres jeux gardent 3 minutes.
- **Android Auto** : GB Flash Player apparaît dans les applis de musique de la voiture.
  - On y trouve les jeux dont la bande-son est déjà trouvée, avec leurs pochettes, puis leurs musiques.
  - Les commandes au volant et la carte de musique à côté de la navigation (Waze, Maps) fonctionnent.
  - « Lecture » sans rien de chargé reprend le dernier morceau écouté.
  - La recherche des musiques d'un nouveau jeu se fait dans l'appli, pas dans la voiture.
  - Tant que l'appli n'est pas sur le Play Store, Android Auto ne l'affiche qu'avec ses « Sources inconnues » activées
    (mode développeur d'Android Auto).
- **Musique en arrière-plan** : la lecture continue quand on quitte l'appli ou qu'on éteint l'écran. Une notification
  permet de passer au morceau précédent ou suivant, de mettre en pause et de fermer. Les mêmes commandes sont disponibles
  sur l'écran verrouillé et avec un casque Bluetooth. La musique se met en pause si on débranche le casque. Lancer un jeu
  coupe la musique et retire la notification.
  La notification et l'écran verrouillé affichent la jaquette du jeu quand elle existe.
- **Réinitialiser la bande-son / choix du moteur** : déplacé de l'appui long sur la jaquette vers le **Diagnostic** de la
  page du jeu (bouton « Choisir le moteur et réinitialiser… »). Sur téléphone, les boutons Copier, Partager et Exporter
  du Diagnostic passent à la ligne : « Exporter » n'est plus écrasé.
  Le texte du Diagnostic s'affiche en anglais pour une interface en anglais ; la copie, le partage et l'export
  restent en français.
- **La musique continue quand on change d'onglet** (avant : quitter le Jukebox la coupait). Seul le lancement d'un jeu
  l'arrête. Pour l'arrêter sinon : pause, ou « Fermer » dans la notification.
- **Barre de musique dans tout le Jukebox** (liste des jeux comprise) dès qu'un morceau est chargé. Toucher la jaquette
  ou le titre ouvre la bande-son du jeu. Dans les autres onglets, on garde la notification.
  Un petit point menthe clignote doucement sur l'icône du Jukebox quand une musique joue et qu'on est sur un autre
  onglet.
- **Bouton Sortie audio** dans la barre de musique et l'en-tête du Jukebox (téléphone et tablette, pas sur la télé).
  Il ouvre la même fenêtre système que le bouton de la notification : choix d'une enceinte, d'un casque Bluetooth ou
  d'un appareil Cast quand Android le propose.
- **Version de test installable à côté de l'officielle** : APK « …-test.apk » de la CI, nommé
  « GB Flash Player (test) ». Ses données (bibliothèque, saves, réglages) sont séparées de celles de la version officielle.
- **Dossiers des ROM configurables** (Paramètres → Dossiers des ROM) : un dossier par console (Game Boy, Game Boy Color,
  Game Boy Advance), par exemple ceux de RetroArch, pour retrouver ses jeux dans la bibliothèque et le Jukebox.
  - Par défaut, et après « Réinitialiser », c'est le dossier de l'appli, comme avant.
  - Rien n'est déplacé ni copié : l'appli lit simplement le dossier choisi.
  - Les saves restent dans l'appli : pas encore partagées avec RetroArch.
  - La permission d'accès aux fichiers est demandée au premier changement de dossier. Sur Android 11 et plus, il faut
    activer « Accès à tous les fichiers ».
- **Jukebox** : nouvel onglet Musique (pochettes avec vinyle, accent menthe) et bandeau **Reprendre** pour relancer le dernier morceau là où il s'était arrêté.
- **Musique DuckTales 2** : les 21 morceaux, avec leurs titres (moteur Make Software lu directement dans le jeu).
- **Thème GBrewFR** dans Paramètres → Thème. Boutons mauves sur fond bleu nuit et piste en cours en vert menthe.
- GBrewFR utilise un fond bleu nuit uni par défaut. Son fond d'écran se règle séparément de celui des autres thèmes.
- Sur les écrans étroits, les trois thèmes sont présentés en colonne.
- **Interface en anglais** : Paramètres > **Langue** : Auto / Français / English. En Auto, l'appli est en français si
  l'appareil est en français, sinon en anglais. Le changement s'applique tout de suite (l'écran se recharge).
- Tous les écrans traduits (accueil, bibliothèque, musique, paramètres, émulateur, fenêtres). Le **journal**
  (diagnostic) reste en français. Tailles en Ko/Mo (français) ou KB/MB (anglais).

## 0.9.5 — décembre 2026 (refonte, suite)
- **Bibliothèque : 3 affichages** (bouton d'affichage : grille → liste → bande). Grille télé : 6 jeux par ligne,
  2 rangées entières à l'écran. **Bande** (style Switch) : les jaquettes défilent en bas, le jeu choisi est affiché en
  grand ; un clic ouvre sa **fiche** (grande jaquette, infos, Jouer, Sauvegardes, Musique, ROM, Favori, Supprimer).
- **Musique** : mêmes 3 affichages pour choisir le jeu ; le lecteur n'existe que dans la page du jeu (en sortir coupe
  la musique) ; titres des pistes récupérés en ligne quand ils correspondent (fiche Zophar, texte seul).
- **Musique Pokémon Rouge / Bleu / Jaune** : la liste exacte des musiques est lue dans le jeu grâce à la base de
  GB2MID (~3 400 jeux reconnus) — 45 musiques sur Pokémon Bleu, plus de pistes « bip ».
- **Appui long sur une jaquette dans Musique** : « Réinitialiser la bande-son » pour relancer la recherche du jeu.
- **Arrondis divisés par 2** partout (boutons, jaquettes, cartes, fenêtres, menus).
- Accueil télé : le panneau de droite ne défile plus avec les flèches.
- **Onglet Musique (nouveau)** : écoute les musiques des jeux Game Boy / Game Boy Color de la bibliothèque.
  L'appli trouve **toute seule** les morceaux du jeu (elle fait tourner le jeu, repère l'appel qui lance sa musique,
  puis essaie tous les numéros) : une seule fois par jeu (une à quelques minutes), le résultat est gardé.
  Testé : Wario Land II (55 morceaux, jingles reconnus), Pokémon Or (94 morceaux). Grille des jeux, puis bande-son
  comme la maquette : Tout lire, Aléatoire, onglets Musiques / Jingles / Tout, pistes « Piste 01 »… renommables
  (appui long), mini lecteur (précédent / pause / suivant ; télé : aléatoire, répéter, temps, volume).
  Une musique qui boucle est jouée 3 minutes (fondu) avant la suivante. Pause en arrière-plan et au lancement d'un jeu.
  Moteur : gbsplay (GPL) modifié. GBA et playlists : prochaines versions.
- Accueil télé / paysage : **grande jaquette carrée** sur toute la largeur de la carte (maquette « option 2 »), infos
  condensées ; sans lecteur, la carte se réduit à « Aucun lecteur » + l'aide.
- Bibliothèque : jaquettes **carrées** qui remplissent l'encart, ▶ et ⋮ à côté du titre, filtre **Favoris**.
- Jeux sans jaquette : jaquette dessinée (couleurs du jeu, titre en écriture pixel, cartouche Game Boy en relief).
- Télécommande : le halo de sélection n'est plus coupé (pastille du lecteur, journal, filtres, vignettes, réglages).
- Accueil comme la maquette : gros bouton orange « Jouer depuis la cartouche », actions en **tuiles 2 × 2**
  (Backup ROM, Backup save, Flasher la save, Flasher la ROM) avec une explication sous chaque titre,
  badge « Cartouche officielle / réinscriptible », titres de sections en police pixel. Mêmes actions, mêmes conditions.
- Télé / paysage : logo + nom de l'appli + état du lecteur au-dessus des Actions (comme la maquette), tuiles avec le
  texte à droite de l'icône ; sans lecteur, « Connecter votre flasher » en premier et pastille « Aucun lecteur ».
- Tuiles toutes de la même taille ; « Connecter votre flasher » a la même forme que « Jouer ».
- **Journal en une ligne** (dernier message) ; « Journal » ouvre le journal complet (Copier / Partager / Effacer).
- **Carte de la cartouche** comme la maquette : grande jaquette, « Cartouche insérée », titre, type · mapper
  (ex. « Game Boy Color · MBC5+RAM+PILE »), pastilles avec icônes : ROM, save, région, **Officielle / Non officielle**.
  Le bloc « Type de cartouche » disparaît (le type est dans la carte).
- **Lecteur en haut à droite** : nom + firmware en petit ; un clic sur la pastille (icône ⏏) **déconnecte**.
  La grande carte « Déconnecter » disparaît ; sans lecteur, la carte « Connecter votre flasher » reste.
- Télé / paysage : **grande jaquette en premier**, puis « Cartouche insérée » ; pastilles ROM / save / région / origine
  plus discrètes (même style que « Game Boy · MBC »).
- **Connexion** aussi par la pastille en haut à droite (« Connecter un lecteur », icône prise), comme la déconnexion (⏏).
- **5 fonds d'écran au choix** (Paramètres > Fond d'écran), dessinés pour l'appli : logo du Discord sur bleu GBA (par défaut),
  bleu GBA à motifs, violet Game Boy Color, écran Game Boy vert, nuit pixel. Voile léger pour la lisibilité.
- À propos : GB Operator — **documentation officielle d'Epilogue** (epilogue.co/developers), captures de Mister Chocos,
  gbopyrator (ancien firmware 9.x). Sources non officielles qui ne servent plus retirées (jaames, wii-gb-operator).
- Jaquette **carrée** (format 1:1) agrandie : 200 en télé / paysage, 124 en portrait, textes à droite.
- **Bibliothèque** comme la maquette : recherche, filtres Tous / GB / GBC / GBA, badge de console sur la jaquette,
  bouton Jouer arrondi et **menu ⋮ complet, en grille ET en liste** : Sauvegardes (choisir, importer, exporter,
  partager), Exporter la ROM, Partager la ROM, Personnaliser (jeux hors base), Supprimer. En télé / paysage la grille
  n'avait plus accès aux saves : corrigé.
- Menu ⋮ d'un jeu : **Save** (fenêtre des sauvegardes), **ROM** (Exporter / Partager), Personnaliser, Supprimer.
  Dans la fenêtre des sauvegardes, le ⋮ de chaque save (renommer, exporter, partager, supprimer) est bien sélectionnable.
- Recherche plus fluide : noms calculés en arrière-plan, le clavier ne redimensionne plus l'écran, touche
  « Rechercher » du clavier pour le fermer.
- **Paramètres** en cartes « verre », boutons arrondis, 2 colonnes en télé / paysage (réglages | à propos).
- Nouvelles icônes de la barre du bas (au trait, comme la maquette) ; en-tête avec logo aussi sur téléphone.
- Télécommande : en revenant sur la colonne de gauche, celle de droite remonte tout en haut.
- Mode sombre : plus aucun texte noir (ex. « Aucun lecteur connecté ») — couleur du texte fixée sur tout l'écran.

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
