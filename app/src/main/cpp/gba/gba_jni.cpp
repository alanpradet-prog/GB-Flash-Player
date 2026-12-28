/* [GB Flash Player] Pont JNI de la musique GBA (fr.alanpradet.gbflashplayer.music.GbaNative). */
#include <jni.h>
#include <vector>
#include "gba_musique.h"

namespace {
struct Prog { JNIEnv *env; jobject obj; jmethodID m; };
int prog_cb(void *p, int step, int total) {
    Prog *pr = static_cast<Prog *>(p);
    if (!pr->obj) return 0;
    jboolean stop = pr->env->CallBooleanMethod(pr->obj, pr->m, step, total);
    if (pr->env->ExceptionCheck()) { pr->env->ExceptionClear(); return 1; }
    return stop ? 1 : 0;
}
std::vector<uint8_t> bytesOf(JNIEnv *env, jbyteArray a) {
    std::vector<uint8_t> v(env->GetArrayLength(a));
    env->GetByteArrayRegion(a, 0, (jsize)v.size(), reinterpret_cast<jbyte *>(v.data()));
    return v;
}
}

extern "C" JNIEXPORT jint JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbaNative_listMusic(JNIEnv *env, jclass, jbyteArray rom, jint seconds, jintArray out, jobject progress) {
    auto r = bytesOf(env, rom);
    Prog p{env, progress, nullptr};
    if (progress) {
        jclass c = env->GetObjectClass(progress);
        p.m = env->GetMethodID(c, "onProgress", "(II)Z");
        if (!p.m) { env->ExceptionClear(); p.obj = nullptr; }
    }
    jsize cap = env->GetArrayLength(out) / 3;
    std::vector<int> o(3 * (size_t)(cap > 0 ? cap : 1));
    int n = gba_list_music(r.data(), r.size(), seconds, o.data(), cap, p.obj ? prog_cb : nullptr, &p);
    if (n > 0) env->SetIntArrayRegion(out, 0, 3 * n, reinterpret_cast<jint *>(o.data()));
    return n;
}

extern "C" JNIEXPORT jlong JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbaNative_passMs(JNIEnv *env, jclass, jbyteArray rom, jint value, jint maxSeconds) {
    auto r = bytesOf(env, rom);
    return (jlong)gba_pass_ms(r.data(), r.size(), value, maxSeconds);
}

extern "C" JNIEXPORT jlong JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbaNative_open(JNIEnv *env, jclass, jbyteArray rom, jint value, jint rate) {
    auto r = bytesOf(env, rom);
    return reinterpret_cast<jlong>(gba_open(r.data(), r.size(), value, rate));
}

extern "C" JNIEXPORT jint JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbaNative_render(JNIEnv *env, jclass, jlong h, jshortArray out, jint frames) {
    if (!h) return 0;
    std::vector<int16_t> b(2 * (size_t)frames);
    long n = gba_render(reinterpret_cast<void *>(h), b.data(), frames);
    if (n > 0) env->SetShortArrayRegion(out, 0, (jsize)(2 * n), b.data());
    return (jint)n;
}

extern "C" JNIEXPORT void JNICALL
Java_fr_alanpradet_gbflashplayer_music_GbaNative_close(JNIEnv *, jclass, jlong h) {
    if (h) gba_close(reinterpret_cast<void *>(h));
}
