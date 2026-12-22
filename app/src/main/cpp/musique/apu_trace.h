/* GB Flash Player — relevé des écritures dans la puce son (registres FF10-FF3F), regroupées en « salves » par canal
 * (0 = réglages communs FF24-FF26, 1-4 = canaux, onde comprise pour le 3). Une salve = écritures du même canal séparées
 * de moins de 4 ms ; on garde son heure de début (µs) et une empreinte de son contenu (registre et valeur, dans
 * l'ordre), dont les 3 bits du bas donnent le canal. Quand un morceau reboucle, le pilote refait les mêmes salves :
 * music.LoopFinder les compare. Ne comptent pas, car certains pilotes les font tourner sans les remettre à zéro au
 * rebouclage (Pokémon) : les salves qui ne font que changer la hauteur sans lancer de note (vibrato, glissando) et le
 * champ « durée » des registres NRx1 (seul le rapport cyclique est gardé). Licence GPL v3. Même fichier dans app/src/main/cpp/musique et music/src/main/cpp. */
#ifndef GBFP_APU_TRACE_H
#define GBFP_APU_TRACE_H
#include <stdint.h>
#include <stdlib.h>

typedef struct {
	uint64_t start, last, hash;
	int open, note;   /* note : la salve fait autre chose que changer la hauteur */
} apu_burst;

typedef struct {
	uint64_t gap, clock;               /* unités de l'horloge appelante ; unités par seconde */
	apu_burst ch[5];
	int64_t *data; int n, cap;         /* paires (début en µs, empreinte | canal) terminées */
} apu_trace;

static inline void apu_trace_init(apu_trace *t, uint64_t clock) {
	t->clock = clock; t->gap = clock / 250;   /* 4 ms sans écriture sur ce canal = salve suivante */
	for (int i = 0; i < 5; i++) t->ch[i].open = 0;
	t->n = 0;
}

static inline void apu_trace_emit(apu_trace *t, int c) {
	apu_burst *b = &t->ch[c];
	if (!b->open) return;
	b->open = 0;
	if (!b->note) return;
	if (t->n + 2 > t->cap) {
		int cap = t->cap ? t->cap * 2 : 4096;
		int64_t *d = (int64_t *)realloc(t->data, (size_t)cap * sizeof(int64_t));
		if (!d) return;
		t->data = d; t->cap = cap;
	}
	t->data[t->n++] = (int64_t)(b->start * 1000000ULL / t->clock);
	t->data[t->n++] = (int64_t)((b->hash & ~7ULL) | (uint64_t)c);
}

static inline int apu_channel(unsigned addr) {
	if (addr <= 0xff14) return 1;
	if (addr <= 0xff19) return 2;
	if (addr <= 0xff1e || addr >= 0xff30) return 3;
	if (addr <= 0xff23) return 4;
	return 0;
}

static inline void apu_trace_write(apu_trace *t, uint64_t now, unsigned addr, unsigned value) {
	if (addr < 0xff10 || addr > 0xff3f) return;
	int c = apu_channel(addr);
	apu_burst *b = &t->ch[c];
	if (b->open && now - b->last > t->gap) apu_trace_emit(t, c);
	if (!b->open) { b->open = 1; b->note = 0; b->start = now; b->hash = 0xcbf29ce484222325ULL; }
	unsigned r = addr & 0xff, v = value & 0xff;
	int pitch = r == 0x13 || r == 0x18 || r == 0x1d || ((r == 0x14 || r == 0x19 || r == 0x1e) && !(v & 0x80));
	if (!pitch) b->note = 1;
	if (r == 0x11 || r == 0x16) v &= 0xc0;          /* rapport cyclique seul */
	else if (r == 0x1b || r == 0x20) v = 0;         /* durée seule */
	b->hash = (b->hash ^ ((r << 8) | v)) * 0x100000001b3ULL;
	b->last = now;
}

/* Copie au plus [max] valeurs terminées dans out et les retire. Retourne le nombre copié (pair). */
static inline int apu_trace_drain(apu_trace *t, int64_t *out, int max) {
	int k = t->n < max ? t->n : max;
	k &= ~1;
	for (int i = 0; i < k; i++) out[i] = t->data[i];
	for (int i = k; i < t->n; i++) t->data[i - k] = t->data[i];
	t->n -= k;
	return k;
}

static inline void apu_trace_free(apu_trace *t) { free(t->data); t->data = NULL; t->n = t->cap = 0; }
#endif
