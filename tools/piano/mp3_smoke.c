#include <assert.h>
#include <math.h>
#include <stdio.h>
#include "lame.h"
int main(int argc,char** argv){
    assert(argc==2);
    lame_t l=lame_init();assert(l);
    assert(lame_set_in_samplerate(l,44100)==0);
    assert(lame_set_out_samplerate(l,44100)==0);
    assert(lame_set_num_channels(l,2)==0);
    assert(lame_set_brate(l,192)==0);
    assert(lame_set_bWriteVbrTag(l,1)==0);
    lame_set_write_id3tag_automatic(l,0);
    assert(lame_init_params(l)>=0);
    short pcm[4096*2];unsigned char out[16384];
    FILE* f=fopen(argv[1],"wb+");assert(f);
    for(int start=0;start<44100;start+=4096){
        int n=44100-start<4096?44100-start:4096;
        for(int i=0;i<n;i++){short v=(short)(10000*sin(2*3.141592653589793*440*(start+i)/44100));pcm[i*2]=pcm[i*2+1]=v;}
        int count=lame_encode_buffer_interleaved(l,pcm,n,out,sizeof(out));assert(count>=0);
        assert(fwrite(out,1,count,f)==(size_t)count);
    }
    int n=lame_encode_flush(l,out,sizeof(out));assert(n>=0);assert(fwrite(out,1,n,f)==(size_t)n);
    size_t tag=lame_get_lametag_frame(l,out,sizeof(out));assert(tag>0 && tag<=sizeof(out));
    assert(fseek(f,0,SEEK_SET)==0);assert(fwrite(out,1,tag,f)==tag);
    fclose(f);lame_close(l);
    return 0;
}
