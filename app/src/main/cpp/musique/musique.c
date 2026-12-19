/* GB Flash Player — voir musique.h. Licence : GPL v3 (gbsplay : GPL v1 ou ultérieure). */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <math.h>
#include <pthread.h>
#include "gbcpu.h"
#include "libgbs.h"
#include "musique.h"
#include "apu_trace.h"

void gbs_set_call_hook(struct gbs* const gbs, int (*fn)(void *priv, uint16_t target, gbcpu_regs_u *regs), void *priv);

#define FRAME_MS 16
#define MAX_FRAMES 1400            /* ~22 s pour trouver la musique de l'écran titre */
#define RATE_ANALYSE 11025
#define LOUD 300.0
#define ACT_SCALE 400.0   /* activité (somme des volumes 0..60) -> même échelle que LOUD : 1 canal audible suffit */

static uint8_t *reg_ptr(gbcpu_regs_u *r, int reg) {
	switch (reg) {
	case 0: return &r->rn.a; case 1: return &r->rn.c; case 2: return &r->rn.e; case 3: return &r->rn.l;
	case 4: return &r->rn.b; case 5: return &r->rn.d; default: return &r->rn.h;
	}
}

/* Image GBS « ROM entière » : chargée en 0, démarrage au point d'entrée du jeu, vecteurs du jeu conservés. */
static struct gbs *open_game(const uint8_t *rom, size_t romsize, const char *tmpdir) {
	(void)tmpdir;
	uint16_t entry = 0x0150;
	if (romsize > 0x103 && rom[0x100] == 0x00 && rom[0x101] == 0xC3) entry = rom[0x102] | (rom[0x103] << 8);
	else if (romsize > 0x103 && rom[0x100] == 0xC3) entry = rom[0x101] | (rom[0x102] << 8);
	char *buf = malloc(0x70 + romsize);
	if (!buf) return NULL;
	uint8_t *h = (uint8_t *)buf; memset(h, 0, 0x70);
	memcpy(h, "GBS", 3); h[3] = 1; h[4] = 1; h[5] = 1;
	h[6] = 0; h[7] = 0;                       /* load = 0 */
	h[8] = entry & 0xFF; h[9] = entry >> 8;   /* init = point d'entrée du jeu */
	h[10] = entry & 0xFF; h[11] = entry >> 8; /* play : inutilisé (vecteurs du jeu) */
	h[12] = 0xFE; h[13] = 0xFF;               /* pile */
	memcpy(buf + 0x70, rom, romsize);
	/* gbs_keep_game_vectors est lu pendant l'ouverture : verrou pour plusieurs fils */
	static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
	pthread_mutex_lock(&lock);
	gbs_keep_game_vectors = 1;
	struct gbs *g = gbs_open_buffer(buf, 0x70 + romsize);
	gbs_keep_game_vectors = 0;
	pthread_mutex_unlock(&lock);
	return g;
}

/* ---------------------------------------------------------------- découverte */
typedef struct { uint16_t target; int frame; int occ; gbcpu_regs_u regs; } callrec;
typedef struct {
	int frame;
	uint16_t *count;      /* nombre d'appels par adresse */
	callrec *log; int nlog, caplog;
	int *snd;             /* écritures son par image */
	double *loud;         /* niveau sonore (RMS) par image */
	double acc; long cnt;
} disc_ctx;

static int disc_hook(void *priv, uint16_t target, gbcpu_regs_u *regs) {
	disc_ctx *c = priv;
	if (c->count[target] < 0xFFFF) c->count[target]++;
	if (c->count[target] <= 48) {   /* appels assez rares (une fonction « jouer un son » sert aussi aux bruitages) */
		if (c->nlog == c->caplog) { c->caplog = c->caplog ? c->caplog * 2 : 4096; c->log = realloc(c->log, c->caplog * sizeof(callrec)); }
		callrec *r = &c->log[c->nlog++];
		r->target = target; r->frame = c->frame; r->occ = c->count[target] - 1; r->regs = *regs;
	}
	return 0;
}
static void disc_io(struct gbs *g, cycles_t cy, uint32_t addr, uint8_t v, void *priv) {
	disc_ctx *c = priv;
	if (addr >= 0xff10 && addr <= 0xff26 && c->frame < MAX_FRAMES) c->snd[c->frame]++;
}
static void null_sound(struct gbs *g, struct gbs_output_buffer *b, void *p) { b->pos = 0; }
/* découverte : on mesure le niveau sonore de chaque image (les écritures seules ne suffisent pas :
 * certains moteurs écrivent sans arrêt, même en silence) */
static void disc_sound(struct gbs *g, struct gbs_output_buffer *b, void *priv) {
	disc_ctx *c = priv;
	for (long i = 0; i < b->pos; i++) { double l = b->data[2*i], r = b->data[2*i+1]; c->acc += (l*l + r*r) / 2; c->cnt++; }
	b->pos = 0;
}
static long no_next(struct gbs *g, void *p) { return 0; }

static void setup_output(struct gbs *g, struct gbs_output_buffer *ob, int16_t *buf, size_t bytes, long rate,
                         gbs_sound_cb cb, void *priv) {
	ob->data = buf; ob->bytes = bytes; ob->pos = 0;
	gbs_configure_output(g, ob, rate);
	gbs_set_sound_callback(g, cb, priv);
	gbs_set_nextsubsong_cb(g, no_next, NULL);
	gbs_configure(g, 0, 100000, 0, 0, 0);
}

/* ---------------------------------------------------------------- détournement (rejouer avec un autre numéro) */
typedef struct {
	const mus_engine *e; int value; int seen; int fired; int fired_frame; int frame;
	struct gbs *g; int engine; int upd_after; uint16_t skip_target; int skip_from;
	const uint8_t *rom;   /* banque 0 de la ROM (mode « moteur seul » Game Freak : copie de l'aiguillage) */
	int gf1_len; uint16_t gf1_st, gf1_calls[8];   /* aiguillage trouvé (gf1_len : 0 = pas encore cherché, -1 = absent) */
	double acc; long cnt; uint32_t hash; long frames_total; int16_t *out; long outcap, outlen;
	double sec_acc[64]; long sec_cnt[64]; long rate;
	unsigned chmask;      /* canaux déclenchés après le lancement du morceau (bit 0..3) */
	uint8_t fp[128];      /* notes jouées : ensemble des (canal, fréquence) écrits après le lancement */
	int wr_sec[64];       /* écritures dans la puce son, par seconde après le lancement */
} hj_ctx;

