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

#include "log.h"

#include "audio.h"
#include "gbflashplayer_sinc_resampler.h"
#include <cmath>
#include <memory>
#include <algorithm>

namespace libretrodroid {

std::atomic<bool> Audio::filterForAllCores {true};   // [GB Flash Player]

Audio::Audio(int32_t sampleRate, double refreshRate, bool preferLowLatencyAudio) {
    LOGI("Audio initialization has been called with input sample rate %d", sampleRate);

    contentRefreshRate = refreshRate;
    inputSampleRate = sampleRate;
    audioLatencySettings = findBestLatencySettings(preferLowLatencyAudio);
    initializeStream();
}

bool Audio::initializeStream() {
    LOGI("Using low latency stream: %d", audioLatencySettings->useLowLatencyStream);

    int32_t audioBufferSize = computeAudioBufferSize();

    oboe::AudioStreamBuilder builder;
    builder.setChannelCount(2);
    builder.setDirection(oboe::Direction::Output);
    builder.setFormat(oboe::AudioFormat::I16);
    builder.setDataCallback(this);
    builder.setErrorCallback(this);

    if (audioLatencySettings->useLowLatencyStream) {
        builder.setPerformanceMode(oboe::PerformanceMode::LowLatency);
    } else {
        // [GB Flash Player] L'original demandait audioBufferSize / 10 frames de SORTIE par rappel, une valeur calculée
        // à partir de la fréquence d'ENTRÉE. Avec mGBA (128 kHz en entrée), chaque rappel vidait ~56 % de
        // la file d'un coup alors qu'elle vise 50 % de remplissage -> trous en permanence (craquements).
        // On demande désormais 1/8 de la latence en temps réel (~16 ms), quelle que soit la fréquence du cœur.
        builder.setFramesPerCallback(roundToEven((int32_t) (computeMaximumLatency() * 48.0 / 8.0)));
    }

    oboe::Result result = builder.openManagedStream(stream);
    if (result == oboe::Result::OK) {
        baseConversionFactor = (double) inputSampleRate / stream->getSampleRate();
        fifoBuffer = std::make_unique<oboe::FifoBuffer>(2, audioBufferSize);
        // [GB Flash Player] L'original allouait audioBufferSize int16 seulement. mGBA sort le son GB/SGB à 131072 Hz :
        // en turbo x2, un rappel Oboe peut demander plus que ça -> écriture hors du tampon -> plantage.
        temporaryAudioBufferFrames = (audioBufferSize / 2) * TEMP_BUFFER_MULTIPLIER;
        temporaryAudioBuffer = std::unique_ptr<int16_t[]>(new int16_t[temporaryAudioBufferFrames * 2]);
        latencyTuner = std::make_unique<oboe::LatencyTuner>(*stream);
        return true;
    } else {
        LOGE("Failed to create stream. Error: %s", oboe::convertToText(result));
        stream = nullptr;
        latencyTuner = nullptr;
        return false;
    }
}

std::unique_ptr<Audio::AudioLatencySettings> Audio::findBestLatencySettings(bool preferLowLatencyAudio) {
    if (oboe::AudioStreamBuilder::isAAudioRecommended() && preferLowLatencyAudio) {
        return std::make_unique<AudioLatencySettings>(LOW_LATENCY_SETTINGS);
    } else {
        return std::make_unique<AudioLatencySettings>(DEFAULT_LATENCY_SETTINGS);
    }
}

int32_t Audio::computeAudioBufferSize() {
    double maxLatency = computeMaximumLatency();
    LOGI("Average audio latency set to: %f ms", maxLatency * 0.5);
    double sampleRateDivisor = 500.0 / maxLatency;
    return roundToEven(inputSampleRate / sampleRateDivisor);
}

double Audio::computeMaximumLatency() const {
    double maxLatency = (audioLatencySettings->bufferSizeInVideoFrames / contentRefreshRate) * 1000;
    return std::max(maxLatency, 32.0);
}

void Audio::start() {
    // [GB Flash Player] Repartir d'un régulateur neutre après une pause (sinon il garde la dérive accumulée)
    errorIntegral = 0.0;
    framesToSubmit = 0.0;
    resamplePhase = 0.0;
    sincResampler.reset();                    // [GB Flash Player]
    measureResetRequested = true;             // [GB Flash Player] nouvelle fenêtre de mesure après une pause
    startRequested = true;
    if (stream != nullptr)
        stream->requestStart();
}

void Audio::stop() {
    startRequested = false;
    if (stream != nullptr)
        stream->requestStop();
}

void Audio::write(const int16_t *data, size_t frames) {
    // [GB Flash Player] Diagnostic : write() renvoie ce qui a vraiment été stocké
    int32_t requested = (int32_t) (frames * 2);
    int32_t written = fifoBuffer->write(data, requested);
    if (written < requested) {
        diagDropped += (requested - written);
        totalDropped += (requested - written);
        dropEvents++;
    }
    measuredWrittenFrames += (int64_t) frames;   // [GB Flash Player] tout ce que le cœur produit, même si jeté
    if (requested > diagMaxWrite) diagMaxWrite = requested;
}

void Audio::setPlaybackSpeed(const double newPlaybackSpeed) {
    if (newPlaybackSpeed != playbackSpeed) measureResetRequested = true;   // [GB Flash Player] turbo on/off : remesurer
    playbackSpeed = newPlaybackSpeed;
}

oboe::DataCallbackResult Audio::onAudioReady(oboe::AudioStream *oboeStream, void *audioData, int32_t numFrames) {
    const auto callbackStart = std::chrono::steady_clock::now();   // [GB Flash Player] temps de calcul
    double dynamicBufferFactor = computeDynamicBufferConversionFactor(0.001 * numFrames);
    updateMeasuredRate();   // [GB Flash Player]
    double finalConversionFactor = baseConversionFactor * measuredRateFactor * dynamicBufferFactor * playbackSpeed;

    // [GB Flash Player] Rééchantillonnage linéaire CONTINU d'un rappel à l'autre.
    // L'original traitait chaque bloc Oboe isolément : à chaque frontière de bloc la position de lecture
    // repartait de zéro (décalage d'une fraction d'échantillon + dernier échantillon répété), soit un petit
    // « clic » plusieurs fois par seconde, très audible avec le son à 131072 Hz de mGBA en Super Game Boy.
    // Ici on garde la phase fractionnaire et le dernier échantillon du bloc précédent.
    const double step = finalConversionFactor;           // échantillons d'entrée par échantillon de sortie
    // [GB Flash Player] Lecture dans la file (zéros si vide) + compteurs du diagnostic
    auto readInput = [&](int16_t *dst, int32_t frames) {
        int32_t fill = (int32_t) fifoBuffer->getFullFramesAvailable();
        diagMinFill = std::min(diagMinFill, fill);
        diagMaxFill = std::max(diagMaxFill, fill);
        int32_t got = fifoBuffer->readNow(dst, frames * 2);
        if (got < frames * 2) {
            diagUnderrun += (frames * 2 - std::max(got, 0));
            totalUnderrun += (frames * 2 - std::max(got, 0));
            underrunEvents++;
        }
        lastFillPercent = (int32_t) (100.0 * fill / std::max(1, (int) fifoBuffer->getBufferCapacityInFrames()));
    };

    // [GB Flash Player] Le cœur produit-il plus d'échantillons que la sortie, hors turbo ? (mGBA en GB/SGB : oui)
    const bool highRateCore = (step / std::max(playbackSpeed, 1.0)) > 1.05;
    if (filterForAllCores || highRateCore) {
        // [GB Flash Player] Le cœur envoie plus d'échantillons que la sortie (mGBA : ~128 kHz -> 48 kHz) :
        // filtre sinc anti-repliement, coupure ~16 kHz (même bande que Gambatte).
        if (!usingSinc) { sincResampler.reset(); usingSinc = true; }
        const int32_t outRate = std::max(1, (int32_t) oboeStream->getSampleRate());
        const double cutoff = std::min(HIGH_RATE_CORE_CUTOFF_HZ, 0.45 * outRate) / (step * outRate);
        // Volume -6 dB : mGBA sort le son Game Boy au maximum de l'échelle numérique (bien plus fort que
        // Gambatte). Sans marge, le léger dépassement du filtre sur les fronts des ondes carrées était
        // écrêté -> son saturé. À moitié d'amplitude : niveau proche de Gambatte et plus d'écrêtage.
        // Tous les jeux : coupure à 11 kHz + limiteur doux. Baisse de volume -6 dB seulement pour mGBA en GB/SGB.
        sincResampler.process(reinterpret_cast<int16_t *>(audioData), numFrames, step, cutoff,
                              highRateCore ? HIGH_RATE_CORE_GAIN : 1.0f, temporaryAudioBufferFrames, readInput);
    } else {
        // Rééchantillonnage linéaire continu (Gambatte ~32 kHz -> 48 kHz : inchangé)
        if (usingSinc) { usingSinc = false; resamplePhase = 0.0; }
        const double endPosition = resamplePhase + numFrames * step;
        int32_t inputFrames = std::clamp((int32_t) std::floor(endPosition), 0, temporaryAudioBufferFrames);

        const int16_t *input = temporaryAudioBuffer.get();
        if (inputFrames > 0) readInput(temporaryAudioBuffer.get(), inputFrames);

        // Échantillon d'indice i : 0 = dernier du bloc précédent, 1..inputFrames = bloc courant
        auto sampleAt = [&](int32_t i, int32_t channel) -> float {
            if (i <= 0 || inputFrames == 0) return previousFrame[channel];
            if (i > inputFrames) i = inputFrames;
            return input[(i - 1) * 2 + channel];
        };

        auto outputArray = reinterpret_cast<int16_t *>(audioData);
        double position = resamplePhase;
        for (int32_t k = 0; k < numFrames; k++) {
            auto index = (int32_t) position;
            float fraction = (float) (position - index);
            for (int32_t channel = 0; channel < 2; channel++) {
                float a = sampleAt(index, channel);
                float b = sampleAt(index + 1, channel);
                float value = a + (b - a) * fraction;
                *outputArray++ = (int16_t) std::clamp(std::lround(value), -32768L, 32767L);
            }
            position += step;
        }

        if (inputFrames > 0) {
            previousFrame[0] = input[(inputFrames - 1) * 2];
            previousFrame[1] = input[(inputFrames - 1) * 2 + 1];
        }
        resamplePhase = endPosition - inputFrames;
        if (resamplePhase < 0.0 || resamplePhase >= 1.0) {
            resamplePhase = endPosition - std::floor(endPosition);   // tampon plafonné : on resynchronise
        }
    }

    // [GB Flash Player] Compteurs internes (état du son)
    diagOutputFrames += numFrames;
    totalOutputFrames += numFrames;
    // [GB Flash Player] Le démarrage (chargement, première mesure du débit) n'est pas compté dans le diagnostic
    if (!warmupDone && totalOutputFrames >= (int64_t) stream->getSampleRate() * 5) {
        warmupDone = true;
        underrunEvents = 0; dropEvents = 0; totalUnderrun = 0; totalDropped = 0;
        auto xr = oboeStream->getXRunCount();
        xrunsAtWarmup = xr ? xr.value() : 0;
    }
    lastConversion = finalConversionFactor;
    latencyTuner->tune();

    // [GB Flash Player] Diagnostic : temps de calcul de ce bloc comparé à sa durée de lecture
    if (warmupDone) {
        double ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - callbackStart).count();
        double budget = 1000.0 * numFrames / std::max(1, (int32_t) oboeStream->getSampleRate());
        callbackTimeSumMs.store(callbackTimeSumMs.load() + ms);   // un seul écrivain : le fil audio
        callbackCount++;
        if (ms > callbackTimeMaxMs) callbackTimeMaxMs = ms;
        lastCallbackBudgetMs = budget;
    }
    return oboe::DataCallbackResult::Continue;
}

