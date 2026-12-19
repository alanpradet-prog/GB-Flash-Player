/* GB Flash Player — relevé des écritures dans la puce son (registres FF10-FF3F), regroupées en « salves ».
 * Une salve = écritures séparées de moins de [gap] ; on garde son heure de début (µs) et une empreinte de son contenu
 * (registre et valeur, dans l'ordre). Quand un morceau reboucle, le pilote refait exactement les mêmes salves :
 * music.LoopFinder les compare. Licence GPL v3. Même fichier dans app/src/main/cpp/musique et music/src/main/cpp. */
#ifndef GBFP_APU_TRACE_H
#define GBFP_APU_TRACE_H
#include <stdint.h>
#include <stdlib.h>

typedef struct {
	uint64_t start, last, gap, hash;   /* unités de l'horloge appelante */
	uint64_t clock;                    /* unités par seconde */
	int open;
	int64_t *data; int n, cap;         /* paires (début en µs, empreinte) terminées */
} apu_trace;

static inline void apu_trace_init(apu_trace *t, uint64_t clock) {
	t->clock = clock; t->gap = clock / 250;   /* 4 ms sans écriture = salve suivante */
	t->open = 0; t->n = 0;
}

static inline void apu_trace_emit(apu_trace *t) {
	if (!t->open) return;
	t->open = 0;
	if (t->n + 2 > t->cap) {
		int cap = t->cap ? t->cap * 2 : 4096;
		int64_t *d = realloc(t->data, (size_t)cap * sizeof(int64_t));
		if (!d) return;
		t->data = d; t->cap = cap;
	}
	t->data[t->n++] = (int64_t)(t->start * 1000000ULL / t->clock);
	t->data[t->n++] = (int64_t)t->hash;
}

static inline void apu_trace_write(apu_trace *t, uint64_t now, unsigned addr, unsigned value) {
	if (addr < 0xff10 || addr > 0xff3f) return;
	if (t->open && now - t->last > t->gap) apu_trace_emit(t);
	if (!t->open) { t->open = 1; t->start = now; t->hash = 0xcbf29ce484222325ULL; }
	t->hash = (t->hash ^ (((addr & 0xff) << 8) | (value & 0xff))) * 0x100000001b3ULL;
	t->last = now;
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
