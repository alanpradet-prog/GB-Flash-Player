# [GB Flash Player] Moteur de musique des jeux Game Boy : gbsplay (GPL v1 ou ultérieure, © Tobias Diedrich et
# contributeurs, voir COPYRIGHT / LICENCE) modifié pour faire tourner le jeu entier, + recherche automatique des
# morceaux (musique.c) et pont JNI (gbfp_jni.c). Licence de l'ensemble : GPL v3.
cmake_minimum_required(VERSION 3.22.1)
project(gbfpmusique C CXX)

add_library(gbfpmusique SHARED
    gbfp_jni.c
    musique.c
    gbcpu.c
    gbhw.c
    gblfsr.c
    mapper.c
    gbs.c
    crc32.c
)
target_compile_options(gbfpmusique PRIVATE -O2 -Wno-unused-parameter -Wno-sign-compare)
target_link_libraries(gbfpmusique m)

# [GB Flash Player] musique GBA (bibliothèque à part, voir ../gba)
add_subdirectory(../gba gba)
