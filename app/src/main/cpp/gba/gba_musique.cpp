/*
 * [GB Flash Player] Musique GBA : moteur MP2K (« Sappy », utilisé par la plupart des jeux GBA du commerce)
 * lu et synthétisé par agbplay (© ipatix, LGPL v3 — https://github.com/ipatix/agbplay, révision a6032f1).
 * Pont inspiré de celui de Smalink (GBMusicTest, module music/agb.cpp). Rien n'est lu sur le disque :
 * tout vient de la copie de la ROM passée par l'appli.
 */
#include "MP2KScanner.hpp"
#include "MP2KContext.hpp"
#include "Rom.hpp"
#include "Xcept.hpp"
#include <algorithm>
#include <cmath>
#include <cstring>
#include <memory>
#include <vector>
#include <atomic>
#include <chrono>
#include <thread>
#include "gba_musique.h"

/* Rom.cpp d'agbplay n'est pas compilé (fichiers, GSF) : seules ces deux fonctions servent */
Rom Rom::LoadFromBufferRef(std::span<uint8_t> bytes) { Rom rom; rom.romData = bytes; return rom; }
bool Rom::IsGsf() const { return false; }

namespace {
struct Engine {
    std::vector<uint8_t> data;
    Rom rom;
    std::vector<MP2KScanner::Result> tables;
    std::unique_ptr<MP2KContext> ctx;
    size_t cursor = 0;
    Engine(const uint8_t *bytes, size_t size) : data(bytes, bytes + size), rom(Rom::LoadFromBufferRef(data)) {
        if (data.size() < 512 || data.size() > 0x2000000) throw Xcept("taille");
        tables = MP2KScanner(rom).Scan(nullptr);
    }
    /* morceau jouable : pistes entre 1 et 16, lecteur existant et assez grand */
    bool playable(const MP2KScanner::Result &t, unsigned id, unsigned *player) const {
        if (id >= t.songTableInfo.count) return false;
        size_t pos = t.songTableInfo.pos + 8 * id;
        if (!rom.ValidPointer(rom.ReadU32(pos))) return false;   /* morceau retiré (trou dans la table) */
        unsigned pl = rom.ReadU8(pos + 4);
        unsigned tracks = rom.ReadU8(rom.ReadAgbPtrToPos(pos));
        if (player) *player = pl;
        return tracks && tracks <= 16 && pl < t.playerTableInfo.size() && t.playerTableInfo[pl].maxTracks >= tracks;
    }
};
int16_t conv(float x) { return std::isfinite(x) ? (int16_t)(std::clamp(x, -1.f, 1.f) * 32767) : 0; }
}

extern "C" int gba_scan(const uint8_t *rom, size_t size, int *values, int *players, int max) {
    try {
        Engine e(rom, size);
        int n = 0;
        for (size_t t = 0; t < e.tables.size() && t < 16; t++)
            for (unsigned i = 0; i < e.tables[t].songTableInfo.count && n < max; i++) {
                unsigned pl;
                if (!e.playable(e.tables[t], i, &pl)) continue;
                values[n] = (int)((t << 16) | i);
                if (players) players[n] = (int)pl;
                n++;
            }
        return n;
    } catch (...) { return -1; }
}

/*
 * Liste des MUSIQUES : la table MP2K mélange musiques et bruitages. Les musiques passent par le lecteur « BGM »,
 * celui dont les morceaux ont le plus de pistes (les bruitages en ont 1 ou 2). Les entrées qui pointent vers le
 * même morceau ne comptent qu'une fois. Chaque morceau est écouté [seconds] s au plus : jingle s'il s'arrête seul
 * avant 12 s ; rien d'audible = écarté. out : 3 entiers par morceau (numéro, jingle, secondes).
 */