static int hj_hook(void *priv, uint16_t target, gbcpu_regs_u *regs) {
	hj_ctx *c = priv;
	/* moteur à plusieurs banques : le jeu continue et change lui-même la banque de sons (ex. Pokémon Bleu passe à
	 * l'écran titre au bout de ~10 s) ; on la remet sur celle du morceau, sinon il joue n'importe quoi. */
	if (c->fired && c->e->bank_var && c->value > 0xFF) {
		uint8_t b = (uint8_t)(c->value >> 8);
		if (gbs_peek(c->g, c->e->bank_var) != b) gbs_poke(c->g, c->e->bank_var, b);
		if (gbs_peek(c->g, c->e->bank_var + 1) != b) gbs_poke(c->g, c->e->bank_var + 1, b);
	}
	/* essai : routine ignorée à partir d'une image (recherche de la mise à jour du son) */
	if (c->skip_target && target == c->skip_target && c->frame >= c->skip_from) return 1;
	/* Game Freak 1re génération (irq 3) : « moteur seul » = copie de l'aiguillage de banques (update = son adresse)
	 * placée en 0x48 ; on y passe quand le jeu appelle une des routines de mise à jour de l'aiguillage. Le jeu ne
	 * tourne plus derrière : plus de ralentissement quand il change d'écran (écran éteint), plus de bruitages. */
	if (c->e->irq == 3 && c->e->update && c->fired && !c->engine && c->rom && target >= 0x4000) {
		if (c->gf1_len == 0) {
			int l = mus_gf1_dispatch(c->rom, 0x4000, c->e->bank_var, &c->gf1_st, c->gf1_calls, 8);
			c->gf1_len = l > 0 && c->gf1_st == c->e->update ? l : -1;
		}
		int len = c->gf1_len;
		int hit = 0; for (int k = 0; k < 8; k++) if (len > 0 && c->gf1_calls[k] == target) hit = 1;
		if (len > 0 && hit && ++c->upd_after >= 2 && len + 1 <= 0x100 - 0x48) {
			uint8_t code[0xB8]; memcpy(code, c->rom + c->gf1_st, len); code[len] = 0xC9;   /* ret */
			if (gbs_rom_patch(c->g, 0x48, code, len + 1)) {
				gbs_engine_mode(c->g, 0x48, 0);
				c->engine = 1;
			}
			return 0;
		}
	}
	/* mode « moteur seul » dès l'image qui suit le lancement du morceau */
	if (c->e->update && c->e->irq != 3 && c->fired && !c->engine && target == c->e->update && ++c->upd_after >= 2) {
		gbs_engine_mode(c->g, target, c->e->irq);
		c->engine = 1;
		return 0;
	}
	if (target != c->e->target) return 0;
	int n = c->seen++;
	if (n < c->e->occurrence) return 0;          /* appels précédents : inchangés */
	if (n == c->e->occurrence) {                 /* l'appel de l'écran titre : on change le numéro */
		int jump = 0;
		if (c->value >= 0 && c->e->reg == MUS_REG_JUMP) jump = 0x10000 | (c->value & 0xFFFF);   /* appel détourné */
		else if (c->value >= 0) {
			*reg_ptr(regs, c->e->reg) = (uint8_t)(c->value & 0xFF);
			/* moteur à plusieurs banques : on choisit aussi la banque de sons (et sa copie de sauvegarde) */
			if (c->e->bank_var && c->value > 0xFF) {
				gbs_poke(c->g, c->e->bank_var, (uint8_t)(c->value >> 8));
				gbs_poke(c->g, c->e->bank_var + 1, (uint8_t)(c->value >> 8));
			}
		}
		c->fired = 1; c->fired_frame = c->frame;
		/* le jeu continue derrière la musique : ses changements d'écran (écran éteint) ne doivent plus couper
		 * l'interruption qui fait avancer la musique (sinon petits ralentissements) */
		if (!c->e->update) gbs_lcd_ignore(c->g);
		return jump;
	}
	return 1;                                    /* appels suivants : ignorés (le morceau continue) */
}
static void hj_sound(struct gbs *g, struct gbs_output_buffer *b, void *priv) {
	hj_ctx *c = priv;
	if (c->fired) {
		for (long i = 0; i < b->pos; i++) {
			double l = b->data[2*i], r = b->data[2*i+1];
			double e = (l*l + r*r) / 2;
			long sec = c->frames_total / c->rate;
			if (sec < 64) { c->sec_acc[sec] += e; c->sec_cnt[sec]++; }
			if ((c->frames_total & 63) == 0) c->hash = c->hash * 31 + (uint16_t)(b->data[2*i] >> 7);
			c->frames_total++;
		}
	}
	b->pos = 0;
}

/* Rejoue le jeu ; mesure le son pendant « seconds » après l'appel. Retourne 0 si l'appel n'a pas eu lieu. */
/* canaux son déclenchés (écriture NRx4 avec le bit 7) */
static void hj_io(struct gbs *g, cycles_t cy, uint32_t addr, uint8_t v, void *priv) {
	hj_ctx *c = priv;
	if (!c->fired) return;
	if (addr >= 0xff10 && addr <= 0xff26) {
		int sec = (c->frame - c->fired_frame) * FRAME_MS / 1000;
		if (sec >= 0 && sec < 64) c->wr_sec[sec]++;
	}
	/* empreinte des notes (insensible aux petits décalages dans le temps) */
	int bank = addr == 0xff13 ? 0 : addr == 0xff18 ? 1 : addr == 0xff1d ? 2 : addr == 0xff22 ? 3 : -1;
	if (bank >= 0) { int bit = bank * 256 + v; c->fp[bit >> 3] |= (uint8_t)(1u << (bit & 7)); }
	if (!(v & 0x80)) return;
	if (addr == 0xff14) c->chmask |= 1; else if (addr == 0xff19) c->chmask |= 2;
	else if (addr == 0xff1e) c->chmask |= 4; else if (addr == 0xff23) c->chmask |= 8;
}
static int last_chmask;   /* canaux du dernier morceau mesuré (fil de la recherche) */
static int last_wr[64];   /* écritures son par seconde du dernier morceau mesuré */
static uint8_t last_fp[128];
static int fp_count(const uint8_t *a) { int n = 0; for (int i = 0; i < 128; i++) n += __builtin_popcount(a[i]); return n; }
/* ressemblance (0..1) : notes communes / toutes les notes */
static double fp_jacc(const uint8_t *a, const uint8_t *b) {
	int i_ = 0, u = 0; for (int i = 0; i < 128; i++) { i_ += __builtin_popcount(a[i] & b[i]); u += __builtin_popcount(a[i] | b[i]); }
	return u ? (double)i_ / u : 1.0;
}
/* ressemblance en permettant d'échanger les canaux : certains pilotes, avec un numéro hors de leur table, rejouent
 * un morceau décalé d'un canal (ex. Final Fantasy Legend : 86 = 1, la partie du canal 2 passe au canal 3) */
static double fp_jacc_perm(const uint8_t *a, const uint8_t *b) {
	static const uint8_t P[24][4] = {
		{0,1,2,3},{0,1,3,2},{0,2,1,3},{0,2,3,1},{0,3,1,2},{0,3,2,1},{1,0,2,3},{1,0,3,2},{1,2,0,3},{1,2,3,0},
		{1,3,0,2},{1,3,2,0},{2,0,1,3},{2,0,3,1},{2,1,0,3},{2,1,3,0},{2,3,0,1},{2,3,1,0},{3,0,1,2},{3,0,2,1},
		{3,1,0,2},{3,1,2,0},{3,2,0,1},{3,2,1,0}};
	double best = 0; uint8_t t[128];
	for (int k = 0; k < 24; k++) {
		for (int c = 0; c < 4; c++) memcpy(t + 32 * P[k][c], b + 32 * c, 32);
		double j = fp_jacc(a, t); if (j > best) best = j;
	}
	return best;
}
/* morceau recomposé : chaque canal joue la partie d'un canal d'un morceau déjà trouvé (pointeurs de canaux lus
 * de travers, ex. Final Fantasy Legend 44 = canal 2 du 1 + canal 3 d'un autre). Canal comparé seul (jaccard). */
static double bank_jacc(const uint8_t *a, const uint8_t *b) {
	int i_ = 0, u = 0; for (int i = 0; i < 32; i++) { i_ += __builtin_popcount(a[i] & b[i]); u += __builtin_popcount(a[i] | b[i]); }
	return u ? (double)i_ / u : 1.0;
}
static int bank_count(const uint8_t *a) { int n = 0; for (int i = 0; i < 32; i++) n += __builtin_popcount(a[i]); return n; }
static int fp_recomposed(const uint8_t *a, uint8_t (*prev)[128], int n) {
	int big = 0, used = 0;
	static uint8_t cover[256];   /* canaux de a retrouvés dans le morceau i (bits) */
	for (int i = 0; i < n; i++) cover[i] = 0;
	for (int c = 0; c < 4; c++) {
		const uint8_t *ab = a + 32 * c;
		int k = bank_count(ab);
		if (k < 3) continue;                       /* canal (presque) vide : rien à comparer */
		used |= 1 << c;
		int hit = 0;
		for (int i = 0; i < n; i++) for (int d = 0; d < 4; d++)
			if (bank_jacc(ab, prev[i] + 32 * d) > 0.8) { cover[i] |= (uint8_t)(1 << c); hit = 1; }
		if (!hit) return 0;
		if (k >= 5) big++;
	}
	/* tous les canaux viennent d'un seul morceau : variante d'un thème (vrai morceau à part), pas un mélange */
	for (int i = 0; i < n; i++) if (cover[i] == used) return 0;
	return big >= 2;
}
/* part des notes de a qu'on retrouve dans b */
static double fp_in(const uint8_t *a, const uint8_t *b) {
	int i_ = 0, n = 0; for (int i = 0; i < 128; i++) { i_ += __builtin_popcount(a[i] & b[i]); n += __builtin_popcount(a[i]); }
	return n ? (double)i_ / n : 1.0;
}