// [GB Flash Player] Résumé lisible pour le menu de l'émulateur (Logcat filtré sur certains téléphones)
std::string Audio::statsText() {
    int32_t outRate = stream != nullptr ? stream->getSampleRate() : 0;
    double seconds = outRate > 0 ? (double) totalOutputFrames.load() / outRate : 0.0;
    char text[512];
    snprintf(text, sizeof(text),
             "Son GB Flash Player v14 (filtre rapide, -O2) (11 kHz + limiteur : GB, GBC, SGB)\n"
             "Durée de jeu mesurée : %.0f s (compteurs : hors 5 premières s)\n"
             "Entrée %d Hz -> sortie %d Hz\n"
             "Débit réel / annoncé : %.4f%s\n"
             "Trous (tampon vide) : %lld fois\n"
             "Pertes (tampon plein) : %lld fois\n"
             "Remplissage du tampon : %d %%\n"
             "Rapport de conversion : %.4f",
             seconds, inputSampleRate, outRate,
             measuredRateFactor, measuredRateValid ? "" : " (pas encore mesuré)",
             (long long) underrunEvents.load(), (long long) dropEvents.load(),
             lastFillPercent.load(), lastConversion.load());
    // Blocs ratés par la sortie audio d'Android + temps de calcul par bloc
    int32_t xruns = -1;
    if (stream != nullptr) { auto xr = stream->getXRunCount(); if (xr) xruns = xr.value() - xrunsAtWarmup; }
    int64_t n = callbackCount.load();
    char extra[256];
    snprintf(extra, sizeof(extra),
             "\nBlocs ratés par la sortie Android : %s\n"
             "Calcul par bloc : moyen %.2f ms, max %.2f ms (budget %.1f ms)",
             xruns < 0 ? "non mesurable" : std::to_string(xruns).c_str(),
             n > 0 ? callbackTimeSumMs.load() / n : 0.0, callbackTimeMaxMs.load(), lastCallbackBudgetMs.load());
    return std::string(text) + extra;
}

