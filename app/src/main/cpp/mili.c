// PureTTS Mandarin bridge. The Rust library owns both the model and WAV buffer.
#include <jni.h>
#include <android/log.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include "chibi_tts_ffi.h"
#include "neutts_yomi.h"

extern int32_t puretts_neural_yomi(const ChibiTtsHandle *handle);
#define JNI_FN(name) Java_tw_listen_pocket_Narrator_##name

extern void *puretts_yomi_open(const char *);
extern void puretts_yomi_close(void *);
extern int puretts_yomi_predict(const void *,const unsigned char *,size_t,unsigned char *,size_t);

JNIEXPORT jlong JNICALL JNI_FN(openCorrection)(JNIEnv *env,jclass cls,jstring path) {
    const char *name=(*env)->GetStringUTFChars(env,path,NULL);
    if (!name) return 0;
    yomi_bridge *bridge=calloc(1,sizeof(*bridge));
    if (bridge) {
        bridge->model=puretts_yomi_open(name);
        bridge->read=puretts_yomi_predict;
        if (!bridge->model) { free(bridge); bridge=NULL; }
    }
    (*env)->ReleaseStringUTFChars(env,path,name);
    return (jlong)(intptr_t)bridge;
}
JNIEXPORT void JNICALL JNI_FN(closeCorrection)(JNIEnv *env,jclass cls,jlong handle) {
    yomi_bridge *bridge=(yomi_bridge*)(intptr_t)handle;
    if (bridge) { puretts_yomi_close(bridge->model); free(bridge); }
}

JNIEXPORT jlong JNICALL JNI_FN(openMili)(JNIEnv *env, jclass cls, jstring path, jstring yomi) {
    const char *a=(*env)->GetStringUTFChars(env,path,NULL);
    if (!a) return 0;
    const char *b=(*env)->GetStringUTFChars(env,yomi,NULL);
    ChibiTtsHandle *h=b ? chibi_tts_create_mandarin(a,b,NULL) : NULL;
    if (b) (*env)->ReleaseStringUTFChars(env,yomi,b);
    (*env)->ReleaseStringUTFChars(env,path,a);
    if (!h) return 0;
    int neural=puretts_neural_yomi(h);
    if (!neural || chibi_tts_sample_rate(h)!=24000) {
        chibi_tts_destroy(h);
        return 0;
    }
    __android_log_print(ANDROID_LOG_INFO,"PureTTS-Mili","neural-yomi=v2 active, 24000 Hz, fixed probe tan2/dan4=%s",
                        neural==2?"pass":"unexpected");
    return (jlong)(intptr_t)h;
}

static uint32_t le32(const uint8_t *p) {
    return (uint32_t)p[0] | ((uint32_t)p[1]<<8) | ((uint32_t)p[2]<<16) | ((uint32_t)p[3]<<24);
}
JNIEXPORT jshortArray JNICALL JNI_FN(renderMili)(JNIEnv *env, jclass cls, jlong ptr, jbyteArray text) {
    if (!ptr || !text) return NULL;
    jsize n=(*env)->GetArrayLength(env,text);
    if (n<=0) return NULL;
    char *s=malloc((size_t)n+1);
    if (!s) return NULL;
    (*env)->GetByteArrayRegion(env,text,0,n,(jbyte*)s);
    if ((*env)->ExceptionCheck(env)) { free(s); return NULL; }
    s[n]=0;
    uint8_t *wav=NULL;
    size_t len=0;
    // One speaker per GGUF. Synthesize at 1x, the Android player owns playback speed.
    int result=chibi_tts_synthesize_mandarin_wav((ChibiTtsHandle*)(intptr_t)ptr,s,NULL,
                                                 1.0f,0.0f,0,&wav,&len,NULL);
    free(s);
    jshortArray out=NULL;
    // Upstream emits a canonical 44-byte header. Validate before decoding as ARM64 LE PCM.
    if (!result && wav && len>44 && len<=INT32_MAX && !(len&1) &&
        !memcmp(wav,"RIFF",4) && le32(wav+4)==len-8 && !memcmp(wav+8,"WAVEfmt ",8) &&
        le32(wav+16)==16 && le32(wav+20)==0x10001 && le32(wav+24)==24000 &&
        le32(wav+28)==48000 && le32(wav+32)==0x100002 &&
        !memcmp(wav+36,"data",4) && le32(wav+40)==len-44) {
        jsize frames=(jsize)((len-44)/2);
        out=(*env)->NewShortArray(env,frames);
        if (out) (*env)->SetShortArrayRegion(env,out,0,frames,(const jshort*)(wav+44));
    }
    if (wav) chibi_tts_free_buffer(wav,len);
    return out;
}
JNIEXPORT void JNICALL JNI_FN(closeMili)(JNIEnv *env, jclass cls, jlong ptr) {
    if (ptr) chibi_tts_destroy((ChibiTtsHandle*)(intptr_t)ptr);
}