/* Séance d'essais : le jeu tourne UNE fois jusque juste avant l'appel qui lance la musique, on garde un instantané,
 * puis chaque essai repart de cet instantané (beaucoup plus rapide que de refaire tout le démarrage du jeu). */
typedef struct {
	struct gbs *g; void *snap; int snap_frame; int seen0; const mus_engine *e;
	struct gbs_output_buffer ob; int16_t buf[4096];
	const uint8_t *rom;
} hj_session;
typedef struct { uint16_t target; int seen; } pre_ctx;
static int pre_hook(void *priv, uint16_t target, gbcpu_regs_u *regs) {
	pre_ctx *p = priv; if (target == p->target) p->seen++; return 0;
}
static void hj_session_close(hj_session *s) {
	if (s->snap) gbs_snapshot_free(s->snap);
	if (s->g) gbs_close(s->g);
	free(s);
}
static hj_session *hj_session_open(const uint8_t *rom, size_t romsize, const char *tmpdir, const mus_engine *e) {
	hj_session *s = calloc(1, sizeof *s);
	if (!s) return NULL;
	s->e = e; s->rom = rom;
	s->g = open_game(rom, romsize, tmpdir);
	if (!s->g) { free(s); return NULL; }
	s->ob.data = s->buf; s->ob.bytes = sizeof s->buf; s->ob.pos = 0;
	gbs_configure_output(s->g, &s->ob, RATE_ANALYSE);
	gbs_set_sound_callback(s->g, null_sound, NULL);
	gbs_set_nextsubsong_cb(s->g, no_next, NULL);
	gbs_configure(s->g, 0, 100000, 0, 0, 0);
	gbs_set_analysis(s->g, 1);   /* recherche : pas de fabrication du son (bien plus rapide) */
	pre_ctx p = { e->target, 0 };
	gbs_set_call_hook(s->g, pre_hook, &p);
	gbs_init(s->g, 0); gbs_boot_regs(s->g); gbs_set_joy_off(s->g, e->joy_off);
	int stop = e->start_frame - 2;
	int f = 0;
	for (; f < stop; f++) if (!gbs_step(s->g, FRAME_MS)) { hj_session_close(s); return NULL; }
	/* l'appel visé ne doit pas avoir déjà eu lieu */
	if (p.seen > e->occurrence) { hj_session_close(s); return NULL; }
	gbs_set_call_hook(s->g, NULL, NULL);
	s->snap = gbs_snapshot(s->g);
	if (!s->snap) { hj_session_close(s); return NULL; }
	s->snap_frame = f; s->seen0 = p.seen;
	return s;
}
static int hj_session_measure(hj_session *s, int value, int seconds, double *sec_rms, uint32_t *hash) {
	const mus_engine *e = s->e;
	gbs_restore(s->g, s->snap);
	hj_ctx c; memset(&c, 0, sizeof c); c.e = e; c.value = value; c.rate = RATE_ANALYSE; c.g = s->g; c.seen = s->seen0; c.rom = s->rom;
	s->ob.pos = 0;
	gbs_set_sound_callback(s->g, hj_sound, &c);
	gbs_set_call_hook(s->g, hj_hook, &c);
	gbs_set_io_callback(s->g, hj_io, &c);
	int limit = e->start_frame + 120 + seconds * 1000 / FRAME_MS;
	int want = seconds * 1000 / FRAME_MS;
	for (c.frame = s->snap_frame; c.frame < limit; c.frame++) {
		if (!gbs_step(s->g, FRAME_MS)) break;
		if (c.fired) {
			/* niveau d'activité des canaux (le son n'est pas fabriqué pendant la recherche) */
			int el = c.frame - c.fired_frame;
			int sec = el * FRAME_MS / 1000;
			if (sec < 64) { c.sec_acc[sec] += (double)gbs_activity(s->g) * ACT_SCALE; c.sec_cnt[sec]++; }
			if (el >= want) break;
		}
		if (!c.fired && c.frame > e->start_frame + 120) break;
	}
	gbs_set_call_hook(s->g, NULL, NULL);
	gbs_set_io_callback(s->g, NULL, NULL);
	gbs_set_sound_callback(s->g, null_sound, NULL);
	if (!c.fired) return 0;
	for (int k = 0; k < seconds && k < 64; k++) sec_rms[k] = c.sec_cnt[k] ? c.sec_acc[k] / c.sec_cnt[k] : 0;
	*hash = c.hash;
	last_chmask = c.chmask;
	memcpy(last_wr, c.wr_sec, sizeof last_wr);
	memcpy(last_fp, c.fp, sizeof last_fp);
	return 1;
}

/* Essai isolé (sans instantané) : rejoue tout le jeu. Sert quand on ne fait qu'un ou deux essais. */
static int hijack_measure(const uint8_t *rom, size_t romsize, const char *tmpdir, const mus_engine *e,
                          int value, int seconds, double *sec_rms, uint32_t *hash) {
	hj_session *s = hj_session_open(rom, romsize, tmpdir, e);
	if (!s) return 0;
	int r = hj_session_measure(s, value, seconds, sec_rms, hash);
	hj_session_close(s);
	return r;
}

static int sounding(const double *rms, int n) { int k = 0; for (int i = 0; i < n; i++) if (rms[i] > LOUD) k++; return k; }

/* ---------------------------------------------------------------- routine de mise à jour du son */
typedef struct { int frame; int from, to; uint16_t *count; uint16_t skip; int snd; int *order; int seq; uint32_t joy_off; } upd_ctx;
static int upd_hook(void *priv, uint16_t target, gbcpu_regs_u *regs) {
	upd_ctx *u = priv;
	if (u->frame >= u->from && u->frame < u->to && u->count[target] < 0xFFFF) u->count[target]++;
	if (u->order && u->frame == u->from + 5 && u->order[target] < 0) u->order[target] = u->seq++;   /* ordre du 1er appel dans une image */
	return u->skip && target == u->skip && u->frame >= u->from;
}
static void upd_io(struct gbs *g, cycles_t cy, uint32_t addr, uint8_t v, void *priv) {
	upd_ctx *u = priv;
	if (addr >= 0xff10 && addr <= 0xff26 && u->frame >= u->from + 30 && u->frame < u->to) u->snd++;
}
static int upd_run(const uint8_t *rom, size_t romsize, const char *tmpdir, upd_ctx *u) {
	struct gbs *g = open_game(rom, romsize, tmpdir);
	if (!g) return 0;
	int16_t buf[4096]; struct gbs_output_buffer ob;
	setup_output(g, &ob, buf, sizeof buf, RATE_ANALYSE, null_sound, NULL);
	gbs_set_call_hook(g, upd_hook, u);
	gbs_set_io_callback(g, upd_io, u);
	gbs_set_analysis(g, 1);
	gbs_init(g, 0); gbs_boot_regs(g); gbs_set_joy_off(g, u->joy_off);
	for (u->frame = 0; u->frame < u->to; u->frame++) if (!gbs_step(g, FRAME_MS)) break;
	gbs_close(g);
	return 1;
}
/* La routine appelée ~1 fois par image (ou plus, au timer) qui, si on l'ignore, coupe toutes les écritures son. */
static void find_update(const uint8_t *rom, size_t romsize, const char *tmpdir, mus_engine *e) {
	const int span = 120;
	upd_ctx u; memset(&u, 0, sizeof u);
	u.from = e->start_frame + 10; u.to = u.from + span; u.joy_off = e->joy_off;
	u.count = calloc(65536, sizeof(uint16_t));
	int *order = malloc(65536 * sizeof(int)); for (int t = 0; t < 65536; t++) order[t] = -1;
	u.order = order;
	if (!upd_run(rom, romsize, tmpdir, &u)) { free(u.count); free(order); return; }
	int base = u.snd; uint16_t *first_count = u.count;
	uint16_t *cnt = first_count;   /* comptes de la 1re passe (libérés en fin de fonction) */
	/* candidats : de ~1 à ~8 appels par image ; banque fixe d'abord, puis le plus proche de 1 par image */
	int cand[64], nc = 0, killers[64], nk = 0;
	for (int pass = 0; pass < 2 && nc < 64; pass++)
		for (int per = 0; per < 8 && nc < 64; per++)
			for (int t = 0; t < 65536 && nc < 64; t++) {
				if ((t < 0x4000) != (pass == 0)) continue;
				int n = cnt[t];
				if (n < span * 9 / 10 || n > span * 8 + span / 10) continue;
				int p = (n + span / 2) / span;   /* appels par image, arrondi */
				if (p - 1 != per) continue;
				cand[nc++] = t;
			}
	for (int i = 0; i < nc; i++) {
		memset(&u, 0, sizeof u);
		u.from = e->start_frame + 10; u.to = u.from + span; u.joy_off = e->joy_off; u.count = calloc(65536, sizeof(uint16_t)); u.skip = cand[i];
		upd_run(rom, romsize, tmpdir, &u);
		free(u.count);
		/* plus (presque) aucune écriture son : elle fait partie de la chaîne qui mène au moteur */
		if (getenv("GBFP_DEBUG")) fprintf(stderr, "maj? %04X (%d/img) son %d/%d\n", cand[i], cnt[cand[i]] / span, u.snd, base);
		if (u.snd * 10 <= base * 3) killers[nk++] = cand[i];   /* au moins 70 % des écritures son disparaissent */
	}
	/* de la plus intérieure (appelée en dernier dans l'image) à la plus extérieure : la première qui,
	 * appelée seule à chaque interruption, fait encore jouer la musique (un simple changement de banque échoue) */
	for (int a = 0; a < nk; a++) for (int b = a + 1; b < nk; b++)
		if (order[killers[b]] > order[killers[a]]) { int t = killers[a]; killers[a] = killers[b]; killers[b] = t; }
	for (int i = 0; i < nk; i++) {
		mus_engine t = *e; t.update = killers[i];
		t.irq = (cnt[killers[i]] + span / 2) / span > 1 ? 2 : 0;
		double rms[64]; uint32_t h;
		/* le pilote doit continuer d'écrire dans la puce son : une note figée (routine qui n'appelle pas le
		 * pilote, ex. Final Fantasy Legend 0x0722) « sonne » encore mais n'est pas de la musique */
		if (hijack_measure(rom, romsize, tmpdir, &t, -1, 8, rms, &h) && sounding(rms, 8) >= 6) {
			int live = 0; for (int k = 1; k < 8; k++) if (last_wr[k] > 0) live++;
			if (live >= 6) { *e = t; break; }
		}
	}
	free(order); free(cnt);
}

