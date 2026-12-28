/* GB Flash Player — pont JNI du moteur de musique (musique.c + gbsplay). Licence GPL v3. */
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include "musique.h"

typedef struct { JNIEnv *env; jobject cb; jmethodID m; } prog_ctx;

static int jni_progress(void *priv, int step, int total) {
	prog_ctx *p = priv;
	if (!p->cb) return 0;
	jboolean stop = (*p->env)->CallBooleanMethod(p->env, p->cb, p->m, (jint)step, (jint)total);
	if ((*p->env)->ExceptionCheck(p->env)) { (*p->env)->ExceptionClear(p->env); return 1; }
	return stop ? 1 : 0;
}

static void prog_init(JNIEnv *env, jobject cb, prog_ctx *p) {
	p->env = env; p->cb = cb; p->m = NULL;
	if (cb) {
		jclass k = (*env)->GetObjectClass(env, cb);
		p->m = (*env)->GetMethodID(env, k, "onProgress", "(II)Z");
		if (!p->m) { (*env)->ExceptionClear(env); p->cb = NULL; }
	}
}

static uint8_t *copy_rom(JNIEnv *env, jbyteArray rom, size_t *size) {
	jsize n = (*env)->GetArrayLength(env, rom);
	uint8_t *buf = malloc(n);
	if (!buf) return NULL;
	(*env)->GetByteArrayRegion(env, rom, 0, n, (jbyte *)buf);
	*size = (size_t)n;
	return buf;
}

static void engine_from(JNIEnv *env, jintArray a, mus_engine *e) {
	jint v[9] = {0};
	jsize len = (*env)->GetArrayLength(env, a);
	(*env)->GetIntArrayRegion(env, a, 0, len < 9 ? len : 9, v);
	e->target = (uint16_t)v[0]; e->occurrence = v[1]; e->reg = v[2]; e->orig_value = v[3];
	e->start_frame = v[4]; e->update = (uint16_t)v[5]; e->irq = v[6]; e->bank_var = (uint16_t)v[7];
	e->joy_off = (uint32_t)v[8];
}

/* engineOut : 7 entiers (appel, n°, registre, valeur titre, image, mise à jour, irq). 1 = trouvé, 0 = non, -1 = annulé. */
JNIEXPORT jint JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbsNative_discover(JNIEnv *env, jclass clazz, jbyteArray rom, jintArray engineOut, jobject progress) {
	(void)clazz;
	size_t n; uint8_t *r = copy_rom(env, rom, &n);
	if (!r) return 0;
	prog_ctx p; prog_init(env, progress, &p);
	mus_engine e; memset(&e, 0, sizeof e);
	int res = mus_discover(r, n, NULL, &e, jni_progress, &p);
	free(r);
	if (res == 1) {
		jint v[9] = { e.target, e.occurrence, e.reg, e.orig_value, e.start_frame, e.update, e.irq, e.bank_var, (jint)e.joy_off };
		jsize len = (*env)->GetArrayLength(env, engineOut);
		(*env)->SetIntArrayRegion(env, engineOut, 0, len < 9 ? len : 9, v);
	}
	return res;
}

/* out : 3 entiers par morceau (numéro, jingle 0/1, durée mesurée en s). Retourne le nombre de morceaux, -1 = annulé. */
JNIEXPORT jint JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbsNative_listTracks(JNIEnv *env, jclass clazz, jbyteArray rom, jintArray engine,
                                                         jint classifySeconds, jintArray out, jobject progress) {
	(void)clazz;
	size_t n; uint8_t *r = copy_rom(env, rom, &n);
	if (!r) return 0;
	mus_engine e; engine_from(env, engine, &e);
	prog_ctx p; prog_init(env, progress, &p);
	int max = (*env)->GetArrayLength(env, out) / 3;
	if (max > 256) max = 256;
	mus_track *t = calloc(max > 0 ? max : 1, sizeof(mus_track));
	int k = mus_list_tracks(r, n, NULL, &e, t, max, classifySeconds, jni_progress, &p);
	free(r);
	for (int i = 0; i < k; i++) {
		jint v[3] = { t[i].value, t[i].jingle, t[i].seconds };
		(*env)->SetIntArrayRegion(env, out, i * 3, 3, v);
	}
	free(t);
	return k;
}

