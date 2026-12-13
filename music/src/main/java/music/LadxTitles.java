package music;

// zladx/LADX-Disassembly 2a5c2c0, src/constants/sfx.asm. Index = original music ID.
final class LadxTitles {
    static final String[] NAMES = {
        "",
        "Écran titre", // 01 TITLE_SCREEN
        "Mini-jeu", // 02 MINIGAME
        "Fin de partie", // 03 GAME_OVER
        "Village des Mouettes", // 04 MABE_VILLAGE
        "Monde extérieur", // 05 OVERWORLD
        "Cordillère Tartare", // 06 TAL_TAL_RANGE
        "Boutique et hutte de la sorcière", // 07 SHOP
        "Descente des rapides", // 08 RAFT_RIDE_RAPIDS
        "Forêt enchantée", // 09 MYSTERIOUS_FOREST
        "Intérieur des maisons", // 0A INSIDE_BUILDING
        "Village des Animaux", // 0B ANIMAL_VILLAGE
        "Fontaine des fées", // 0C FAIRY_FOUNTAIN
        "Écran titre sans introduction", // 0D TITLE_SCREEN_NO_INTRO
        "Enlèvement de Toutou", // 0E BOWWOW_KIDNAPPED
        "Obtention de l’épée", // 0F OBTAIN_SWORD
        "Obtention d’un objet", // 10 OBTAIN_ITEM
        "Sélection du fichier", // 11 FILE_SELECT
        "Labyrinthe de l’œuf", // 12 EGG_MAZE
        "Château Canulet", // 13 KANALET_CASTLE
        "Cave Flagello", // 14 TAIL_CAVE
        "Grotte du Génie", // 15 BOTTLE_GROTTO
        "Cave aux Clés", // 16 KEY_CAVERN
        "Abîme du Poisson", // 17 ANGLERS_TUNNEL
        "Après le boss", // 18 AFTER_BOSS
        "Combat de boss", // 19 BOSS
        "Cinématique d’ouverture", // 1A TITLE_CUTSCENE
        "Obtention d’un instrument", // 1B OBTAIN_INSTRUMENT
        "Réveil chez Marine et Tarkin", // 1C INTRO_WAKE_UP
        "Monde extérieur sans épée", // 1D OVERWORLD_SWORDLESS
        "Gîte des Rêves · sommeil", // 1E DREAM_SHRINE_SLEEP
        "Temple du Sud", // 1F SOUTHERN_SHRINE
        "Violon des Vagues", // 20 INSTRUMENT_FULL_MOON_CELLO
        "Souterrain en vue de côté", // 21 2D_UNDERGROUND
        "Hibou", // 22 OWL
        "Boss final", // 23 FINAL_BOSS
        "Gîte des Rêves · lit", // 24 DREAM_SHRINE_BED
        "Réceptacle de cœur", // 25 HEART_CONTAINER
        "Grotte", // 26 CAVE
        "Obtention d’un bonus", // 27 OBTAIN_POWERUP
        "Conque de l’Écume", // 28 INSTRUMENT_CONCH_HORN
        "Cloche des Algues", // 29 INSTRUMENT_SEA_LILYS_BELL
        "Harpe du Reflux", // 2A INSTRUMENT_SURF_HARP
        "Marimba du Vent", // 2B INSTRUMENT_WIND_MARIMBA
        "Triangle de Corail", // 2C INSTRUMENT_CORAL_TRIANGLE
        "Orgue de l’Embellie", // 2D INSTRUMENT_ORGAN_OF_EVENING_CALM
        "Tambour des Marées", // 2E INSTRUMENT_THUNDER_DRUM
        "Chant de Marine", // 2F MARIN_SING
        "Mambo de Manbo", // 30 MANBOS_MAMBO
        "Monde extérieur · introduction", // 31 OVERWORLD_INTRO
        "Maison de M. Write", // 32 MR_WRITE_HOUSE
        "Pépé le Ramollo et cabines téléphoniques", // 33 ULRIRA
        "Tarkin et les abeilles", // 34 TARIN_BEES
        "Chant des grenouilles", // 35 MAMU_FROG_SONG
        "Construction du pont par les singes", // 36 MONKEYS_BUILDING_BRIDGE
        "Maison de Christine", // 37 CHRISTINE_HOUSE
        "Thème de Totaka · inutilisé", // 38 TOTAKA_UNUSED
        "Entrée du Roc de la Tortue", // 39 TURTLE_ROCK_ENTRANCE_BOSS
        "Pêcheur sous le pont", // 3A FISHERMAN_UNDER_BRIDGE
        "Obtention d’un objet · inutilisé", // 3B OBTAIN_ITEM_UNUSED
        "Sélection du fichier · Totaka", // 3C FILE_SELECT_TOTAKA
        "Générique de fin", // 3D ENDING
        "Repaire des Moblins", // 3E MOBLIN_HIDEOUT
        "Disparition de l’île", // 3F ISLAND_DISAPPEAR
        "Villa de Richard", // 40 RICHARD_HOUSE
        "Ballade de l’œuf · version de base", // 41 EGG_BALLAD_DEFAULT
        "Ballade de l’œuf · cloche", // 42 EGG_BALLAD_BELL
        "Ballade de l’œuf · harpe", // 43 EGG_BALLAD_HARP
        "Ballade de l’œuf · marimba", // 44 EGG_BALLAD_MARIMBA
        "Ballade de l’œuf · triangle", // 45 EGG_BALLAD_TRIANGLE
        "Ballade de l’œuf · orgue", // 46 EGG_BALLAD_ORGAN
        "Ballade du Poisson-Rêve · tous les instruments", // 47 EGG_BALLAD_ALL
        "Maison du fantôme", // 48 GHOST_HOUSE
        "Bonus actif", // 49 ACTIVE_POWER_UP
        "Apprentissage de la Ballade du Poisson-Rêve", // 4A LEARN_BALLAD
        "Poisson-Chat", // 4B CATFISHS_MAW
        "Ouverture de l’Abîme du Poisson", // 4C OPEN_ANGLERS_TUNNEL
        "Marine sur la plage", // 4D MARIN_ON_BEACH
        "Conversation sur la plage", // 4E MARIN_BEACH_TALK
        "Marine · thème inutilisé", // 4F MARIN_UNUSED
        "Mini-boss", // 50 MINIBOSS
        "Château Canulet · reprise", // 51 KANALET_CASTLE_COPY
        "Cave Flagello · reprise", // 52 TAIL_CAVE_COPY
        "Gîte des Rêves · rêve", // 53 DREAM_SHRINE_DREAM
        "Combat de l’aigle · transition", // 54 EAGLE_BOSS_TRANSITION
        "Résurrection du coq", // 55 ROOSTER_REVIVAL
        "Épée de niveau 2", // 56 L2_SWORD
        "Poulailler", // 57 HENHOUSE
        "Temple du Masque", // 58 FACE_SHRINE
        "Poisson-Rêve", // 59 WIND_FISH
        "Roc de la Tortue", // 5A TURTLE_ROCK
        "Tour du Vautour", // 5B EAGLES_TOWER
        "Combat de l’aigle · boucle", // 5C EAGLE_BOSS_LOOP
        "Boss final · introduction", // 5D FINAL_BOSS_INTRO
        "Défaite du boss", // 5E BOSS_DEFEAT
        "Défaite du boss final", // 5F FINAL_BOSS_DEFEAT
        "Sélection du fichier · ZELDA", // 60 FILE_SELECT_ZELDA
        "Donjon des couleurs", // 61 COLOR_DUNGEON
    };
}
