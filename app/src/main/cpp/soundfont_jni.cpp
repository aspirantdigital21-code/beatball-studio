#include <jni.h>
#include <cstdint>
#include <cmath>
#define TSF_IMPLEMENTATION
#include "tsf.h"

static tsf* synth(jlong handle) { return reinterpret_cast<tsf*>(static_cast<intptr_t>(handle)); }
extern "C" JNIEXPORT jlong JNICALL Java_com_pxr_beatball_audio_SoundFontNative_open(JNIEnv* env,jobject,jstring path) {
    if (!path) return 0;
    const char* filename=env->GetStringUTFChars(path,nullptr);
    if (!filename) return 0;
    tsf* f=tsf_load_filename(filename);
    env->ReleaseStringUTFChars(path,filename);
    if (!f) return 0;
    tsf_set_output(f,TSF_STEREO_INTERLEAVED,44100,-8.0f);
    if (tsf_get_presetcount(f)<=0 || !tsf_set_max_voices(f,128)) { tsf_close(f); return 0; }
    return static_cast<jlong>(reinterpret_cast<intptr_t>(f));
}
extern "C" JNIEXPORT void JNICALL Java_com_pxr_beatball_audio_SoundFontNative_close(JNIEnv*,jobject,jlong h) { if (h) tsf_close(synth(h)); }
extern "C" JNIEXPORT jint JNICALL Java_com_pxr_beatball_audio_SoundFontNative_count(JNIEnv*,jobject,jlong h) { return h?tsf_get_presetcount(synth(h)):0; }
extern "C" JNIEXPORT jstring JNICALL Java_com_pxr_beatball_audio_SoundFontNative_name(JNIEnv* env,jobject,jlong h,jint index) {
    if (!h || index<0 || index>=tsf_get_presetcount(synth(h))) return env->NewStringUTF("");
    const char* name=tsf_get_presetname(synth(h),index);
    // SF2 names are legacy bytes; keep JNI input valid modified UTF-8.
    char safe[21]={0};
    for(int i=0;i<20 && name && name[i];++i) { unsigned char c=name[i];safe[i]=(c>=32 && c<127)?static_cast<char>(c):'?'; }
    return env->NewStringUTF(safe);
}
extern "C" JNIEXPORT jint JNICALL Java_com_pxr_beatball_audio_SoundFontNative_grand(JNIEnv*,jobject,jlong h) { return h?tsf_get_presetindex(synth(h),0,0):-1; }
extern "C" JNIEXPORT jboolean JNICALL Java_com_pxr_beatball_audio_SoundFontNative_select(JNIEnv*,jobject,jlong h,jint index) {
    if (!h || index<0 || index>=tsf_get_presetcount(synth(h))) return JNI_FALSE;
    return tsf_channel_set_presetindex(synth(h),0,index)?JNI_TRUE:JNI_FALSE;
}
extern "C" JNIEXPORT jboolean JNICALL Java_com_pxr_beatball_audio_SoundFontNative_on(JNIEnv*,jobject,jlong h,jint key,jfloat velocity) {
    if (!h || key<0 || key>127 || !std::isfinite(velocity)) return JNI_FALSE;
    return tsf_channel_note_on(synth(h),0,key,velocity)?JNI_TRUE:JNI_FALSE;
}
extern "C" JNIEXPORT void JNICALL Java_com_pxr_beatball_audio_SoundFontNative_off(JNIEnv*,jobject,jlong h,jint key) { if(h && key>=0 && key<=127) tsf_channel_note_off(synth(h),0,key); }
extern "C" JNIEXPORT void JNICALL Java_com_pxr_beatball_audio_SoundFontNative_pedal(JNIEnv*,jobject,jlong h,jboolean down) { if(h) tsf_channel_set_sustain(synth(h),0,down?1:0); }
extern "C" JNIEXPORT jboolean JNICALL Java_com_pxr_beatball_audio_SoundFontNative_render(JNIEnv* env,jobject,jlong h,jfloatArray output,jint frames) {
    if(!h || !output || frames<=0 || frames>4096 || env->GetArrayLength(output)<frames*2) return JNI_FALSE;
    jfloat* data=env->GetFloatArrayElements(output,nullptr);
    if(!data) return JNI_FALSE;
    tsf_render_float(synth(h),data,frames,0);
    env->ReleaseFloatArrayElements(output,data,0);
    return JNI_TRUE;
}