JNIEXPORT jlong JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbsNative_open(JNIEnv *env, jclass clazz, jbyteArray rom, jintArray engine, jint value, jint rate) {
	(void)clazz;
	size_t n; uint8_t *r = copy_rom(env, rom, &n);
	if (!r) return 0;
	mus_engine e; engine_from(env, engine, &e);
	mus_player *pl = mus_player_open(r, n, NULL, &e, value, rate);
	free(r);
	return (jlong)(intptr_t)pl;
}

/* Remplit buf (stéréo entrelacé) ; retourne le nombre de trames, 0 = fin (jeu arrêté). */
JNIEXPORT jint JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbsNative_render(JNIEnv *env, jclass clazz, jlong handle, jshortArray buf, jint frames) {
	(void)clazz;
	mus_player *pl = (mus_player *)(intptr_t)handle;
	if (!pl) return 0;
	jsize cap = (*env)->GetArrayLength(env, buf) / 2;
	if (frames > cap) frames = cap;
	int16_t *tmp = malloc((size_t)frames * 2 * sizeof(int16_t));
	if (!tmp) return 0;
	long k = mus_player_render(pl, tmp, frames);
	if (k > 0) (*env)->SetShortArrayRegion(env, buf, 0, (jsize)(k * 2), tmp);
	free(tmp);
	return (jint)k;
}

JNIEXPORT void JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbsNative_close(JNIEnv *env, jclass clazz, jlong handle) {
	(void)env; (void)clazz;
	mus_player_close((mus_player *)(intptr_t)handle);
}

/* Moteur Game Freak 1re génération : engine (8 entiers) est complété (banque de sons, pas de mode « moteur seul »),
 * values reçoit les musiques ((banque << 8) | numéro). Retourne leur nombre (0 = pas ce moteur). */
JNIEXPORT jint JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbsNative_gameFreak1Songs(JNIEnv *env, jclass clazz, jbyteArray rom, jintArray engine,
                                                              jintArray banks, jintArray values) {
	(void)clazz;
	size_t n; uint8_t *r = copy_rom(env, rom, &n);
	if (!r) return 0;
	mus_engine e; engine_from(env, engine, &e);
	jsize nb = (*env)->GetArrayLength(env, banks);
	int bk[16] = {0}; if (nb > 16) nb = 16;
	jint tmp[16]; if (nb > 0) (*env)->GetIntArrayRegion(env, banks, 0, nb, tmp);
	for (int i = 0; i < nb; i++) bk[i] = tmp[i];
	uint16_t bv = mus_find_bank_var(r, n, e.target);
	int out[256]; int k = 0;
	if (bv) k = mus_gamefreak1_songs(r, n, bk, nb, out, 256);
	/* « moteur seul » par l'aiguillage de banques du jeu s'il est trouvé (irq 3), sinon le jeu tourne */
	uint16_t st = 0, calls[8]; int dl = k > 0 ? mus_gf1_dispatch(r, n, bv, &st, calls, 8) : 0;
	free(r);
	if (k > 0) {
		jint ev[9] = { e.target, e.occurrence, e.reg, e.orig_value, e.start_frame, dl > 0 ? st : 0, dl > 0 ? 3 : 0, bv, (jint)e.joy_off };
		jsize elen = (*env)->GetArrayLength(env, engine);
		(*env)->SetIntArrayRegion(env, engine, 0, elen < 9 ? elen : 9, ev);
		jsize cap = (*env)->GetArrayLength(env, values); if (k > cap) k = cap;
		(*env)->SetIntArrayRegion(env, values, 0, k, (jint *)out);
	}
	return k;
}

