#include <jni.h>
#include <cstdint>
#include "lame.h"
static lame_t ptr(jlong h){return reinterpret_cast<lame_t>(static_cast<intptr_t>(h));}
extern "C" JNIEXPORT jlong JNICALL Java_com_pxr_beatball_audio_Mp3Native_open(JNIEnv*,jobject){
    lame_t l=lame_init();if(!l)return 0;
    if(lame_set_in_samplerate(l,44100)<0 || lame_set_out_samplerate(l,44100)<0 ||
       lame_set_num_channels(l,2)<0 || lame_set_brate(l,192)<0 ||
       lame_set_quality(l,2)<0 || lame_set_bWriteVbrTag(l,1)<0){lame_close(l);return 0;}
    lame_set_write_id3tag_automatic(l,0);
    if(lame_init_params(l)<0){lame_close(l);return 0;}
    return static_cast<jlong>(reinterpret_cast<intptr_t>(l));
}
extern "C" JNIEXPORT jint JNICALL Java_com_pxr_beatball_audio_Mp3Native_encode(JNIEnv* env,jobject,jlong h,jshortArray pcm,jint frames,jbyteArray output){
    if(!h || !pcm || !output || frames<=0 || frames>4096 || env->GetArrayLength(pcm)<frames*2 || env->GetArrayLength(output)<frames*2+7200)return -1;
    auto* in=env->GetShortArrayElements(pcm,nullptr);if(!in)return -1;
    auto* out=env->GetByteArrayElements(output,nullptr);
    if(!out){env->ReleaseShortArrayElements(pcm,in,JNI_ABORT);return -1;}
    int n=lame_encode_buffer_interleaved(ptr(h),in,frames,reinterpret_cast<unsigned char*>(out),env->GetArrayLength(output));
    env->ReleaseShortArrayElements(pcm,in,JNI_ABORT);env->ReleaseByteArrayElements(output,out,0);return n;
}
extern "C" JNIEXPORT jint JNICALL Java_com_pxr_beatball_audio_Mp3Native_finish(JNIEnv* env,jobject,jlong h,jbyteArray output){
    if(!h || !output || env->GetArrayLength(output)<7200)return -1;
    auto* out=env->GetByteArrayElements(output,nullptr);if(!out)return -1;
    int n=lame_encode_flush(ptr(h),reinterpret_cast<unsigned char*>(out),env->GetArrayLength(output));
    env->ReleaseByteArrayElements(output,out,0);return n;
}
extern "C" JNIEXPORT jint JNICALL Java_com_pxr_beatball_audio_Mp3Native_tag(JNIEnv* env,jobject,jlong h,jbyteArray output){
    if(!h || !output)return -1;
    auto* out=env->GetByteArrayElements(output,nullptr);if(!out)return -1;
    size_t n=lame_get_lametag_frame(ptr(h),reinterpret_cast<unsigned char*>(out),env->GetArrayLength(output));
    env->ReleaseByteArrayElements(output,out,0);
    return n<=static_cast<size_t>(env->GetArrayLength(output))?static_cast<int>(n):-1;
}
extern "C" JNIEXPORT void JNICALL Java_com_pxr_beatball_audio_Mp3Native_close(JNIEnv*,jobject,jlong h){if(h)lame_close(ptr(h));}
