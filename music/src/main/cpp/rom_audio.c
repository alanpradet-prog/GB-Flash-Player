// Isolated, memory-only Game Boy. Never opens a cartridge, battery file or game save.
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include "gb.h"
#include "apu_trace.h"

typedef struct {
    GB_gameboy_t *gb;
    jshort *samples;
    unsigned count, limit;
    uint8_t *watch;
    int hit, bank;
    // In-memory discovery, scoped to this machine. Never edit the cartridge image.
    int next, reg, target, replacement, sites[64], count_sites;
    unsigned notes[32];
    bool fired, tracing;
    // Loop measurement (apu_trace.h): sound-chip writes timed in output frames since probing started.
    apu_trace apu;
    bool probing;
    uint64_t frames, base;
    int rate;
} Machine;

static void output(GB_gameboy_t *gb, GB_sample_t *sample) {
    Machine *m = GB_get_user_data(gb);
    m->frames++;
    if (m->count + 2 <= m->limit) {
        m->samples[m->count++] = sample->left;
        m->samples[m->count++] = sample->right;
    }
}

static uint8_t observe(GB_gameboy_t *gb, uint16_t address, uint8_t value) {
    Machine *m = GB_get_user_data(gb);
    if (address < 0x8000 && m->hit < 0) {
        unsigned bank = address < 0x4000 ? gb->mbc_rom0_bank : gb->mbc_rom_bank;
        unsigned offset = (bank * 0x4000 + (address & 0x3fff)) & (gb->rom_size - 1);
        if (m->watch[offset]) m->hit = (int)offset;
    }
    return value;
}

// Follow actual register loads (literal or memory) into a CALL/JP or
// a WRAM/HRAM request queue. Record the observed value, not an assumed ID.
static void execute(GB_gameboy_t *gb, uint16_t pc, uint8_t opcode) {
    Machine *m = GB_get_user_data(gb);
    int next=m->next, reg=m->reg;
    m->next=-1;
    if (pc >= 0x8000 || gb->rom_size == 0) return;
    unsigned bank = pc < 0x4000 ? gb->mbc_rom0_bank : gb->mbc_rom_bank;
    unsigned site = (bank * 0x4000 + (pc & 0x3fff)) & (gb->rom_size - 1);
    if ((opcode & 0xc7) == 6 && opcode != 0x36) {
        m->next=site+2;
        m->reg=(opcode>>3)&7;
    } else if (opcode==0xfa || opcode==0xf0 || opcode==0x7e || opcode==0x2a || opcode==0x3a) {
        m->next=site+(opcode==0xfa ? 3 : opcode==0xf0 ? 2 : 1);
        m->reg=7;
    }
    if ((int)site!=next || site+2>=gb->rom_size || site<2) return;
    bool queue = reg == 7 && ((opcode == 0xea && gb->rom[site+2] >= 0xc0 && gb->rom[site+2] < 0xe0)
                              || (opcode == 0xe0 && gb->rom[site+1] >= 0x80 && gb->rom[site+1] < 0xff));
    if (opcode != 0xcd && opcode != 0xc3 && !queue) return;
    uint8_t *regs[] = {&gb->b,&gb->c,&gb->d,&gb->e,&gb->h,&gb->l,NULL,&gb->a};
    if (!regs[reg]) return;
    if (m->target < 0) {
        for (int i=0;i<m->count_sites;i++) {
            if ((unsigned)abs(m->sites[i])>>8 == site) {
                m->sites[i] = -(int)(site<<8);
                return;
            }
        }
        // Physical offset fits 23 bits (8 MiB ROM limit), argument fits 8.
        if (m->count_sites==64) {
            memmove(m->sites,m->sites+1,63*sizeof(int));
            m->count_sites--;
        }
        m->sites[m->count_sites++]=(int)((site<<8)|*regs[reg]);
    } else if (site == (unsigned)m->target && !m->fired) {
        *regs[reg]=(uint8_t)m->replacement;
        m->fired=true;
    }
}

JNIEXPORT void JNICALL Java_music_RomAudio_trace(JNIEnv *env,jclass type,jlong ptr,jint site,jint value) {
    Machine *m=(Machine *)(intptr_t)ptr;
    m->target=site; m->replacement=value; m->next=-1;
    m->fired=false; m->tracing=true; m->count_sites=0;
    memset(m->notes,0,sizeof m->notes);
    GB_set_execution_callback(m->gb,execute);
}

