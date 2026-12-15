# Original synthetic SF2 fixture for native tests; no external sample licensing.
import math, struct, sys
from pathlib import Path
def chunk(name, data):
    return name.encode()+struct.pack("<I",len(data))+data+(b"\0" if len(data)%2 else b"")
def group(name, *chunks):
    return chunk("LIST",name.encode()+b"".join(chunks))
def name(n):
    return n.encode().ljust(20,b"\0")
def ph(n,p,b,i):
    return struct.pack("<20sHHHIII",name(n),p,b,i,0,0,0)
def inst(n,i):
    return struct.pack("<20sH",name(n),i)
def sample(n,start,end,ls,le):
    return struct.pack("<20sIIIIIBbHH",name(n),start,end,ls,le,44100,60,0,0,1)
frames=44100
pcm=[int(10000*math.sin(2*math.pi*261.625565*i/44100)) for i in range(frames)]+[0]*46
info=group("INFO",chunk("ifil",struct.pack("<HH",2,1)),chunk("isng",b"EMU8000\0"),chunk("INAM",b"BeatBall test\0"))
sdta=group("sdta",chunk("smpl",struct.pack("<"+"h"*len(pcm),*pcm)))
pdta=group("pdta",
    chunk("phdr",ph("Test Piano",0,0,0)+ph("EOP",0,0,1)),
    chunk("pbag",struct.pack("<HHHH",0,0,1,0)),
    chunk("pmod",bytes(10)),
    chunk("pgen",struct.pack("<HHHH",41,0,0,0)),
    chunk("inst",inst("Test Instrument",0)+inst("EOI",1)),
    chunk("ibag",struct.pack("<HHHH",0,0,1,0)),
    chunk("imod",bytes(10)),
    chunk("igen",struct.pack("<HHHH",53,0,0,0)),
    chunk("shdr",sample("Test sample",0,frames,100,frames-100)+sample("EOS",frames+46,frames+46,frames+46,frames+46)))
Path(sys.argv[1]).write_bytes(chunk("RIFF",b"sfbk"+info+sdta+pdta))
