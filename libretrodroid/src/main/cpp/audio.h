/*
 *     Copyright (C) 2019  Filippo Scognamiglio
 *     Modified in 2026 for GB Flash Player by AlanPradet (see libretrodroid/MODIFICATIONS.md).
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

#ifndef LIBRETRODROID_AUDIO_H
#define LIBRETRODROID_AUDIO_H

#include <array>
#include <unistd.h>
#include <oboe/Oboe.h>
#include <oboe/FifoBuffer.h>

#include "resamplers/linearresampler.h"
#include "gbflashplayer_sinc_resampler.h"

namespace libretrodroid {

class Audio: public oboe::AudioStreamDataCallback, oboe::AudioStreamErrorCallback {
private:
    struct AudioLatencySettings {
        unsigned bufferSizeInVideoFrames;
        bool useLowLatencyStream;
    };

    // [GB Flash Player] 8 -> 12 images de réserve (~200 ms max, ~100 ms en moyenne) : absorbe les à-coups
    // d'affichage du téléphone / de la TV sans trou ni perte de son.
    const AudioLatencySettings DEFAULT_LATENCY_SETTINGS { 12, false };
    const AudioLatencySettings LOW_LATENCY_SETTINGS { 4, true };

public:
    Audio(int32_t sampleRate, double refreshRate, bool preferLowLatencyAudio);
    ~Audio() override = default;

    void start();
    void stop();

    oboe::DataCallbackResult onAudioReady(
        oboe::AudioStream *oboeStream,
        void *audioData,
        int32_t numFrames
    ) override;

    void onErrorAfterClose(oboe::AudioStream *oldStream, oboe::Result result) override;

public:
    void write(const int16_t *data, size_t frames);
    void setPlaybackSpeed(const double newPlaybackSpeed);
    std::string statsText();                  // [GB Flash Player] état du son, affiché dans le menu de l'émulateur

private:
    static int32_t roundToEven(int32_t x);
    double computeDynamicBufferConversionFactor(double dt);
    int32_t computeAudioBufferSize();
    bool initializeStream();
    std::unique_ptr<Audio::AudioLatencySettings> findBestLatencySettings(bool preferLowLatencyAudio);
    double computeMaximumLatency() const;

private:
    const double kp = 0.006;
    const double ki = 0.00002;
    const double maxp = 0.003;
    const double maxi = 0.02;

    LinearResampler resampler;
    std::unique_ptr<oboe::FifoBuffer> fifoBuffer = nullptr;
    std::unique_ptr<int16_t[]> temporaryAudioBuffer = nullptr;
    int32_t temporaryAudioBufferFrames = 0;   // [GB Flash Player] capacité en frames stéréo
    static constexpr int32_t TEMP_BUFFER_MULTIPLIER = 8;   // [GB Flash Player] marge pour le turbo / fréquences élevées

    oboe::ManagedStream stream = nullptr;
    std::unique_ptr<oboe::LatencyTuner> latencyTuner = nullptr;

    bool startRequested = false;
    int32_t inputSampleRate;
    double contentRefreshRate = 60.0;

    double baseConversionFactor = 1.0;

    double framesToSubmit = 0.0;
    double resamplePhase = 0.0;               // [GB Flash Player] position fractionnaire entre deux rappels
    int16_t previousFrame[2] = {0, 0};        // [GB Flash Player] dernier échantillon stéréo du rappel précédent
    GbFlashPlayerSincResampler sincResampler;          // [GB Flash Player] filtre anti-repliement (cœurs à fréquence élevée)
    bool usingSinc = false;
    static constexpr float HIGH_RATE_CORE_GAIN = 0.5f;   // [GB Flash Player] -6 dB pour mGBA (voir audio.cpp)
    // [GB Flash Player] Coupure des aigus pour mGBA : 11 kHz = son plus rond (TEST). Retour à la v8 : 16000.0
    static constexpr double HIGH_RATE_CORE_CUTOFF_HZ = 11000.0;
public:
    // [GB Flash Player] true = coupure 11 kHz + limiteur aussi pour les cœurs « normaux » (Gambatte : GB / GBC).
    // Réglé par l'application avant chaque jeu (false pour la GBA, dont le son est déjà propre).
    // Le mode Super Game Boy (mGBA, fréquence élevée) est toujours filtré.
    static std::atomic<bool> filterForAllCores;
private:

    // [GB Flash Player] Débit RÉEL du cœur, mesuré. Certains cœurs annoncent une fréquence fausse : mGBA en
    // Super Game Boy annonce 131072 Hz mais produit 2,41 % de plus (son cadencé sur l'horloge SGB),
    // au-delà de ce que le régulateur peut rattraper (2,3 %) -> débordements -> sautes du son.
    std::atomic<int64_t> measuredWrittenFrames {0};
    std::atomic<bool> measureResetRequested {true};
    std::chrono::steady_clock::time_point measureStart;
    double measuredRateFactor = 1.0;          // débit réel / débit annoncé (1.0 tant que non mesuré)
    bool measuredRateValid = false;
    void updateMeasuredRate();

    // [GB Flash Player] Totaux depuis le lancement du jeu (affichés dans le menu)
    std::atomic<int64_t> totalUnderrun {0};
    std::atomic<int64_t> totalDropped {0};
    std::atomic<int64_t> totalOutputFrames {0};
    std::atomic<int64_t> underrunEvents {0};  // nombre de rappels avec au moins un trou
    std::atomic<int64_t> dropEvents {0};      // nombre d'écritures avec au moins une perte
    std::atomic<int32_t> lastFillPercent {0};
    std::atomic<bool> warmupDone {false};
    std::atomic<double> callbackTimeSumMs {0.0};
    std::atomic<double> callbackTimeMaxMs {0.0};
    std::atomic<double> lastCallbackBudgetMs {0.0};
    std::atomic<int64_t> callbackCount {0};
    int32_t xrunsAtWarmup = 0;     // [GB Flash Player] compteurs remis à zéro après les 5 premières secondes
    std::atomic<double> lastConversion {0.0};

    // [GB Flash Player] Diagnostic (logcat, tag GBFlashPlayer_AUDIO) : trous et pertes dans le tampon audio
    std::atomic<int64_t> diagDropped {0};     // échantillons jetés : tampon plein à l'écriture
    std::atomic<int64_t> diagMaxWrite {0};    // plus gros paquet reçu du cœur en une fois
    int64_t diagUnderrun = 0;                 // échantillons manquants : tampon vide à la lecture
    int32_t diagMinFill = INT32_MAX;
    int32_t diagMaxFill = 0;
    int64_t diagOutputFrames = 0;
    double errorIntegral = 0.0;

    double playbackSpeed = 1.0;

    std::unique_ptr<AudioLatencySettings> audioLatencySettings;
};

} // namespace libretrodroid

#endif //LIBRETRODROID_AUDIO_H
