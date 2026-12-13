#include <jni.h>
#include <stdlib.h>
#include <maxmod_headless.h>

// Maxmod owns one global mixer. All entry points are serialized by Maxmod.java.
static unsigned char *bank;

JNIEXPORT jboolean JNICALL Java_music_Maxmod_start(JNIEnv *env,jclass cls,jbyteArray bytes,jint rate) {
    if (bank) return false;
    jsize n = (*env)->GetArrayLength(env,bytes);
    bank = malloc(n);
    if (!bank) return false;
    (*env)->GetByteArrayRegion(env,bytes,0,n,(jbyte *)bank);
    if (mmInitDefaultMem(bank,32,rate,MM_OUTFMT_STEREO_S8)) {
        if (mmStart(0,MM_PLAY_LOOP)) return true;
        mmEnd();
    }
    free(bank);
    bank = NULL;
    return false;
}

JNIEXPORT void JNICALL Java_music_Maxmod_render(JNIEnv *env,jclass cls,jshortArray pcm) {
    int8_t samples[4096];
    jshort output[4096];
    jsize n=(*env)->GetArrayLength(env,pcm);
    if (!bank || n>4096 || n<2 || n%2) return;
    mmMix(samples,n/2);
    for(int i=0;i<n;i++) output[i]=samples[i]*256;
    (*env)->SetShortArrayRegion(env,pcm,0,n,output);
}

JNIEXPORT void JNICALL Java_music_Maxmod_release(JNIEnv *env,jclass cls) {
    if (!bank) return;
    mmStop();
    mmEnd();
    free(bank);
    bank=NULL;
}
