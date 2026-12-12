// [GB Flash Player] LibretroDroid 0.13.0 date de 2023 et s'appuyait sur des inclusions implicites de l'ancienne
// libc++ du NDK (ex. <functional> via <memory>). Les NDK récents ne les font plus -> erreurs
// « no template named 'function' in namespace 'std' ». Cet en-tête est injecté partout via CMakeLists.txt.
#pragma once
#ifdef __cplusplus
#include <algorithm>
#include <array>
#include <atomic>
#include <chrono>
#include <cmath>
#include <cstddef>
#include <cstdint>
#include <cstring>
#include <functional>
#include <limits>
#include <map>
#include <memory>
#include <mutex>
#include <optional>
#include <string>
#include <thread>
#include <unordered_map>
#include <utility>
#include <vector>
#endif
