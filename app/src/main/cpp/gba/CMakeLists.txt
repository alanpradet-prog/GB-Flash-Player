# [GB Flash Player] Musique GBA : moteur MP2K (« Sappy ») lu et synthétisé par agbplay (© ipatix, LGPL v3,
# https://github.com/ipatix/agbplay révision a6032f1 ; 2 retouches, voir LISEZMOI.md) + fmt (© Victor Zverovich,
# licence MIT). Bibliothèque séparée (libgbfpgba.so) : elle peut être remplacée comme le demande la LGPL.
add_library(gbfpgba SHARED
    gba_jni.cpp
    gba_musique.cpp
    fmt/src/format.cc
    agbplay/CGBPatterns.cpp
    agbplay/Debug.cpp
    agbplay/LoudnessCalculator.cpp
    agbplay/MP2KChn.cpp
    agbplay/MP2KChnPCM.cpp
    agbplay/MP2KChnPSG.cpp
    agbplay/MP2KContext.cpp
    agbplay/MP2KPlayer.cpp
    agbplay/MP2KScanner.cpp
    agbplay/MP2KTrack.cpp
    agbplay/Resampler.cpp
    agbplay/ReverbEffect.cpp
    agbplay/SequenceReader.cpp
    agbplay/SoundMixer.cpp
    agbplay/Types.cpp
    agbplay/Xcept.cpp
)
target_compile_features(gbfpgba PRIVATE cxx_std_20)
target_compile_definitions(gbfpgba PRIVATE NDEBUG)
target_compile_options(gbfpgba PRIVATE -O2 -fexceptions -frtti)
target_include_directories(gbfpgba PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}" "${CMAKE_CURRENT_SOURCE_DIR}/agbplay" "${CMAKE_CURRENT_SOURCE_DIR}/fmt/include")
target_link_libraries(gbfpgba m)
