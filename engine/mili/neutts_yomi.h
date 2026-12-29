// PureTTS addition to the private Android build of NeuTTS v2.0.0.
#pragma once
#include "neutts.h"
#ifdef __cplusplus
extern "C" {
#endif
typedef int (*yomi_read_fn)(const void *,const unsigned char *,size_t,unsigned char *,size_t);
typedef struct { void *model; yomi_read_fn read; } yomi_bridge;
typedef struct { unsigned calls, accepted, changed; } yomi_stats;
__attribute__((visibility("default")))
neutts_status neutts_synthesize_assisted(neutts_model *model, const neutts_voice *voice, const char *text,
    uint64_t seed, neutts_audio **audio, yomi_read_fn read, const void *user, yomi_stats *stats);
#ifdef __cplusplus
}
#endif