/* ---------------------------------------------------------------- tables de sauts (un « jp » par morceau) */
/* Suites d'au moins 10 « jp nnnn » dans une banque (vers 0x4000-0x7FFF, ou 0x0000-0x7FFF en banque 0) : adresse
 * (vue du processeur) de la 1re entrée et nombre d'entrées. Certains pilotes n'ont pas de numéro de morceau : chaque
 * morceau a sa propre routine de lancement, rangée dans une telle table (Schtroumpfs Nightmare : banque 2, 0x404A,
 * 8 fonctions du pilote puis les morceaux ; d'après GB2MID, © turboboy215, GPL v3). */
static int jp_tables(const uint8_t *rom, size_t romsize, uint16_t *addr, int *len, int max) {
	int n = 0;
	for (size_t b = 0; (b + 1) * 0x4000 <= romsize; b++) {
		const uint8_t *p = rom + b * 0x4000;
		for (int off = 0; off + 30 <= 0x4000; off++) {
			int k = 0;
			while (off + 3 * k + 2 < 0x4000 && p[off + 3 * k] == 0xC3 &&
			       (b == 0 ? p[off + 3 * k + 2] < 0x80 : (p[off + 3 * k + 2] >= 0x40 && p[off + 3 * k + 2] < 0x80))) k++;
			if (k < 10) continue;
			uint16_t a = (uint16_t)((b ? 0x4000 : 0) + off);
			int j; for (j = 0; j < n; j++) if (addr[j] == a) { if (k > len[j]) len[j] = k; break; }
			if (j == n && n < max) { addr[n] = a; len[n] = k; n++; }
			off += 3 * k - 1;
		}
	}
	return n;
}
static int jp_table_len(const uint8_t *rom, size_t romsize, uint16_t start) {
	uint16_t a[64]; int l[64]; int n = jp_tables(rom, romsize, a, l, 64);
	for (int i = 0; i < n; i++) if (a[i] == start) return l[i] > 128 ? 128 : l[i];
	return 0;
}

/* Nombre de musiques différentes (dont celle du jeu) avec les 24 numéros avant et après celui de l'écran titre. */
static int reg_distinct(const uint8_t *rom, size_t romsize, const char *tmpdir, const mus_engine *e) {
	hj_session *ses = hj_session_open(rom, romsize, tmpdir, e);
	if (!ses) return 0;
	uint8_t seen[32][128]; int nseen = 0; double rms[8]; uint32_t h;
	if (hj_session_measure(ses, -1, 6, rms, &h)) memcpy(seen[nseen++], last_fp, 128);
	for (int d = -24; d <= 24 && nseen < 32; d++) {
		if (d == 0) continue;
		if (!hj_session_measure(ses, (e->orig_value + d) & 0xFF, 6, rms, &h)) continue;
		int dup = fp_count(last_fp) < 3; for (int j = 0; j < nseen && !dup; j++) if (fp_jacc(seen[j], last_fp) > 0.6) dup = 1;
		if (!dup && sounding(rms, 6) >= 4) memcpy(seen[nseen++], last_fp, 128);
	}
	hj_session_close(ses);
	if (getenv("GBFP_DEBUG")) fprintf(stderr, "registre %d : %d musiques différentes à ±24 numéros\n", e->reg, nseen);
	return nseen;
}

