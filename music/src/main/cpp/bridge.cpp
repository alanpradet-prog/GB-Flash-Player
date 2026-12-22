#include <jni.h>
#include <gme.h>
#include <cstdlib>
#include "Gbs_Emu.h"
#include "apu_trace.h"

static void fail(JNIEnv *env, const char *message) {
    env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), message);
}

extern "C" JNIEXPORT jlong JNICALL Java_music_Player_create(JNIEnv *env, jclass, jbyteArray input) {
    Music_Emu *emu = nullptr;
    auto size = env->GetArrayLength(input);
    auto data = env->GetByteArrayElements(input, nullptr);
    if (!data) return 0;
    auto error = gme_open_data(data, size, &emu, 44100);
    env->ReleaseByteArrayElements(input, data, JNI_ABORT);
    if (error) {
        fail(env, error);
        return 0;
    }
    gme_ignore_silence(emu, 1);
    return reinterpret_cast<jlong>(emu);
}

extern "C" JNIEXPORT void JNICALL Java_music_Player_start(JNIEnv *env, jclass, jlong ptr, jint track) {
    auto emu = reinterpret_cast<Music_Emu *>(ptr);
    if (auto error = gme_start_track(emu, track)) fail(env, error);
}

extern "C" JNIEXPORT void JNICALL Java_music_Player_render(JNIEnv *env, jclass, jlong ptr, jshortArray output) {
    auto emu = reinterpret_cast<Music_Emu *>(ptr);
    auto count = env->GetArrayLength(output);
    auto samples = env->GetShortArrayElements(output, nullptr);
    if (!samples) return;
    auto error = gme_play(emu, count, samples);
    env->ReleaseShortArrayElements(output, samples, 0);
    if (error) fail(env, error);
    else if (auto warning = gme_warning(emu)) fail(env, warning);
}

extern "C" JNIEXPORT void JNICALL Java_music_Player_destroy(JNIEnv *, jclass, jlong ptr) {
    gme_delete(reinterpret_cast<Music_Emu *>(ptr));
}

extern "C" JNIEXPORT void JNICALL Java_music_Player_mute(JNIEnv *, jclass, jlong ptr, jint mask) {
    gme_mute_voices(reinterpret_cast<Music_Emu *>(ptr), mask);
}

// Mesure de la boucle (apu_trace.h, music.LoopFinder) : à partir de maintenant, relève les écritures du morceau dans la
// puce son. Retourne un relevé à passer à drain puis unprobe, ou 0 (pas un GBS).
struct probe_state { apu_trace trace; long long base; };

static void probe_write(void *data, long long time, unsigned addr, int value) {
    auto p = static_cast<probe_state *>(data);
    apu_trace_write(&p->trace, (uint64_t)(time - p->base), addr, (unsigned)value);
}

extern "C" JNIEXPORT jlong JNICALL Java_music_Player_probe(JNIEnv *, jclass, jlong ptr) {
    auto emu = reinterpret_cast<Music_Emu *>(ptr);
    if (gme_type(emu) != gme_gbs_type) return 0;
    auto gbs = static_cast<Gbs_Emu *>(emu);
    auto p = static_cast<probe_state *>(calloc(1, sizeof(probe_state)));
    if (!p) return 0;
    Gb_Apu *apu = gbs->gbfp_apu();
    apu_trace_init(&p->trace, 4194304);
    p->base = apu->trace_base;
    apu->trace_data = p;
    apu->trace = probe_write;
    return reinterpret_cast<jlong>(p);
}

extern "C" JNIEXPORT jint JNICALL Java_music_Player_drain(JNIEnv *env, jclass, jlong state, jlongArray out) {
    auto p = reinterpret_cast<probe_state *>(state);
    jint cap = env->GetArrayLength(out);
    jlong *values = env->GetLongArrayElements(out, nullptr);
    if (!values) return 0;
    int k = apu_trace_drain(&p->trace, reinterpret_cast<int64_t *>(values), cap);
    env->ReleaseLongArrayElements(out, values, 0);
    return k;
}

extern "C" JNIEXPORT void JNICALL Java_music_Player_unprobe(JNIEnv *, jclass, jlong ptr, jlong state) {
    auto emu = reinterpret_cast<Music_Emu *>(ptr);
    if (emu && gme_type(emu) == gme_gbs_type) {
        Gb_Apu *apu = static_cast<Gbs_Emu *>(emu)->gbfp_apu();
        apu->trace = nullptr;
        apu->trace_data = nullptr;
    }
    auto p = reinterpret_cast<probe_state *>(state);
    apu_trace_free(&p->trace);
    free(p);
}
