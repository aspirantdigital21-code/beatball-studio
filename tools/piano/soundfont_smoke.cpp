#include <cassert>
#include <cmath>
#include <cstdio>
#include <vector>
#define TSF_IMPLEMENTATION
#include "tsf.h"
int main(int argc,char** argv){
    assert(argc==2);
    tsf* f=tsf_load_filename(argv[1]);assert(f);
    assert(tsf_get_presetcount(f)==1);
    tsf_set_output(f,TSF_STEREO_INTERLEAVED,44100,-8);
    assert(tsf_set_max_voices(f,128));
    assert(tsf_channel_set_presetindex(f,0,0));
    std::vector<float> buffer(2048*2);
    tsf_render_float(f,buffer.data(),2048,0);
    for(float v:buffer)assert(v==0);
    assert(tsf_channel_note_on(f,0,60,0.8f));
    tsf_render_float(f,buffer.data(),2048,0);
    float peak=0;
    for(float v:buffer){assert(std::isfinite(v));peak=std::fmax(peak,std::fabs(v));}
    assert(peak>0.001f);
    tsf_channel_set_sustain(f,0,1);tsf_channel_note_off(f,0,60);
    tsf_render_float(f,buffer.data(),2048,0);
    peak=0;for(float v:buffer)peak=std::fmax(peak,std::fabs(v));
    assert(peak>0.001f);
    tsf_channel_set_sustain(f,0,0);
    tsf_close(f);
    std::puts("Real TinySoundFont SF2 parse, note rendering and sustain smoke test passed");
}
