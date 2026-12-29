// PureTTS addition. Only bracket the synchronous book synthesis call.
// Voice enrolment and transcript preparation never enter this scope.
#include "neutts_yomi.h"
namespace {
struct Correction { yomi_read_fn read; const void *user; yomi_stats *stats; };
thread_local const Correction *current = nullptr;
struct ScopedCorrection {
    const Correction *previous = current;
    explicit ScopedCorrection(const Correction& c) { current = &c; }
    ~ScopedCorrection() { current = previous; }
};
}
extern "C" neutts_status neutts_synthesize_assisted(neutts_model *model, const neutts_voice *voice,
    const char *text, uint64_t seed, neutts_audio **audio, yomi_read_fn read, const void *user, yomi_stats *stats) {
    if (!read || !user || !stats) return NEUTTS_ERR_INVALID_ARG;
    *stats = {};
    Correction c{read,user,stats};
    ScopedCorrection scope(c);
    return neutts_synthesize(model,voice,text,"zh",seed,audio);
}