static int discover_pass(const uint8_t *rom, size_t romsize, const char *tmpdir, mus_engine *out, mus_progress_fn progress, void *priv, int joy, int jmode) {
	struct gbs *g = open_game(rom, romsize, tmpdir);
	if (!g) return 0;
	disc_ctx c; memset(&c, 0, sizeof c);
	c.count = calloc(65536, sizeof(uint16_t)); c.snd = calloc(MAX_FRAMES, sizeof(int));
	c.loud = calloc(MAX_FRAMES, sizeof(double));
	int16_t buf[512]; struct gbs_output_buffer ob;
	setup_output(g, &ob, buf, sizeof buf, RATE_ANALYSE, disc_sound, &c);
	gbs_set_call_hook(g, disc_hook, &c);
	gbs_set_io_callback(g, disc_io, &c);
	gbs_set_analysis(g, 1);
	gbs_init(g, 0); gbs_boot_regs(g);
	/* 2e passe : START appuyé de temps en temps (jeux sans musique avant la partie), jusqu'à ce que de la
	 * musique dure ; on note l'image où on arrête d'appuyer (le lecteur refera exactement la même chose) */
	uint32_t joy_off = 0; int loud_run = 0;
	if (joy) gbs_set_joy_off(g, 0xFFFFFFFFu);
	for (c.frame = 0; c.frame < MAX_FRAMES; c.frame++) {
		if (!gbs_step(g, FRAME_MS)) break;
		c.loud[c.frame] = (double)gbs_activity(g) * ACT_SCALE;
		if (joy && !joy_off) {
			loud_run = c.loud[c.frame] > LOUD ? loud_run + 1 : 0;
			if (loud_run >= 3) { joy_off = gbs_vbl_count(g) + 1; gbs_set_joy_off(g, joy_off); }
		}
	}
	if (joy && !joy_off) { gbs_close(g); free(c.count); free(c.snd); free(c.log); free(c.loud); return 0; }
	gbs_close(g);

	/* Débuts possibles de la musique : une image où le son démarre (ou repart) et reste audible au moins
	 * 4 secondes sur 5. On essaie les débuts dans l'ordre (ex. Pokémon : logo Game Freak, puis l'intro). */
	int found = 0;
	int t0 = -1, tries = 0;
	for (int start = 0; !found && tries < 6; tries++) {
		t0 = -1;
		for (int f = start; f + 300 < MAX_FRAMES && t0 < 0; f++) {
			if (c.loud[f] < LOUD) continue;
			int quiet_before = f < 8; for (int i = 1; i <= 8 && f - i >= 0; i++) if (c.loud[f - i] < LOUD) quiet_before = 1;
			if (!quiet_before && f != start) continue;
			int secs = 0;
			for (int w = 0; w < 5; w++) { double m = 0; for (int i = 0; i < 60; i++) m += c.loud[f + w*60 + i]; if (m / 60 > LOUD) secs++; }
			if (secs >= 4) t0 = f;
		}
		if (t0 < 0) break;
		start = t0 + 30;
	if (getenv("GBFP_DEBUG")) {
		fprintf(stderr, "écritures son par seconde :");
		for (int f = 0; f + 60 <= MAX_FRAMES; f += 60) { int k = 0; for (int i = 0; i < 60; i++) k += c.snd[f + i]; fprintf(stderr, " %d", k); }
		fprintf(stderr, "\n");
		fprintf(stderr, "t0=%d nlog=%d\n", t0, c.nlog);
		for (int i = 0; i < c.nlog; i++) if (c.log[i].frame >= t0 - (getenv("GBFP_WIN") ? atoi(getenv("GBFP_WIN")) : 40) && c.log[i].frame <= t0 + 2)
			fprintf(stderr, "  appel %04X image %d n°%d total %d A=%02X BC=%02X%02X\n", c.log[i].target, c.log[i].frame, c.log[i].occ, c.count[c.log[i].target], c.log[i].regs.rn.a, c.log[i].regs.rn.b, c.log[i].regs.rn.c);
	}
	if (t0 >= 0) {
		/* candidats : appels rares juste avant le début de la musique, du plus proche au plus lointain */
		/* ordre : routines de la banque fixe d'abord (les jeux y mettent l'entrée du moteur son),
		 * puis image la plus proche du début, puis l'appel le plus extérieur (le premier dans l'image) */
		int *cand = malloc(sizeof(int) * (c.nlog + 1)); int nc = 0;
		for (int pass = 0; pass < 2; pass++)
			for (int fr = t0 + 2; fr >= t0 - 40; fr--)
				for (int i = 0; i < c.nlog; i++) {
					callrec *r = &c.log[i];
					if (r->frame != fr || c.count[r->target] > 48) continue;
					if ((r->target < 0x4000) != (pass == 0)) continue;
					int dup = 0; for (int j = 0; j < nc; j++) if (c.log[cand[j]].target == r->target && c.log[cand[j]].occ == r->occ) dup = 1;
					if (!dup) cand[nc++] = i;
				}
		for (int ci = 0; ci < nc && !found && !jmode; ci++) {
			if (progress && progress(priv, ci, nc)) { found = -1; break; }   /* annulé */
			callrec *r = &c.log[cand[ci]];
			mus_engine e = { r->target, r->occ, 0, 0, r->frame, 0, 0 };
			e.joy_off = joy_off;
			double base[8], alt[8]; uint32_t hb, ha;
			hj_session *ses = hj_session_open(rom, romsize, tmpdir, &e);
			if (!ses) continue;
			if (!hj_session_measure(ses, -1, 6, base, &hb)) { hj_session_close(ses); continue; }
			uint8_t base_fp[128]; memcpy(base_fp, last_fp, 128);
			if (getenv("GBFP_DEBUG")) fprintf(stderr, "cand %04X n°%d image %d : son %d/6\n", r->target, r->occ, r->frame, sounding(base, 6));
			if (sounding(base, 6) < 4) { hj_session_close(ses); continue; }   /* l'original doit faire de la musique */
			static const int order[7] = {0, 1, 2, 3, 4, 5, 6};
			for (int k = 0; k < 7 && !found; k++) {
				e.reg = order[k];
				int orig = *reg_ptr(&r->regs, e.reg);
				/* d'autres numéros doivent donner d'AUTRES musiques qui durent, différentes entre elles */
				static const int deltas[6] = {1, 2, 3, 5, 6, -3};
				uint8_t seen[7][128]; int nseen = 0; memcpy(seen[nseen++], base_fp, 128);
				int ok = 0, tried = 0;
				for (int d = 0; d < 6 && ok < 2; d++) {
					if (!hj_session_measure(ses, (orig + deltas[d]) & 0xFF, 6, alt, &ha)) break;
					tried++;
					/* une AUTRE musique : des notes nettement différentes de toutes celles déjà entendues */
					int dup = fp_count(last_fp) < 3; for (int j = 0; j < nseen && !dup; j++) if (fp_jacc(seen[j], last_fp) > 0.6) dup = 1;
					if (!dup && sounding(alt, 6) >= 4) { ok++; memcpy(seen[nseen++], last_fp, 128); }
					/* rejet rapide : changer ce registre ne change pas les notes -> ce n'est pas le numéro du morceau */
					if (tried == 1 && ok == 0 && fp_jacc(base_fp, last_fp) > 0.6) break;
					if (tried == 3 && ok == 0) break;
				}
				if (getenv("GBFP_DEBUG")) fprintf(stderr, "   reg %d (val %02X) : %d autres musiques / %d essais\n", e.reg, orig, ok, tried);
				if (ok >= 2) { e.orig_value = orig; find_update(rom, romsize, tmpdir, &e); *out = e; found = 1; }
			}
			hj_session_close(ses);
		}
		/* pilote à table de sauts (passe jmode, voir mus_discover) : on détourne l'appel vers les entrées de la table ;
		 * il faut au moins 4 AUTRES musiques */
		uint16_t jt[16]; int jl[16]; int njt = jmode ? jp_tables(rom, romsize, jt, jl, 16) : 0;
		int jfound = 0;
		for (int ci = 0; ci < nc && !jfound && njt > 0; ci++) {
			if (progress && progress(priv, ci, nc)) { found = -1; break; }   /* annulé */
			callrec *r = &c.log[cand[ci]];
			mus_engine e = { r->target, r->occ, MUS_REG_JUMP, 0, r->frame, 0, 0 };
			e.joy_off = joy_off;
			double base[8], alt[8]; uint32_t hb, ha;
			hj_session *ses = hj_session_open(rom, romsize, tmpdir, &e);
			if (!ses) continue;
			if (!hj_session_measure(ses, -1, 6, base, &hb) || sounding(base, 6) < 4) { hj_session_close(ses); continue; }
			uint8_t seen[8][128]; int nseen = 0; memcpy(seen[nseen++], last_fp, 128);
			for (int t = 0; t < njt && !jfound; t++) {
				int ok = 0; nseen = 1;
				for (int k = 0; k < jl[t] && k < 16 && ok < 4; k++) {
					if (!hj_session_measure(ses, jt[t] + 3 * k, 6, alt, &ha)) continue;
					int dup = fp_count(last_fp) < 3; for (int j = 0; j < nseen && !dup; j++) if (fp_jacc(seen[j], last_fp) > 0.6) dup = 1;
					if (!dup && sounding(alt, 6) >= 4 && nseen < 8) { ok++; memcpy(seen[nseen++], last_fp, 128); }
				}
				if (getenv("GBFP_DEBUG")) fprintf(stderr, "cand %04X n°%d image %d, table %04X (%d) : %d autres musiques\n", r->target, r->occ, r->frame, jt[t], jl[t], ok);
				if (ok >= 4) { e.orig_value = jt[t]; find_update(rom, romsize, tmpdir, &e); *out = e; found = 1; jfound = 1; }
			}
			hj_session_close(ses);
		}
		free(cand);
	}
	}
	free(c.count); free(c.snd); free(c.log); free(c.loud);
	return found;
}

