/* GB Flash Player — musique des jeux Game Boy : recherche automatique et lecture (moteur : gbsplay, GPL).
 * Principe : le jeu tourne seul (sans image) dans gbsplay ; on repère l'appel qui démarre sa musique,
 * puis on rejoue le jeu en changeant le numéro de morceau passé à cet appel. Aucune donnée par jeu. */
#ifndef GBFP_MUSIQUE_H
#define GBFP_MUSIQUE_H
#include <stdint.h>
#include <stddef.h>

typedef struct {
	uint16_t target;   /* adresse appelée pour démarrer la musique */
	int occurrence;    /* n-ième appel de cette adresse (0 = premier) */
	int reg;           /* registre portant le numéro : 0=A 1=C 2=E 3=L 4=B 5=D 6=H ; 7 = MUS_REG_JUMP (pas de numéro :
	                      l'appel est détourné vers une entrée d'une table de sauts, numéro = adresse de l'entrée,
	                      orig_value = adresse de la 1re entrée de la table) */
	int orig_value;    /* numéro utilisé par le jeu à l'écran titre */
	int start_frame;   /* image où le jeu lance ce morceau */
	uint16_t update;   /* routine de mise à jour du son appelée à chaque image (0 = inconnue) */
	int irq;           /* 0 = appelée au vblank, 2 = au timer */
	uint32_t joy_off;  /* 0 = aucune touche ; sinon START appuyé de temps en temps jusqu'à cette image (jeu sans musique
	                      avant la partie, ex. Super Mario Land) */
	uint16_t bank_var; /* adresse RAM de la banque de sons (moteurs à plusieurs banques, ex. Pokémon 1re génération) ;
	                      0 = aucune. Avec bank_var, un numéro > 255 vaut (banque << 8) | numéro */
} mus_engine;

typedef struct {
	int value;         /* numéro à passer */
	int jingle;        /* 1 = morceau court (s'arrête seul) */
	int seconds;       /* durée mesurée (plafonnée) */
} mus_track;

/* Avancement : retourne une valeur non nulle pour annuler. */
typedef int (*mus_progress_fn)(void *priv, int step, int total);

/* Recherche le moteur. tmpdir : dossier temporaire inscriptible. Retourne 1 si trouvé, 0 sinon, -1 si annulé. */
int mus_discover(const uint8_t *rom, size_t romsize, const char *tmpdir, mus_engine *out, mus_progress_fn progress, void *priv);
/* Liste les morceaux (jusqu'à max). Retourne leur nombre, -1 si annulé. */
int mus_list_tracks(const uint8_t *rom, size_t romsize, const char *tmpdir, const mus_engine *e,
                    mus_track *out, int max, int classify_seconds, mus_progress_fn progress, void *priv);

/* Moteur Game Freak 1re génération (Pokémon Rouge / Bleu / Jaune) : lit la table des sons de chaque banque
 * (méthode de GB2MID, © turboboy215, GPL v3) et renvoie les musiques : (banque << 8) | numéro. */
int mus_gamefreak1_songs(const uint8_t *rom, size_t romsize, const int *banks, int nbanks, int *values, int max);
/* irq = MUS_IRQ_DRIVER : moteur « pilote » (le jeu ne tourne pas) — occurrence = banque, target = init, update = mise
 * à jour, bank_var = adresse de la demande de son (voir gbs_driver_mode). */
#define MUS_IRQ_DRIVER 5
/* reg = MUS_REG_JUMP : pilote sans numéro de morceau, une entrée « jp » par morceau (ex. pilote d'Alberto José González,
 * Schtroumpfs Nightmare) */
#define MUS_REG_JUMP 7
/* Moteur Make Software (DuckTales 2…) : complète [e] et liste les numéros de morceaux. 0 = pas ce moteur. */
int mus_make_songs(const uint8_t *rom, size_t romsize, mus_engine *e, int *values, int max);
/* Variable RAM de la banque de sons, trouvée dans le code juste avant [target] (0 = pas trouvée). */
/* Aiguillage vblank Game Freak 1re génération (voir musique.c) : longueur, 0 = pas trouvé. */
int mus_gf1_dispatch(const uint8_t *rom, size_t romsize, uint16_t bank_var, uint16_t *start, uint16_t *calls, int maxcalls);
uint16_t mus_find_bank_var(const uint8_t *rom, size_t romsize, uint16_t target);
/* Liste des morceaux à partir de numéros connus (au lieu de les essayer tous). */
int mus_list_values(const uint8_t *rom, size_t romsize, const char *tmpdir, const mus_engine *e, const int *values, int nvalues,
                    mus_track *out, int max, int classify_seconds, mus_progress_fn progress, void *priv);

/* Lecture en continu */
typedef struct mus_player mus_player;
mus_player *mus_player_open(const uint8_t *rom, size_t romsize, const char *tmpdir, const mus_engine *e, int value, long rate);
/* Remplit buf de frames trames stéréo (int16 entrelacé). Retourne le nombre de trames écrites. */
long mus_player_render(mus_player *p, int16_t *buf, long frames);
/* Diagnostic : coupe des canaux (bit 0 = carré 1, 1 = carré 2, 2 = onde, 3 = bruit). */
void mus_player_mute(mus_player *p, int mask);
/* Mesure de la boucle (voir apu_trace.h) : avance de [ms] sans garder le son et copie dans out les salves
 * d'écritures terminées (paires début en µs, empreinte). Retourne le nombre de valeurs, -1 = jeu arrêté.
 * Le lecteur ne sert plus qu'à ça ensuite. */
long mus_player_probe(mus_player *p, long ms, int64_t *out, int max);
void mus_player_close(mus_player *p);
#endif
