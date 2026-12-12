// [GB Flash Player] Rééchantillonneur sinc fenêtré (Blackman), continu d'un rappel audio à l'autre.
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

class GbFlashPlayerSincResampler {
public:
    static constexpr int ZEROS = 12;          // passages par zéro de chaque côté (qualité du filtre)
    static constexpr int RES = 512;           // finesse de la table

    GbFlashPlayerSincResampler() {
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
        // Coefficients précalculés (polyphase) : reconstruits seulement si la coupure bouge de plus de 3 %
        // (turbo, changement de cœur). Les petites corrections de vitesse du régulateur n'y touchent pas.
        if (builtCutoff <= 0.0 || std::fabs(c - builtCutoff) / builtCutoff > 0.03) buildPolyphase(c);

        // Frames d'entrée nécessaires jusqu'à la dernière sortie (+ demi-largeur du filtre)
        const double lastPosition = position + (outFrames - 1) * step;
        int32_t needed = (int32_t) std::floor(lastPosition) + halfTaps + 1 - historyFrames;
        if (needed > 0) {
            needed = std::min(needed, maxRead);
            if ((int32_t) scratch.size() < needed * 2) scratch.resize(needed * 2);
            read(scratch.data(), needed);
            history.resize((size_t) (historyFrames + needed) * 2);
            for (int32_t i = 0; i < needed * 2; i++) history[(size_t) historyFrames * 2 + i] = scratch[i];
            historyFrames += needed;
        }

        const int32_t taps = halfTaps * 2;
        for (int32_t k = 0; k < outFrames; k++) {
            const double p = position + k * step;
            const int32_t base = (int32_t) std::floor(p);
            const int32_t phase = (int32_t) std::lround((p - base) * PHASES);   // 0..PHASES
            const float *coef = &polyphase[(size_t) phase * taps];
            const int32_t first = base - halfTaps + 1;                         // 1er échantillon utilisé
            float left = 0.0f, right = 0.0f;
            int32_t j0 = std::max(0, -first);                                  // démarrage : pas d'historique
            int32_t j1 = std::min(taps, historyFrames - first);
            const float *h = history.data() + (size_t) (first + j0) * 2;
            int32_t j = j0;
            float l1 = 0.0f, r1 = 0.0f;
            for (; j + 1 < j1; j += 2, h += 4) {          // deux taps par tour : calculs indépendants
                left += h[0] * coef[j];
                right += h[1] * coef[j];
                l1 += h[2] * coef[j + 1];
                r1 += h[3] * coef[j + 1];
            }
            for (; j < j1; j++, h += 2) {
                left += h[0] * coef[j];
                right += h[1] * coef[j];
            }
            left += l1;
            right += r1;
            left = softLimit(left * gain);
            right = softLimit(right * gain);
            *out++ = (int16_t) std::clamp(std::lround(left), -32768L, 32767L);
            *out++ = (int16_t) std::clamp(std::lround(right), -32768L, 32767L);
        }

        // On avance et on oublie ce qui ne servira plus
        position += outFrames * step;
        int32_t discard = (int32_t) std::floor(position) - halfTaps;
        discard = std::min(discard, historyFrames);
        if (discard > 0) {
            std::memmove(history.data(), history.data() + (size_t) discard * 2,
                         (size_t) (historyFrames - discard) * 2 * sizeof(float));
            historyFrames -= discard;
            history.resize((size_t) historyFrames * 2);
            position -= discard;
        }
    }

    // [GB Flash Player] Limiteur très doux : rien ne change sous 75 % du maximum ; au-dessus, les pics sont arrondis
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
    static constexpr int PHASES = 256;
    static constexpr int32_t MAX_HALF_TAPS = 72;   // ~ longueur en vitesse normale pour mGBA (128 kHz, coupure 11 kHz)        // positions fractionnaires précalculées (erreur < 1/512 échantillon)

    /** Table polyphase : pour chaque phase, [2 * halfTaps] coefficients normalisés (somme = 1). */
    void buildPolyphase(double c) {
        builtCutoff = c;
        // Longueur plafonnée : en turbo (fréquence d'entrée doublée) le filtre serait 2x plus long, trop lourd
        // pour les petits processeurs. Au-delà du plafond, le filtre est simplement un peu moins raide.
        halfTaps = std::min((int32_t) std::ceil(ZEROS / c), MAX_HALF_TAPS);
        const double zeros = std::min((double) ZEROS, halfTaps * c);   // passages par zéro réellement couverts
        const int32_t taps = halfTaps * 2;
        polyphase.assign((size_t) (PHASES + 1) * taps, 0.0f);
        for (int32_t ph = 0; ph <= PHASES; ph++) {
            const double frac = (double) ph / PHASES;
            double sum = 0.0;
            float *row = &polyphase[(size_t) ph * taps];
            for (int32_t j = 0; j < taps; j++) {
                // échantillon (base - halfTaps + 1 + j), sortie en (base + frac)
                double u = std::fabs((double) (j - halfTaps + 1) - frac) * c;   // en passages par zéro
                float w = 0.0f;
                if (u < zeros) {
                    double sinc = u < 1e-9 ? 1.0 : std::sin(M_PI * u) / (M_PI * u);
                    double x = u / zeros;
                    w = (float) (sinc * (0.42 + 0.5 * std::cos(M_PI * x) + 0.08 * std::cos(2.0 * M_PI * x)));
                }
                row[j] = w;
                sum += w;
            }
            if (sum > 1e-9) for (int32_t j = 0; j < taps; j++) row[j] = (float) (row[j] / sum);
        }
    }

    std::vector<float> polyphase;
    double builtCutoff = 0.0;
    int32_t halfTaps = 1;
    std::vector<float> table;
    std::vector<float> history;               // frames d'entrée stéréo entrelacées
    std::vector<int16_t> scratch;
    int32_t historyFrames = 0;
    double position = 0.0;                    // position de la prochaine sortie dans [history]
};

} // namespace libretrodroid