int mus_discover(const uint8_t *rom, size_t romsize, const char *tmpdir, mus_engine *out, mus_progress_fn progress, void *priv) {
	int r = discover_pass(rom, romsize, tmpdir, out, progress, priv, 0, 0);
	if (r == 0) r = discover_pass(rom, romsize, tmpdir, out, progress, priv, 1, 0);
	/* Rien, ou presque (moins de 4 autres musiques à ±24 numéros : Schtroumpfs Nightmare, 3 variantes trouvées par
	 * hasard dans H) : pilote sans numéro de morceau ? On essaie les tables de sauts. Astérix & Obélix, même pilote
	 * mais avec un numéro de morceau, garde sa liste. */
	if (r >= 0) {
		uint16_t jt[16]; int jl[16];
		if (jp_tables(rom, romsize, jt, jl, 16) > 0 && (r == 0 || reg_distinct(rom, romsize, tmpdir, out) < 5)) {
			mus_engine j;
			int rj = discover_pass(rom, romsize, tmpdir, &j, progress, priv, 0, 1);
			if (rj == 0) rj = discover_pass(rom, romsize, tmpdir, &j, progress, priv, 1, 1);
			if (rj < 0) return rj;
			if (rj > 0) { *out = j; r = 1; }
		}
	}
	return r;
}

int mus_list_tracks(const uint8_t *rom, size_t romsize, const char *tmpdir, const mus_engine *e,
                    mus_track *out, int max, int classify_seconds, mus_progress_fn progress, void *priv) {
	/* Une seule mesure par numéro (classify_seconds, 16 s conseillé) : sert à la fois à savoir si le numéro joue
	 * un morceau (son dans les 6 premières secondes), à repérer les doublons et à classer les jingles
	 * (morceau qui s'arrête seul en 12 s au plus). On s'arrête après 3 numéros de suite sans nouveau morceau :
	 * au-delà de la liste du jeu, les numéros ne jouent plus rien ou n'importe quoi. */
	static uint8_t fps[256][128]; int n = 0; int misses = 0;
	static int wmed[256], nnotes[256];   /* écritures son par seconde (médiane, s. 1 à 7) et notes de chaque morceau gardé */
	static uint8_t vfp[256][128]; int chans[256]; for (int i = 0; i < 256; i++) chans[i] = 0;
	if (classify_seconds < 8) classify_seconds = 8;
	if (classify_seconds > 60) classify_seconds = 60;
	/* numéros essayés : 0 à 255, ou les entrées de la table de sauts (MUS_REG_JUMP) */
	int nvals = 256, jbase = 0;
	if (e->reg == MUS_REG_JUMP) { jbase = e->orig_value; nvals = jp_table_len(rom, romsize, (uint16_t)jbase); }
	hj_session *ses = hj_session_open(rom, romsize, tmpdir, e);
	if (!ses) return 0;
	for (int v = 0; v < nvals && n < max; v++) {
		if (progress && progress(priv, v, nvals)) { hj_session_close(ses); return -1; }   /* annulé */
		double rms[64]; uint32_t h;
		int val = e->reg == MUS_REG_JUMP ? jbase + 3 * v : v;
		int ok = hj_session_measure(ses, val, classify_seconds, rms, &h);
		int dup = 0, dup_of = -1;
		if (ok) { memcpy(vfp[v], last_fp, 128); for (int i = 0; i < n; i++) if (fp_jacc_perm(fps[i], last_fp) > 0.85) { dup = 1; dup_of = out[i].value; }
		          if (!dup && fp_recomposed(last_fp, fps, n)) dup = 2; }
		int nch = 0; for (int b = 0; b < 4; b++) if (last_chmask & (1u << b)) nch++;
		/* morceau partiel : un seul canal, juste après une musique à plusieurs canaux (certains moteurs, comme
		 * Pokémon 1re génération, numérotent chaque canal d'une musique : n, n+1, n+2) */
		int partial = ok && nch == 1 && ((v >= 1 && chans[v - 1] >= 2 && fp_in(last_fp, vfp[v - 1]) > 0.8) ||
		                                 (v >= 2 && chans[v - 2] >= 2 && fp_in(last_fp, vfp[v - 2]) > 0.8));
		if (ok) chans[v] = nch;
		if (getenv("GBFP_DEBUG")) fprintf(stderr, "v=%02X ok=%d son=%d dup=%d canaux=%d partiel=%d notes=%d de=%d ecr=%d,%d,%d,%d,%d,%d,%d,%d\n", val, ok, ok ? sounding(rms, 6) : -1, dup, nch, partial, ok ? fp_count(last_fp) : -1, dup_of, last_wr[0], last_wr[1], last_wr[2], last_wr[3], last_wr[4], last_wr[5], last_wr[6], last_wr[7]);
		/* son figé : ça sonne mais le pilote n'écrit plus rien dans la puce son (pilote planté, numéro hors de sa
		 * table : une note reste tenue). Ce n'est pas une musique (ex. Schtroumpfs Nightmare 35 et 43). */
		int frozen = ok && sounding(rms, 6) >= 4 && last_wr[2] + last_wr[3] + last_wr[4] + last_wr[5] == 0;
		if (!ok || sounding(rms, 6) == 0 || dup || partial || frozen) {
			/* fin de la liste : 4 numéros de suite sans nouveau morceau, une fois passé le numéro de l'écran titre */
			if (n > 0 && e->reg != MUS_REG_JUMP && v > e->orig_value && ++misses >= 4) break;
			continue;
		}
		misses = 0;
		memcpy(fps[n], last_fp, 128);
		int last = 0; for (int s = 0; s < classify_seconds; s++) if (rms[s] > LOUD) last = s + 1;
		out[n].value = val;
		out[n].seconds = last;
		/* le pilote cesse d'écrire dans la puce son avant 12 s et ne reprend plus : c'est un jingle ou un bruitage,
		 * même si une note reste tenue ensuite (ex. Schtroumpfs Nightmare, entrée 0x4056 : 5 s puis note figée) */
		int wend = 0; for (int s = 0; s < classify_seconds && s < 64; s++) if (last_wr[s] > 0) wend = s + 1;
		if (wend < last) last = wend;
		out[n].jingle = last <= 12 && last < classify_seconds - 1;
		{ int w[7]; for (int s = 0; s < 7; s++) w[s] = last_wr[s + 1];
		  for (int a = 0; a < 7; a++) for (int b = a + 1; b < 7; b++) if (w[b] < w[a]) { int t = w[a]; w[a] = w[b]; w[b] = t; }
		  wmed[n] = w[3]; nnotes[n] = fp_count(last_fp); }
		n++;
	}
	hj_session_close(ses);
	/* après la dernière vraie musique, les sons d'une seconde au plus sont des bruitages (ex. Mario Land DX) */
	int lastMusic = -1; for (int i = 0; i < n; i++) if (!out[i].jingle) lastMusic = i;
	int k = lastMusic + 1;
	for (int i = lastMusic + 1; i < n; i++) if (out[i].seconds > 1) { wmed[k] = wmed[i]; nnotes[k] = nnotes[i]; out[k++] = out[i]; }
	/* données lues comme des morceaux (numéros hors de la table) : très peu de notes, et le pilote écrit 5 fois moins
	 * que pour les vraies musiques du jeu (il ne fait que relancer des notes muettes). Ex. Final Fantasy Legend 18–42 :
	 * ~20 écritures/s et moins de 20 notes, contre 75 à 300/s pour ses musiques. Comparaison au jeu lui-même (9e décile). */
	int nm = 0, ws[256]; for (int i = 0; i < k; i++) if (!out[i].jingle) ws[nm++] = wmed[i];
	if (nm >= 5) {
		for (int a = 0; a < nm; a++) for (int b = a + 1; b < nm; b++) if (ws[b] < ws[a]) { int t = ws[a]; ws[a] = ws[b]; ws[b] = t; }
		int p90 = ws[nm * 9 / 10];
		/* fin de la table : deux numéros pauvres de suite après celui de l'écran titre, la table du jeu est finie et
		 * tout ce qui suit est lu dans d'autres données (ex. Final Fantasy Legend 21 et 24 après 19 et 20 ; GB2MID
		 * y compte 17 musiques, nos numéros 1 à 17) */
		int j = 0, run = 0, cut = 0;
		for (int i = 0; i < k && !cut; i++) {
			int poor = !out[i].jingle && nnotes[i] < 20 && wmed[i] * 5 < p90;
			if (getenv("GBFP_DEBUG") && poor) fprintf(stderr, "pauvre : %d (notes %d, %d écr/s, 9e décile %d)\n", out[i].value, nnotes[i], wmed[i], p90);
			run = poor && out[i].value > e->orig_value ? run + 1 : 0;
			if (run >= 2) { cut = 1; if (getenv("GBFP_DEBUG")) fprintf(stderr, "fin de table après %d\n", out[i].value); }
			if (!poor) out[j++] = out[i];
		}
		k = j;
	}
	return k;
}

