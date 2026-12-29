#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <stdio.h>
#include <string.h>
#include <limits.h>
#include "neutts.h"
#include "neutts_yomi.h"
#include <android/log.h>

// Lifetime and all calls are confined to the synthesis executor.
typedef struct {
    neutts_model *model;
    neutts_voice *voice;
    char data[PATH_MAX];
} Narrator;
static void dispose(Narrator *n) {
    if (!n) return;
    if (n->voice) neutts_voice_close(n->voice);
    if (n->model) neutts_model_close(n->model);
    free(n);
}
static void fail(JNIEnv *env, const char *why) {
    jclass type = (*env)->FindClass(env, "java/lang/IllegalStateException");
    if (type) (*env)->ThrowNew(env, type, why && *why ? why : "Voice error");
}
JNIEXPORT jlong JNICALL Java_tw_listen_pocket_Narrator_openEngine(JNIEnv *env, jclass clazz, jstring location) {
    const char *dir = (*env)->GetStringUTFChars(env, location, NULL);
    if (!dir) return 0;
    Narrator *n = calloc(1, sizeof(*n));
    if (!n || strlen(dir) > PATH_MAX - 48) {
        (*env)->ReleaseStringUTFChars(env, location, dir);
        free(n); fail(env, "Invalid voice path"); return 0;
    }
    char model[PATH_MAX], decoder[PATH_MAX];
    snprintf(model,sizeof(model),"%s/neutts-backbone-q8_0.gguf",dir);
    snprintf(decoder,sizeof(decoder),"%s/neutts-decoder-q8_0.gguf",dir);
    snprintf(n->data,sizeof(n->data),"%s/neutts-data",dir);
    (*env)->ReleaseStringUTFChars(env, location, dir);
    neutts_options opt = neutts_options_default();
    opt.data_dir = n->data;
    opt.n_threads = 2;
    opt.telemetry = 0;
    opt.neural_engine = NEUTTS_NEURAL_ENGINE_OFF;
    if (neutts_model_open(model, decoder, &opt, &n->model) != NEUTTS_OK ||
        !neutts_supports_language(n->model, "zh")) {
        fail(env, neutts_last_error()); dispose(n); return 0;
    }
    return (jlong)(intptr_t)n;
}
JNIEXPORT void JNICALL Java_tw_listen_pocket_Narrator_setNativeVoice(JNIEnv *env, jclass clazz, jlong handle,
        jstring path, jbyteArray transcript, jstring language) {
    Narrator *n = (Narrator *)(intptr_t)handle;
    if (!n) { fail(env, "Closed engine"); return; }
    const char *p=(*env)->GetStringUTFChars(env,path,NULL);
    const char *lang=(*env)->GetStringUTFChars(env,language,NULL);
    jsize len=(*env)->GetArrayLength(env,transcript);
    char *text=calloc((size_t)len+1,1);
    if (!p || !lang || !text) {
        if (p) (*env)->ReleaseStringUTFChars(env,path,p);
        if (lang) (*env)->ReleaseStringUTFChars(env,language,lang);
        free(text); return;
    }
    (*env)->GetByteArrayRegion(env,transcript,0,len,(jbyte *)text);
    neutts_voice *voice=NULL;
    neutts_status rc=neutts_voice_open(n->model,p,text,lang,&voice);
    free(text);
    (*env)->ReleaseStringUTFChars(env,path,p);
    (*env)->ReleaseStringUTFChars(env,language,lang);
    if (rc!=NEUTTS_OK) { fail(env,neutts_last_error()); return; }
    if (n->voice) neutts_voice_close(n->voice);
    n->voice=voice;
}
JNIEXPORT void JNICALL Java_tw_listen_pocket_Narrator_createNativeVoice(JNIEnv *env, jclass clazz, jlong handle,
        jstring encoder, jshortArray samples, jbyteArray transcript, jstring output, jintArray warnings) {
    Narrator *n=(Narrator *)(intptr_t)handle;
    if (!n) { fail(env,"Closed engine"); return; }
    const char *enc=(*env)->GetStringUTFChars(env,encoder,NULL);
    const char *out=(*env)->GetStringUTFChars(env,output,NULL);
    jsize count=(*env)->GetArrayLength(env,samples), len=(*env)->GetArrayLength(env,transcript);
    float *pcm=malloc((size_t)count*sizeof(float));
    char *text=calloc((size_t)len+1,1);
    jshort *raw=(*env)->GetShortArrayElements(env,samples,NULL);
    if (!enc || !out || !pcm || !text || !raw) {
        if (enc) (*env)->ReleaseStringUTFChars(env,encoder,enc);
        if (out) (*env)->ReleaseStringUTFChars(env,output,out);
        if (raw) (*env)->ReleaseShortArrayElements(env,samples,raw,JNI_ABORT);
        free(pcm); free(text); return;
    }
    for (jsize i=0;i<count;i++) pcm[i]=raw[i]/32768.0f;
    (*env)->ReleaseShortArrayElements(env,samples,raw,JNI_ABORT);
    (*env)->GetByteArrayRegion(env,transcript,0,len,(jbyte *)text);
    uint32_t flags=0;
    neutts_status rc=neutts_voice_create_ex(n->model,enc,pcm,(size_t)count,24000,text,"zh",out,&flags);
    free(pcm); free(text);
    (*env)->ReleaseStringUTFChars(env,encoder,enc);
    (*env)->ReleaseStringUTFChars(env,output,out);
    if (rc!=NEUTTS_OK) { fail(env,neutts_last_error()); return; }
    jint value=(jint)flags;
    (*env)->SetIntArrayRegion(env,warnings,0,1,&value);
}
static jshortArray renderSpeech(JNIEnv *env, jlong handle, jbyteArray input, jstring language, const yomi_bridge *bridge) {
    Narrator *n = (Narrator *)(intptr_t)handle;
    if (!n) { fail(env, "Closed engine"); return NULL; }
    jsize bytes = (*env)->GetArrayLength(env, input);
    char *text = malloc((size_t)bytes + 1);
    if (!text) { fail(env, "Out of memory"); return NULL; }
    (*env)->GetByteArrayRegion(env, input, 0, bytes, (jbyte *)text);
    text[bytes] = 0;
    neutts_audio *audio = NULL;
    const char *lang=(*env)->GetStringUTFChars(env,language,NULL);
    if (!lang) { free(text); return NULL; }
    neutts_status rc;
    if (bridge && !strcmp(lang,"zh")) {
        yomi_stats stats={0};
        rc=neutts_synthesize_assisted(n->model,n->voice,text,42,&audio,bridge->read,bridge->model,&stats);
        __android_log_print(ANDROID_LOG_DEBUG,"PureTTS-Yomi","NeuTTS calls=%u accepted=%u changed=%u rc=%d",
                            stats.calls,stats.accepted,stats.changed,rc);
    } else rc=neutts_synthesize(n->model,n->voice,text,lang,42,&audio);
    (*env)->ReleaseStringUTFChars(env,language,lang);
    free(text);
    if (rc != NEUTTS_OK || !audio || neutts_audio_cut_short(audio)) {
        if (rc != NEUTTS_ERR_INVALID_ARG && rc != NEUTTS_OK) fail(env, neutts_last_error());
        if (audio) neutts_audio_free(audio);
        return NULL;
    }
    size_t count = 0;
    const float *pcm = neutts_audio_samples(audio, &count);
    if (!pcm || !count || count > 32 * 24000) { neutts_audio_free(audio); return NULL; }
    jshortArray result = (*env)->NewShortArray(env, (jsize)count);
    if (result) {
        jshort block[4096];
        for (size_t i = 0; i < count; i += 4096) {
            size_t sz = count-i > 4096 ? 4096 : count-i;
            for (size_t k = 0; k < sz; ++k) {
                float sample = pcm[i+k];
                block[k] = sample >= 1 ? 32767 : sample <= -1 ? -32768 : (jshort)(sample*32767.0f);
            }
            (*env)->SetShortArrayRegion(env, result, (jsize)i, (jsize)sz, block);
            if ((*env)->ExceptionCheck(env)) break;
        }
    }
    neutts_audio_free(audio);
    return result;
}
JNIEXPORT jshortArray JNICALL Java_tw_listen_pocket_Narrator_render(JNIEnv *env, jclass clazz,jlong handle,jbyteArray input,jstring language) {
    return renderSpeech(env,handle,input,language,NULL);
}
JNIEXPORT jshortArray JNICALL Java_tw_listen_pocket_Narrator_renderAssisted(JNIEnv *env,jclass clazz,jlong handle,jbyteArray input,jstring language,jlong bridge) {
    return renderSpeech(env,handle,input,language,(const yomi_bridge*)(intptr_t)bridge);
}
JNIEXPORT void JNICALL Java_tw_listen_pocket_Narrator_closeEngine(JNIEnv *env, jclass clazz, jlong handle) {
    dispose((Narrator *)(intptr_t)handle);
}