/* Liste des morceaux à partir de numéros connus. out = 3 entiers par morceau (numéro, jingle, secondes). */
JNIEXPORT jint JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbsNative_listValues(JNIEnv *env, jclass clazz, jbyteArray rom, jintArray engine,
                                                         jintArray values, jint classifySeconds, jintArray out, jobject progress) {
	(void)clazz;
	size_t n; uint8_t *r = copy_rom(env, rom, &n);
	if (!r) return 0;
	mus_engine e; engine_from(env, engine, &e);
	prog_ctx p; prog_init(env, progress, &p);
	jsize nv = (*env)->GetArrayLength(env, values); if (nv > 256) nv = 256;
	jint vtmp[256]; (*env)->GetIntArrayRegion(env, values, 0, nv, vtmp);
	int vals[256]; for (int i = 0; i < nv; i++) vals[i] = vtmp[i];
	int max = (*env)->GetArrayLength(env, out) / 3; if (max > 256) max = 256;
	mus_track *t = calloc(max > 0 ? max : 1, sizeof(mus_track));
	int k = mus_list_values(r, n, NULL, &e, vals, nv, t, max, classifySeconds, jni_progress, &p);
	free(r);
	for (int i = 0; i < k; i++) { jint v[3] = { t[i].value, t[i].jingle, t[i].seconds }; (*env)->SetIntArrayRegion(env, out, i * 3, 3, v); }
	free(t);
	return k;
}

/* Diagnostic : canaux coupés (bit 0 = carré 1 … bit 3 = bruit). */
JNIEXPORT void JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbsNative_mute(JNIEnv *env, jclass clazz, jlong handle, jint mask) {
	(void)env; (void)clazz;
	mus_player *pl = (mus_player *)(intptr_t)handle;
	if (pl) mus_player_mute(pl, mask);
}

/* Moteur Make Software : engine (9 entiers) rempli, values = numéros des morceaux. Retourne leur nombre (0 = pas ce moteur). */
JNIEXPORT jint JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbsNative_makeSongs(JNIEnv *env, jclass clazz, jbyteArray rom, jintArray engine, jintArray values) {
	(void)clazz;
	size_t n; uint8_t *r = copy_rom(env, rom, &n);
	if (!r) return 0;
	mus_engine e; int out[128];
	int k = mus_make_songs(r, n, &e, out, 128);
	free(r);
	if (k > 0) {
		jint ev[9] = { e.target, e.occurrence, e.reg, e.orig_value, e.start_frame, e.update, e.irq, e.bank_var, (jint)e.joy_off };
		jsize elen = (*env)->GetArrayLength(env, engine);
		(*env)->SetIntArrayRegion(env, engine, 0, elen < 9 ? elen : 9, ev);
		jsize cap = (*env)->GetArrayLength(env, values); if (k > cap) k = cap;
		(*env)->SetIntArrayRegion(env, values, 0, k, (jint *)out);
	}
	return k;
}

/* Mesure de la boucle : out reçoit des paires (début en µs, empreinte) ; retourne leur nombre de valeurs, -1 = fin. */
JNIEXPORT jint JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbsNative_probe(JNIEnv *env, jclass clazz, jlong handle, jint ms, jlongArray out) {
	(void)clazz;
	mus_player *pl = (mus_player *)(intptr_t)handle;
	if (!pl) return -1;
	jsize cap = (*env)->GetArrayLength(env, out);
	int64_t *tmp = malloc((size_t)(cap > 0 ? cap : 1) * sizeof(int64_t));
	if (!tmp) return -1;
	long k = mus_player_probe(pl, ms, tmp, cap);
	if (k > 0) (*env)->SetLongArrayRegion(env, out, 0, (jsize)k, (jlong *)tmp);
	free(tmp);
	return (jint)k;
}