extern "C" int gba_list_music(const uint8_t *rom, size_t size, int seconds, int *out, int max,
                              int (*progress)(void *, int, int), void *priv) {
    try {
        Engine e(rom, size);
        if (e.tables.empty()) return 0;
        /* 1) le lecteur BGM de chaque table : moyenne du nombre de pistes la plus haute */
        struct Cand { size_t t; unsigned id; size_t hdr; };
        std::vector<Cand> cands;
        for (size_t t = 0; t < e.tables.size() && t < 16; t++) {
            auto &tb = e.tables[t];
            double sum[32] = {0}; int cnt[32] = {0};
            for (unsigned i = 0; i < tb.songTableInfo.count; i++) {
                unsigned pl; if (!e.playable(tb, i, &pl) || pl >= 32) continue;
                size_t hdr = e.rom.ReadAgbPtrToPos(tb.songTableInfo.pos + 8 * i);
                sum[pl] += e.rom.ReadU8(hdr); cnt[pl]++;   /* playable() a vérifié le pointeur */
            }
            int best = -1; double bm = 0;
            for (int p = 0; p < 32; p++) if (cnt[p] >= 2 && sum[p] / cnt[p] > bm) { bm = sum[p] / cnt[p]; best = p; }
            if (best < 0) continue;
            for (unsigned i = 0; i < tb.songTableInfo.count; i++) {
                unsigned pl; if (!e.playable(tb, i, &pl) || (int)pl != best) continue;
                size_t hdr = e.rom.ReadAgbPtrToPos(tb.songTableInfo.pos + 8 * i);
                bool dup = false; for (auto &c : cands) if (c.hdr == hdr) { dup = true; break; }
                if (!dup) cands.push_back({t, i, hdr});
            }
        }
        /* 2) écoute (synthèse à basse fréquence : on veut seulement savoir quand ça s'arrête), sur plusieurs
         *    cœurs : chaque morceau a son propre contexte, la ROM est seulement lue. Le rappel de progression
         *    (Java) reste sur ce fil-ci. */
        const int rate = 5734;
        struct Res { bool ok = false; bool loud = false; bool ended = false; int sec = 0; };
        std::vector<Res> res(cands.size());
        std::atomic<size_t> next{0}, done{0};
        std::atomic<bool> stop{false};
        auto work = [&]() {
            for (;;) {
                size_t k = next.fetch_add(1);
                if (k >= cands.size() || stop) return;
                try {
                    auto &tb = e.tables[cands[k].t];
                    MP2KContext ctx(rate, -1, e.rom, tb.mp2kSoundMode, AgbplaySoundMode{}, tb.songTableInfo, tb.playerTableInfo);
                    ctx.m4aSongNumStart(cands[k].id);
                    long cnt = 0, lastLoud = -1; bool ended = false;
                    while (cnt < (long)seconds * rate && !stop) {
                        ctx.m4aSoundMain();
                        for (auto &smp : ctx.masterAudioBuffer) {
                            if (std::fabs(smp.left) + std::fabs(smp.right) > 0.01f) lastLoud = cnt;
                            cnt++;
                        }
                        if (ctx.SongEnded()) { ended = true; break; }
                    }
                    res[k].ok = true; res[k].loud = lastLoud >= 0; res[k].ended = ended;
                    res[k].sec = (int)((lastLoud + rate - 1) / rate);
                } catch (...) { }
                done++;
            }
        };
        unsigned nth = std::max(1u, std::min(4u, std::thread::hardware_concurrency()));
        std::vector<std::thread> th;
        for (unsigned w = 0; w < nth; w++) th.emplace_back(work);
        while (done < cands.size() && !stop) {
            if (progress && progress(priv, (int)done.load(), (int)cands.size())) stop = true;
            std::this_thread::sleep_for(std::chrono::milliseconds(100));
        }
        for (auto &t : th) t.join();
        if (stop) return -1;
        int n = 0;
        for (size_t k = 0; k < cands.size() && n < max; k++) {
            if (!res[k].ok || !res[k].loud) continue;
            out[3 * n] = (int)((cands[k].t << 16) | cands[k].id);
            out[3 * n + 1] = res[k].ended && res[k].sec <= 12;
            out[3 * n + 2] = res[k].ended ? res[k].sec : seconds;
            n++;
        }
        return n;
    } catch (...) { return -1; }
}

extern "C" void *gba_open(const uint8_t *rom, size_t size, int value, int rate) {
    try {
        auto e = std::make_unique<Engine>(rom, size);
        auto &t = e->tables.at((size_t)value >> 16);
        unsigned id = value & 0xFFFF;
        if (!e->playable(t, id, nullptr)) return nullptr;
        e->ctx = std::make_unique<MP2KContext>(rate, -1, e->rom, t.mp2kSoundMode, AgbplaySoundMode{}, t.songTableInfo, t.playerTableInfo);
        e->ctx->m4aSongNumStart(id);
        e->cursor = e->ctx->masterAudioBuffer.size();
        return e.release();
    } catch (...) { return nullptr; }
}

/*
 * Durée d'UN tour du morceau (intro + boucle), en millisecondes. agbplay compte les retours de boucle (commande GOTO
 * de la piste 1) : avec 0 boucle autorisée, la fin est signalée au premier GOTO, c'est-à-dire au bout d'un tour.
 * Rendu à basse fréquence, le plus vite possible (rien n'est joué). Retourne 0 si le morceau s'arrête seul (pas de
 * boucle : jingle, fin), -1 si rien trouvé en [max_seconds] s ou en cas d'erreur.
 */
extern "C" long gba_pass_ms(const uint8_t *rom, size_t size, int value, int max_seconds) {
    try {
        Engine e(rom, size);
        auto &t = e.tables.at((size_t)value >> 16);
        unsigned id = value & 0xFFFF;
        if (!e.playable(t, id, nullptr)) return -1;
        const int rate = 5734;
        MP2KContext ctx(rate, 0, e.rom, t.mp2kSoundMode, AgbplaySoundMode{}, t.songTableInfo, t.playerTableInfo);
        ctx.m4aSongNumStart(id);
        long cnt = 0;
        while (cnt < (long)max_seconds * rate) {
            ctx.m4aSoundMain();   /* séquenceur au début de l'image, puis mixage : le GOTO tombe à [cnt] */
            if (ctx.reader.EndReached()) {
                bool playing = false;
                for (size_t p = 0; p < ctx.players.size(); p++) playing |= ctx.m4aMPlayIsPlaying((uint8_t)p);
                return playing ? cnt * 1000 / rate : 0;
            }
            cnt += (long)ctx.masterAudioBuffer.size();
        }
        return -1;
    } catch (...) { return -1; }
}

/* frames stéréo 16 bits ; retourne le nombre écrit (0 = erreur) */
extern "C" long gba_render(void *h, int16_t *out, long frames) {
    try {
        Engine &e = *static_cast<Engine *>(h);
        auto &buf = e.ctx->masterAudioBuffer;
        for (long i = 0; i < frames; i++) {
            if (e.cursor >= buf.size()) { e.ctx->m4aSoundMain(); e.cursor = 0; if (buf.empty()) return i; }
            sample s = buf[e.cursor++];
            out[2 * i] = conv(s.left); out[2 * i + 1] = conv(s.right);
        }
        return frames;
    } catch (...) { return 0; }
}

/* le morceau est-il fini (tous les lecteurs arrêtés) ? */
extern "C" int gba_ended(void *h) {
    try { return static_cast<Engine *>(h)->ctx->SongEnded() ? 1 : 0; } catch (...) { return 1; }
}

extern "C" void gba_close(void *h) { delete static_cast<Engine *>(h); }