// [GB Flash Player] Mesure du débit réel du cœur sur des fenêtres de 2 s, lissée. Le régulateur PI ne corrige
// ensuite plus qu'un écart minime (au lieu de saturer quand le cœur annonce une fréquence fausse).
void Audio::updateMeasuredRate() {
    auto now = std::chrono::steady_clock::now();
    if (measureResetRequested.exchange(false)) {
        measuredWrittenFrames = 0;
        measureStart = now;
        return;
    }
    double elapsed = std::chrono::duration<double>(now - measureStart).count();
    if (elapsed < 2.0) return;

    double produced = (double) measuredWrittenFrames.exchange(0);
    measureStart = now;
    double expected = (double) inputSampleRate * playbackSpeed * elapsed;
    if (expected <= 0.0 || produced <= 0.0) return;

    double ratio = produced / expected;
    // Hors de ±10 % : fenêtre anormale (chargement, gel, appli en arrière-plan) -> ignorée
    if (ratio < 0.90 || ratio > 1.10) return;

    if (!measuredRateValid) {
        measuredRateFactor = ratio;
        measuredRateValid = true;
    } else {
        measuredRateFactor += (ratio - measuredRateFactor) * 0.25;
    }

}

// To prevent audio buffer overruns or underruns we set up a PI controller. The idea is to run the
// audio slower when the buffer is empty and faster when it's full.
double Audio::computeDynamicBufferConversionFactor(double dt) {
    double framesCapacityInBuffer = fifoBuffer->getBufferCapacityInFrames();
    double framesAvailableInBuffer = fifoBuffer->getFullFramesAvailable();

    // Error is represented by normalized distance to half buffer utilization. Range [-1.0, 1.0]
    double errorMeasure = (framesCapacityInBuffer - 2.0f * framesAvailableInBuffer) / framesCapacityInBuffer;

    errorIntegral += errorMeasure * dt;
    // [GB Flash Player] Anti-emballement : l'intégrale ne dépasse jamais ce qui sature déjà la correction.
    // Sans ça, si le son tourne sans émulation (menu ouvert), elle grimpe sans limite et met
    // ensuite de longues minutes à redescendre -> tampon qui déborde -> clics après le menu.
    errorIntegral = std::clamp(errorIntegral, -maxi / ki, maxi / ki);

    // Wikipedia states that human ear resolution is around 3.6 Hz within the octave of 1000–2000 Hz.
    // This changes continuously, so we should try to keep it a very low value.
    double proportionalAdjustment = std::clamp(kp * errorMeasure, -maxp, maxp);

    // Ki is a lot lower, so it's safe if it exceeds the ear threshold. Hopefully convergence will
    // be slow enough to be not perceptible. We need to battle test this value.
    double integralAdjustment = std::clamp(ki * errorIntegral, -maxi, maxi);

    double finalAdjustment = proportionalAdjustment + integralAdjustment;

    LOGD("Audio speed adjustments (p: %f) (i: %f)", proportionalAdjustment, integralAdjustment);

    return 1.0 - (finalAdjustment);
}

int32_t Audio::roundToEven(int32_t x) {
    return (x / 2) * 2;
}

void Audio::onErrorAfterClose(oboe::AudioStream* oldStream, oboe::Result result) {
    AudioStreamErrorCallback::onErrorAfterClose(oldStream, result);
    LOGI("Stream error in oboe::onErrorAfterClose %s", oboe::convertToText(result));

    if (result != oboe::Result::ErrorDisconnected)
        return;

    initializeStream();
    if (startRequested) {
        start();
    }
}

} //namespace libretrodroid
