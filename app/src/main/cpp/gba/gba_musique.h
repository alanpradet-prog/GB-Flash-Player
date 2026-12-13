/* [GB Flash Player] Musique GBA (MP2K, via agbplay). Numéro de morceau = (table << 16) | n°. */
#ifndef GBA_MUSIQUE_H
#define GBA_MUSIQUE_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
int gba_scan(const uint8_t *rom, size_t size, int *values, int *players, int max);
int gba_list_music(const uint8_t *rom, size_t size, int seconds, int *out, int max,
                   int (*progress)(void *, int, int), void *priv);
void *gba_open(const uint8_t *rom, size_t size, int value, int rate);
long gba_render(void *h, int16_t *out, long frames);
int gba_ended(void *h);
long gba_pass_ms(const uint8_t *rom, size_t size, int value, int max_seconds);
void gba_close(void *h);
#ifdef __cplusplus
}
#endif
#endif