JNIEXPORT jintArray JNICALL Java_music_RomAudio_result(JNIEnv *env,jclass type,jlong ptr) {
    Machine *m=(Machine *)(intptr_t)ptr;
    if (m->target>=0 && !m->fired) return NULL;
    int n=m->target<0 ? m->count_sites : 32;
    jintArray out=(*env)->NewIntArray(env,n);
    if (out && n) (*env)->SetIntArrayRegion(env,out,0,n,m->target<0 ? m->sites : (jint *)m->notes);
    return out;
}

static bool apu_write(GB_gameboy_t *gb, uint16_t address, uint8_t value) {
    if (address >= 0xff10 && address <= 0xff3f) {
        Machine *m = GB_get_user_data(gb);
        if (m->probing) apu_trace_write(&m->apu, m->frames - m->base, address, value);
    }
    if (address >= 0xff10 && address <= 0xff25) {
        Machine *m = GB_get_user_data(gb);
        if (m->tracing && m->fired) {
            int channel=address==0xff13 ? 0 : address==0xff18 ? 1 : address==0xff1d ? 2 : address==0xff22 ? 3 : -1;
            if (channel>=0) m->notes[channel*8+value/32] |= 1u << (value%32);
        }
        m->bank = gb->pc < 0x4000 ? gb->mbc_rom0_bank : gb->pc < 0x8000 ? gb->mbc_rom_bank : -1;
    }
    return true;
}

static void quiet(GB_gameboy_t *gb, const char *message, GB_log_attributes_t flags) {}

JNIEXPORT jlong JNICALL Java_music_RomAudio_create(JNIEnv *env, jclass type, jbyteArray rom,
                                                    jint rate, jintArray offsets) {
    int length = (*env)->GetArrayLength(env, rom);
    if (length < 32768 || length > 8388608) return 0;
    Machine *m = calloc(1, sizeof(*m));
    if (!m) return 0;
    m->hit = m->bank = -1;
    jbyte *data = (*env)->GetByteArrayElements(env, rom, NULL);
    if (!data) { free(m); return 0; }
    bool color = (data[0x143] & 0x80) != 0;
    GB_gameboy_t *gb = m->gb = GB_init(GB_alloc(), color ? GB_MODEL_CGB_E : GB_MODEL_DMG_B);
    GB_set_user_data(gb, m);
    GB_set_log_callback(gb, quiet);
    GB_load_rom_from_buffer(gb, (uint8_t *)data, length);
    (*env)->ReleaseByteArrayElements(env, rom, data, JNI_ABORT);
    GB_set_turbo_mode(gb, true, false);
    GB_set_rendering_disabled(gb, true);
    // Post-boot CPU state (Pan Docs, Power-Up Sequence). No BIOS or boot jingle.
    gb->boot_rom_finished = true;
    gb->pc = 0x100;
    gb->sp = 0xfffe;
    gb->af = color ? 0x1180 : (gb->rom[0x14d] ? 0x01b0 : 0x0180);
    gb->bc = color ? 0 : 0x0013;
    gb->de = color ? 0xff56 : 0x00d8;
    gb->hl = color ? 0x000d : 0x014d;
    GB_write_memory(gb, 0xff26, 0x80);
    GB_write_memory(gb, 0xff24, 0x77);
    GB_write_memory(gb, 0xff25, 0xf3);
    GB_write_memory(gb, 0xff47, 0xfc);
    GB_write_memory(gb, 0xff40, 0x91);
    GB_write_memory(gb, 0xff0f, 1);
    m->rate = rate;
    GB_set_sample_rate(gb, rate);
    GB_apu_set_sample_callback(gb, output);
    GB_set_write_memory_callback(gb, apu_write);
    int n = (*env)->GetArrayLength(env, offsets);
    if (n) {
        m->watch = calloc(gb->rom_size, 1);
        jint *array = (*env)->GetIntArrayElements(env, offsets, NULL);
        if (array && m->watch) {
            for (int i=0; i<n; i++) if ((unsigned)array[i] < length) m->watch[array[i]] = 1;
            GB_set_read_memory_callback(gb, observe);
        }
        if (array) (*env)->ReleaseIntArrayElements(env, offsets, array, JNI_ABORT);
    }
    return (jlong)(intptr_t)m;
}

