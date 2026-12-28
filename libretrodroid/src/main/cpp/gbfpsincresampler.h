// [GBFP] Rééchantillonneur sinc fenêtré (Blackman), continu d'un rappel audio à l'autre.
//
// Utilisé quand le cœur produit PLUS d'échantillons que la sortie (ex. mGBA en Game Boy / Super Game Boy :
// ~128 kHz -> 48 kHz). L'interpolation linéaire d'origine ne filtre pas : les harmoniques des ondes carrées
// de la Game Boy au-dessus de 24 kHz se replient dans l'audible (grésillement, son « saturé » et trop aigu).
// Ici, un vrai filtre passe-bas coupe vers 16 kHz (même bande que Gambatte) avant la décimation.
#pragma once

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <vector>

namespace libretrodroid {

class GbfpSincResampler {
public:
    static constexpr int ZEROS = 12;          // passages par zéro de chaque côté (qualité du filtre)
    static constexpr int RES = 512;           // finesse de la table

    GbfpSincResampler() {
        table.resize(ZEROS * RES + 2);
        for (int i = 0; i < (int) table.size(); i++) {
            double u = (double) i / RES;                       // distance en « passages par zéro »
            double sinc = u < 1e-9 ? 1.0 : std::sin(M_PI * u) / (M_PI * u);
            double x = std::min(u / ZEROS, 1.0);               // 0 au centre .. 1 au bord
            double w = 0.42 + 0.5 * std::cos(M_PI * x) + 0.08 * std::cos(2.0 * M_PI * x);  // Blackman
            table[i] = (float) (sinc * w);
        }
        table[ZEROS * RES] = 0.0f;
        table[ZEROS * RES + 1] = 0.0f;
    }

    void reset() {
        history.clear();
        historyFrames = 0;
        position = 0.0;
    }

    /**
     * Produit [outFrames] frames stéréo dans [out].
     * [step] = frames d'entrée par frame de sortie, [cutoff] = coupure en fraction de la fréquence d'ENTRÉE
     * (0..0.5), [gain] = volume appliqué (1 = inchangé). [read](int16_t* dst, int frames) doit remplir exactement [frames] frames stéréo (zéros si vide)
     * et ne jamais en demander plus que [maxRead].
     */
    template <typename Reader>
    void process(int16_t *out, int32_t outFrames, double step, double cutoff, float gain, int32_t maxRead, Reader read) {
        const double c = std::clamp(cutoff * 2.0, 0.01, 1.0);  // coupure relative au Nyquist d'entrée
        const double halfWidth = ZEROS / c;                    // demi-largeur du filtre en frames d'entrée

        // Frames d'entrée nécessaires jusqu'à la dernière sortie (+ demi-largeur du filtre)
        const double lastPosition = position + (outFrames - 1) * step;
        int32_t needed = (int32_t) std::ceil(lastPosition + halfWidth) + 1 - historyFrames;
        if (needed > 0) {
            needed = std::min(needed, maxRead);
            if ((int32_t) scratch.size() < needed * 2) scratch.resize(needed * 2);
            read(scratch.data(), needed);
            history.resize((size_t) (historyFrames + needed) * 2);
            for (int32_t i = 0; i < needed * 2; i++) history[(size_t) historyFrames * 2 + i] = scratch[i];
            historyFrames += needed;
        }

        const float scale = (float) (c * RES);
        for (int32_t k = 0; k < outFrames; k++) {
            const double p = position + k * step;
            int32_t first = std::max((int32_t) std::ceil(p - halfWidth), 0);
            int32_t last = std::min((int32_t) std::floor(p + halfWidth), historyFrames - 1);
            float left = 0.0f, right = 0.0f, weightSum = 0.0f;
            for (int32_t i = first; i <= last; i++) {
                float t = (float) std::fabs(i - p) * scale;
                int32_t idx = (int32_t) t;
                if (idx >= ZEROS * RES) continue;
                float frac = t - idx;
                float w = table[idx] + (table[idx + 1] - table[idx]) * frac;
                left += history[(size_t) i * 2] * w;
                right += history[(size_t) i * 2 + 1] * w;
                weightSum += w;
            }
            if (weightSum > 1e-6f) { left /= weightSum; right /= weightSum; }
            left = softLimit(left * gain);
            right = softLimit(right * gain);
            *out++ = (int16_t) std::clamp(std::lround(left), -32768L, 32767L);
            *out++ = (int16_t) std::clamp(std::lround(right), -32768L, 32767L);
        }

        // On avance et on oublie ce qui ne servira plus
        position += outFrames * step;
        int32_t discard = (int32_t) std::floor(position - halfWidth) - 1;
        discard = std::min(discard, historyFrames);
        if (discard > 0) {
            std::memmove(history.data(), history.data() + (size_t) discard * 2,
                         (size_t) (historyFrames - discard) * 2 * sizeof(float));
            historyFrames -= discard;
            history.resize((size_t) historyFrames * 2);
            position -= discard;
        }
    }

    // [GBFP] Limiteur très doux : rien ne change sous 75 % du maximum ; au-dessus, les pics sont arrondis
    // progressivement (courbe tanh) au lieu d'être coupés net. Il n'atteint jamais l'écrêtage brutal.
    static constexpr float LIMIT_THRESHOLD = 0.75f * 32767.0f;
    static float softLimit(float x) {
        float a = std::fabs(x);
        if (a <= LIMIT_THRESHOLD) return x;
        const float room = 32767.0f - LIMIT_THRESHOLD;
        float y = LIMIT_THRESHOLD + room * std::tanh((a - LIMIT_THRESHOLD) / room);
        return x < 0.0f ? -y : y;
    }

private:
    std::vector<float> table;
    std::vector<float> history;               // frames d'entrée stéréo entrelacées
    std::vector<int16_t> scratch;
    int32_t historyFrames = 0;
    double position = 0.0;                    // position de la prochaine sortie dans [history]
};

} // namespace libretrodroid
