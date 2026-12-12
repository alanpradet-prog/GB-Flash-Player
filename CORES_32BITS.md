# Cœurs libretro pour les appareils 32 bits (armeabi-v7a)

Certaines Android TV (ex. TCL) n'exécutent que du 32 bits (`armeabi-v7a`). Le projet ne livre les cœurs
mGBA et Gambatte qu'en `arm64-v8a`. Pour installer et utiliser l'application sur ces appareils :

1. Télécharger depuis le buildbot libretro (architecture `armeabi-v7a`) :
   - https://buildbot.libretro.com/nightly/android/latest/armeabi-v7a/mgba_libretro_android.so.zip
   - https://buildbot.libretro.com/nightly/android/latest/armeabi-v7a/gambatte_libretro_android.so.zip
2. Décompresser les deux fichiers `.so`.
3. Les copier dans `app/src/main/jniLibs/armeabi-v7a/` (à côté de `arm64-v8a/`), avec EXACTEMENT les noms :
   - `mgba_libretro_android.so`
   - `gambatte_libretro_android.so`
4. Recompiler l'application.

Sans ces deux fichiers, l'application s'installe sur une TV 32 bits mais l'émulateur affiche
« Cœur libretro introuvable pour ce processeur (armeabi-v7a) ».
Les adresses ci-dessus suivent le schéma du buildbot libretro ; vérifier que les fichiers y sont bien disponibles.
