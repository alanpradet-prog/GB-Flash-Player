#include <jni.h>
#include <stdlib.h>
#include <maxmod_headless.h>
#include <string.h>
#include "core/mas.h"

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

// [GB Flash Player] Durée d'un tour (intro + boucle) en ms, sans mixer : on avance seulement le séquenceur, tick par
// tick, jusqu'à relire une ligne déjà lue dans le même état (position, ligne, compteur de boucle de motif SBx/E6x).
// Ça couvre la fin de la liste d'ordres (retour au point de reprise) et les sauts Bxx/Cxx en arrière.
// -2 si le moteur est déjà pris par une lecture, -1 si erreur ou pas de boucle avant max_seconds.
JNIEXPORT jlong JNICALL Java_music_Maxmod_measure(JNIEnv *env,jclass cls,jbyteArray bytes,jint rate,jint max_seconds) {
    if (bank) return -2;
    jsize n = (*env)->GetArrayLength(env,bytes);
    unsigned char *image = malloc(n);
    unsigned char *seen = calloc(1, 1 << 17);               // 2^20 états : position 8 bits, ligne 8 bits, SBx 4 bits
    jlong result = -1;
    if (image && seen) {
        (*env)->GetByteArrayRegion(env,bytes,0,n,(jbyte *)image);
        bank = image;
        if (mmInitDefaultMem(image,32,rate,MM_OUTFMT_STEREO_S8)) {
            if (mmStart(0,MM_PLAY_LOOP)) {
                long long total = 0, limit = (long long)rate * max_seconds;
                while (mmLayerMain.isplaying && total < limit) {
                    if (mmLayerMain.tick == 0 && mmLayerMain.pattdelay == 0) {     // une ligne va être lue
                        unsigned key = ((unsigned)mmLayerMain.position << 12) | ((unsigned)mmLayerMain.row << 4)
                                     | (mmLayerMain.ploop_times & 15);
                        if (seen[key >> 3] & (1 << (key & 7))) { result = total * 1000 / rate; break; }
                        seen[key >> 3] |= 1 << (key & 7);
                    }
                    mppProcessTickMain();
                    total += mmLayerMain.samples_per_tick;
                }
                mmStop();
            }
            mmEnd();
        }
        bank = NULL;
    }
    free(seen);
    free(image);
    return result;
}