/* ---------------------------------------------------------------- Game Freak 1re génération */
int mus_gamefreak1_songs(const uint8_t *rom, size_t romsize, const int *banks, int nbanks, int *values, int max) {
	int n = 0;
	/* banques inconnues (jeu absent de la base : version modifiée, colorisée…) : toutes les banques qui
	 * commencent par FF FF FF (début de table des sons) */
	int autob[64]; 
	if (nbanks <= 0) {
		nbanks = 0;
		for (int b = 1; (size_t)(b + 1) * 0x4000 <= romsize && nbanks < 64; b++)
			if (rom[b * 0x4000] == 0xFF && rom[b * 0x4000 + 1] == 0xFF && rom[b * 0x4000 + 2] == 0xFF) autob[nbanks++] = b;
		banks = autob;
	}
	for (int b = 0; b < nbanks; b++) {
		size_t base = (size_t)banks[b] * 0x4000;
		if (base + 0x4000 > romsize) continue;
		/* début de la table : FF FF FF (bourrage) au début de la banque */
		size_t t = 0; int found = 0;
		for (size_t i = base; i + 3 < base + 0x4000; i++)
			if (rom[i] == 0xFF && rom[i + 1] == 0xFF && rom[i + 2] == 0xFF) { t = i; found = 1; break; }
		if (!found) continue;
		size_t i = t + 3; unsigned endp = 0xFFFF; int started = 0;
		while (i + 2 < base + 0x4000 && n < max) {
			unsigned hb = rom[i], ptr = rom[i + 1] | (rom[i + 2] << 8);
			if (0x4000 + (i - base) >= endp) break;       /* on a atteint les données : fin de la table */
			if (ptr >= 0x4000 && ptr < endp) endp = ptr;
			int cnt = (int)(hb >> 6) + 1, ch = hb & 0x0F;
			int id = (int)((i - t) / 3);
			if (ch < 4 && cnt >= 2) started = 1;          /* première musique (les bruitages sont avant) */
			if (started && ch < 4 && id <= 0xFF) values[n++] = (banks[b] << 8) | id;
			i += 3 * cnt;
		}
	}
	return n;
}

/* Adresse de la variable « banque de sons » : juste avant la fonction qui joue un son, le jeu écrit la banque dans
 * deux octets qui se suivent (ld [X],a ; ld [X+1],a). On la cherche dans le code, rien n'est écrit en dur. */
/*
 * Aiguillage de l'interruption vblank des moteurs Game Freak 1re génération : « ld a,[banque] ; ldh [..],a ;
 * ld [2000],a ; cp 2 ; jr nz ; call Audio1_UpdateMusic ; ... ». On le cherche dans la banque 0 (il lit la variable
 * de banque trouvée avant) et on renvoie sa longueur (jusqu'après le dernier appel), et les routines appelées.
 */
int mus_gf1_dispatch(const uint8_t *rom, size_t romsize, uint16_t bank_var, uint16_t *start, uint16_t *calls, int maxcalls) {
	if (!bank_var || romsize < 0x4000) return 0;
	for (int i = 0x100; i + 16 < 0x4000; i++) {
		if (rom[i] != 0xFA || rom[i + 1] != (bank_var & 0xFF) || rom[i + 2] != (bank_var >> 8)) continue;
		/* ld [2000],a dans les 6 octets qui suivent, puis un « cp » */
		int j = i + 3, okmbc = 0;
		while (j < i + 9) {
			if (rom[j] == 0xEA && rom[j + 1] == 0x00 && (rom[j + 2] == 0x20 || rom[j + 2] == 0x21)) { okmbc = 1; j += 3; break; }
			if (rom[j] == 0xE0) { j += 2; continue; }
			break;
		}
		if (!okmbc || rom[j] != 0xFE) continue;
		int p = j, end = j, ncalls = 0, maxtarget = 0, lastcall = 0;
		while (p < i + 120) {
			uint8_t op = rom[p];
			if (op == 0xFE) { p += 2; }
			else if (op == 0x20 || op == 0x28 || op == 0x18) { int t = p + 2 + (int8_t)rom[p + 1]; if (t > maxtarget) maxtarget = t; p += 2; }
			else if (op == 0xCD) {
				uint16_t t = rom[p + 1] | (rom[p + 2] << 8);
				if (t < 0x4000) break;
				if (ncalls < maxcalls) calls[ncalls] = t;
				ncalls++; p += 3; lastcall = p;
			}
			else if (op == 0x78 || op == 0x79) { p += 1; }   /* ld a,b / ld a,c */
			else break;
			end = p;
		}
		if (ncalls < 2 || lastcall == 0) continue;
		if (maxtarget > lastcall) continue;            /* un saut sort de l'aiguillage : pas celui-ci */
		*start = (uint16_t)i;
		(void)end;
		return lastcall - i;
	}
	return 0;
}

uint16_t mus_find_bank_var(const uint8_t *rom, size_t romsize, uint16_t target) {
	if (target >= 0x4000 || target >= romsize) return 0;
	int from = target > 48 ? target - 48 : 0;
	for (int i = target - 6; i >= from; i--) {
		if (rom[i] == 0xEA && rom[i + 3] == 0xEA && rom[i + 2] == rom[i + 5] && (uint8_t)(rom[i + 1] + 1) == rom[i + 4]) {
			uint16_t a = rom[i + 1] | (rom[i + 2] << 8);
			if (a >= 0xC000 && a < 0xE000) return a;
		}
	}
	return 0;
}

/*
 * Moteur Make Software (DuckTales 2…) : d'après GB2MID (MAKE.C, © turboboy215, GPL v3) le chargeur de morceau
 * « ld hl,table ; rst 20 ; ld hl,$ff8d ; ld [hl],e ; inc hl ; ld [hl],d ; ld a,[de] » (octets 73 23 72 1A) donne la
 * table des morceaux. La banque commence par « jp init ; jp mise à jour », et la mise à jour lit la demande de son
 * (« ldh a,[XX] ; cp $80 »). Morceaux = entrées 1… de la table, jusqu'à l'entrée vide (même pointeur que l'entrée 0).
 */
int mus_make_songs(const uint8_t *rom, size_t romsize, mus_engine *e, int *values, int max) {
	static const uint8_t magic[4] = { 0x73, 0x23, 0x72, 0x1A };
	for (size_t b = 1; (b + 1) * 0x4000 <= romsize; b++) {
		const uint8_t *k = rom + b * 0x4000;
		if (k[0] != 0xC3 || k[3] != 0xC3) continue;
		for (int i = 6; i + 4 < 0x4000; i++) {
			if (memcmp(k + i, magic, 4)) continue;
			uint16_t table = k[i - 6] | (k[i - 5] << 8);
			if (table < 0x4000 || table >= 0x8000) continue;
			uint16_t upd = k[4] | (k[5] << 8);
			if (upd < 0x4000 || upd >= 0x7FF0) continue;
			const uint8_t *u = rom + b * 0x4000 + (upd - 0x4000);
			uint16_t req = 0;
			if (u[0] == 0xF0 && u[2] == 0xFE && u[3] == 0x80) req = 0xFF00 | u[1];
			else if (u[0] == 0xFA && u[3] == 0xFE && u[4] == 0x80) req = u[1] | (u[2] << 8);
			if (!req) continue;
			const uint8_t *t = rom + b * 0x4000 + (table - 0x4000);
			uint16_t empty = t[0] | (t[1] << 8);
			int n = 0;
			for (int s = 1; s < 128 && n < max && (size_t)((table - 0x4000) + 2 * s + 1) < 0x4000; s++) {
				uint16_t p = t[2 * s] | (t[2 * s + 1] << 8);
				if (p < 0x4000 || p >= 0x8000 || p == empty) break;
				values[n++] = s;
			}
			if (n < 2) continue;
			memset(e, 0, sizeof *e);
			e->irq = MUS_IRQ_DRIVER; e->occurrence = (int)b; e->target = 0x4000; e->update = 0x4003; e->bank_var = req;
			return n;
		}
	}
	return 0;
}