JNIEXPORT jint JNICALL Java_music_RomAudio_render(JNIEnv *env, jclass type, jlong ptr, jshortArray pcm,
                                                   jint mask, jint keys) {
    Machine *m = (Machine *)(intptr_t)ptr;
    m->limit = (*env)->GetArrayLength(env, pcm);
    m->count = 0;
    m->samples = (*env)->GetShortArrayElements(env, pcm, NULL);
    if (!m->samples) return -1;
    GB_set_key_mask(m->gb, keys);
    for (unsigned i=0; i<4; i++) GB_set_channel_muted(m->gb, i, mask & (1 << i));
    // Bound a stalled or malformed program even if no sample callback arrives.
    unsigned budget = 2000000;
    while (m->count < m->limit && budget) { GB_run(m->gb); budget--; }
    (*env)->ReleaseShortArrayElements(env, pcm, m->samples, 0);
    m->samples = NULL;
    return m->count == m->limit ? m->bank : -2;
}

JNIEXPORT jint JNICALL Java_music_RomAudio_observed(JNIEnv *env, jclass type, jlong ptr) {
    return ((Machine *)(intptr_t)ptr)->hit;
}

JNIEXPORT void JNICALL Java_music_RomAudio_destroy(JNIEnv *env, jclass type, jlong ptr) {
    Machine *m = (Machine *)(intptr_t)ptr;
    GB_dealloc(m->gb);
    apu_trace_free(&m->apu);
    free(m->watch);
    free(m);
}

// Loop measurement: from now on, record sound-chip writes (see apu_trace.h and LoopFinder).
JNIEXPORT void JNICALL Java_music_RomAudio_probe(JNIEnv *env, jclass type, jlong ptr) {
    Machine *m = (Machine *)(intptr_t)ptr;
    if (m->probing) return;
    m->probing = true;
    m->base = m->frames;
    apu_trace_init(&m->apu, m->rate > 0 ? (uint64_t)m->rate : 1);
}

// Copies finished bursts (start in µs, fingerprint) and removes them. Returns the number of values.
JNIEXPORT jint JNICALL Java_music_RomAudio_drain(JNIEnv *env, jclass type, jlong ptr, jlongArray out) {
    Machine *m = (Machine *)(intptr_t)ptr;
    jsize cap = (*env)->GetArrayLength(env, out);
    jlong *values = (*env)->GetLongArrayElements(env, out, NULL);
    if (!values) return 0;
    int k = apu_trace_drain(&m->apu, (int64_t *)values, cap);
    (*env)->ReleaseLongArrayElements(env, out, values, 0);
    return k;
}

// Use deterministic power-on RAM so replaying a sequence follows the same path.
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    GB_random_set_enabled(false);
    return JNI_VERSION_1_6;
}

// Session bookmarks are private byte arrays. No filesystem-backed states.
JNIEXPORT jbyteArray JNICALL Java_music_RomAudio_capture(JNIEnv *env, jclass type, jlong ptr) {
    Machine *m = (Machine *)(intptr_t)ptr;
    size_t size = GB_get_save_state_size(m->gb);
    if (!size || size > 1024 * 1024) return NULL;
    jbyteArray state = (*env)->NewByteArray(env, size);
    if (!state) return NULL;
    jbyte *data = (*env)->GetByteArrayElements(env, state, NULL);
    if (!data) return NULL;
    GB_save_state_to_buffer(m->gb, (uint8_t *)data);
    (*env)->ReleaseByteArrayElements(env, state, data, 0);
    return state;
}

JNIEXPORT jboolean JNICALL Java_music_RomAudio_restore(JNIEnv *env, jclass type, jlong ptr, jbyteArray state) {
    Machine *m = (Machine *)(intptr_t)ptr;
    jsize size = (*env)->GetArrayLength(env, state);
    jbyte *data = (*env)->GetByteArrayElements(env, state, NULL);
    if (!data) return JNI_FALSE;
    int result = GB_load_state_from_buffer(m->gb, (uint8_t *)data, size);
    (*env)->ReleaseByteArrayElements(env, state, data, JNI_ABORT);
    return result == 0;
}
