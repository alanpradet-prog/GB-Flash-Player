#include <jni.h>
#include <gme.h>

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