/* Liste des morceaux d'un moteur « pilote » : chaque morceau est joué seul (le jeu ne tourne pas). */
static int driver_list(const uint8_t *rom, size_t romsize, const char *tmpdir, const mus_engine *e, const int *values, int nvalues,
                       mus_track *out, int max, int seconds, mus_progress_fn progress, void *priv) {
	int n = 0;
	for (int k = 0; k < nvalues && n < max; k++) {
		if (progress && progress(priv, k, nvalues)) return -1;
		struct gbs *g = open_game(rom, romsize, tmpdir);
		if (!g) continue;
		int16_t buf[4096]; struct gbs_output_buffer ob;
		setup_output(g, &ob, buf, sizeof buf, RATE_ANALYSE, null_sound, NULL);
		gbs_set_analysis(g, 1);
		gbs_init(g, 0);
		gbs_driver_mode(g, (uint8_t)e->occurrence, e->target, e->update, e->bank_var, (uint8_t)values[k]);
		double acc[64] = {0}; int cnt[64] = {0};
		int frames = seconds * 1000 / FRAME_MS;
		for (int f = 0; f < frames; f++) {
			if (!gbs_step(g, FRAME_MS)) break;
			int sec = f * FRAME_MS / 1000;
			if (sec < 64) { acc[sec] += (double)gbs_activity(g) * ACT_SCALE; cnt[sec]++; }
		}
		gbs_close(g);
		double rms[64]; for (int s = 0; s < seconds && s < 64; s++) rms[s] = cnt[s] ? acc[s] / cnt[s] : 0;
		if (sounding(rms, 6) == 0) continue;
		int last = 0; for (int s = 0; s < seconds; s++) if (rms[s] > LOUD) last = s + 1;
		out[n].value = values[k]; out[n].seconds = last;
		out[n].jingle = last <= 12 && last < seconds - 1;
		n++;
	}
	return n;
}

int mus_list_values(const uint8_t *rom, size_t romsize, const char *tmpdir, const mus_engine *e, const int *values, int nvalues,
                    mus_track *out, int max, int classify_seconds, mus_progress_fn progress, void *priv) {
	if (classify_seconds < 8) classify_seconds = 8;
	if (classify_seconds > 60) classify_seconds = 60;
	if (e->irq == MUS_IRQ_DRIVER) return driver_list(rom, romsize, tmpdir, e, values, nvalues, out, max, classify_seconds, progress, priv);
	hj_session *ses = hj_session_open(rom, romsize, tmpdir, e);
	if (!ses) return 0;
	int n = 0;
	static uint8_t fps[256][128];
	for (int k = 0; k < nvalues && n < max; k++) {
		if (progress && progress(priv, k, nvalues)) { hj_session_close(ses); return -1; }
		double rms[64]; uint32_t h;
		if (!hj_session_measure(ses, values[k], classify_seconds, rms, &h)) continue;
		if (sounding(rms, 6) == 0) continue;
		/* même morceau qu'un autre (ex. banque de sons recopiée dans une version modifiée) : on ne le garde qu'une fois */
		int dup = 0;
		for (int j = 0; j < n && !dup; j++) if (fp_count(last_fp) >= 3 && fp_jacc(fps[j], last_fp) > 0.95) dup = 1;
		if (dup) continue;
		if (n < 256) memcpy(fps[n], last_fp, 128);
		int last = 0; for (int s = 0; s < classify_seconds; s++) if (rms[s] > LOUD) last = s + 1;
		out[n].value = values[k]; out[n].seconds = last;
		out[n].jingle = last <= 12 && last < classify_seconds - 1;
		n++;
	}
	hj_session_close(ses);
	return n;
}

/* ---------------------------------------------------------------- lecture */
struct mus_player {
	struct gbs *g; hj_ctx c; struct gbs_output_buffer ob; int16_t tmp[8192];
	uint8_t bank0[0x4000];   /* copie de la banque 0 (la ROM passée à l'ouverture est libérée ensuite) */
	int16_t *pend; long npend, cappend; long rate; mus_engine e;
	apu_trace trace; int probing; cycles_t base;   /* mesure de la boucle (mus_player_probe) */
};
static void pl_sound(struct gbs *g, struct gbs_output_buffer *b, void *priv) {
	struct mus_player *p = priv;
	if (p->c.fired && !p->probing) {
		if (p->npend + b->pos > p->cappend) {
			p->cappend = (p->npend + b->pos) * 2;
			p->pend = realloc(p->pend, p->cappend * 2 * sizeof(int16_t));
		}
		memcpy(p->pend + p->npend * 2, b->data, b->pos * 2 * sizeof(int16_t));
		p->npend += b->pos;
	}
	b->pos = 0;
}
mus_player *mus_player_open(const uint8_t *rom, size_t romsize, const char *tmpdir, const mus_engine *e, int value, long rate) {
	struct mus_player *p = calloc(1, sizeof *p);
	p->e = *e; p->rate = rate;
	p->g = open_game(rom, romsize, tmpdir);
	if (!p->g) { free(p); return NULL; }
	memset(&p->c, 0, sizeof p->c); p->c.e = &p->e; p->c.value = value; p->c.g = p->g;
	memcpy(p->bank0, rom, romsize < 0x4000 ? romsize : 0x4000); p->c.rom = p->bank0;
	setup_output(p->g, &p->ob, p->tmp, sizeof p->tmp, rate, pl_sound, p);
	if (e->irq == MUS_IRQ_DRIVER) {   /* moteur à « demande de son » (Make Software) : le jeu ne tourne pas */
		gbs_init(p->g, 0);
		gbs_driver_mode(p->g, (uint8_t)e->occurrence, e->target, e->update, e->bank_var, (uint8_t)value);
		p->c.fired = 1;
		return p;
	}
	gbs_set_call_hook(p->g, hj_hook, &p->c);
	gbs_init(p->g, 0); gbs_boot_regs(p->g); gbs_set_joy_off(p->g, e->joy_off);
	/* avance rapide jusqu'au démarrage du morceau (le son d'avant est jeté) */
	for (int f = 0; f < e->start_frame + 240 && !p->c.fired; f++) { p->c.frame = f; gbs_step(p->g, FRAME_MS); }
	if (!p->c.fired) { mus_player_close(p); return NULL; }
	return p;
}
long mus_player_render(mus_player *p, int16_t *buf, long frames) {
	int guard = 0;
	while (p->npend < frames && guard++ < 1000) gbs_step(p->g, 10);
	long n = p->npend < frames ? p->npend : frames;
	memcpy(buf, p->pend, n * 2 * sizeof(int16_t));
	memmove(p->pend, p->pend + n * 2, (p->npend - n) * 2 * sizeof(int16_t));
	p->npend -= n;
	return n;
}
/* Mesure de la boucle : le son n'est plus gardé, seules les écritures dans la puce son sont relevées, datées depuis
 * le début du morceau (fin de mus_player_open). */
static void pl_io(struct gbs *g, cycles_t cycles, uint32_t addr, uint8_t value, void *priv) {
	(void)g;
	struct mus_player *p = priv;
	apu_trace_write(&p->trace, cycles - p->base, addr, value);
}
long mus_player_probe(mus_player *p, long ms, int64_t *out, int max) {
	if (!p->probing) {
		p->probing = 1; p->npend = 0;
		p->base = gbs_get_cycles(p->g);
		apu_trace_init(&p->trace, 4194304);   /* GBHW_CLOCK */
		gbs_set_io_callback(p->g, pl_io, p);
	}
	for (long t = 0; t < ms; t += FRAME_MS) if (!gbs_step(p->g, FRAME_MS)) return -1;
	return apu_trace_drain(&p->trace, out, max);
}
void mus_player_mute(mus_player *p, int mask) { if (p && p->g) gbs_set_mute(p->g, mask); }
void mus_player_close(mus_player *p) {
	if (!p) return;
	if (p->g) gbs_close(p->g);
	apu_trace_free(&p->trace);
	free(p->pend); free(p);
}
