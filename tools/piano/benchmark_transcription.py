"""Compare transcription against aligned ground-truth MIDI (not subjective quality).
pip install pretty_midi==0.2.10 mir_eval==0.8.2 numpy==1.26.4
"""
import argparse
import json
import numpy as np
import pretty_midi
import mir_eval

def read(path):
    midi = pretty_midi.PrettyMIDI(path)
    notes = [n for i in midi.instruments if not i.is_drum for n in i.notes if 21 <= n.pitch <= 108 and n.end > n.start]
    notes.sort(key=lambda n: (n.start, n.pitch))
    return np.array([(n.start,n.end) for n in notes], dtype=float).reshape(-1,2), pretty_midi.note_number_to_hz(np.array([n.pitch for n in notes]))

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("reference")
    p.add_argument("predictions", nargs="+")
    a=p.parse_args()
    ref, rp=read(a.reference)
    if not len(ref):
        p.error("Reference has no pitched piano-range notes")
    rows=[]
    for path in a.predictions:
        est, ep=read(path)
        row={"file":path,"reference_notes":len(ref),"predicted_notes":len(est)}
        for label, offset in [("onset",None),("onset_and_offset",.2)]:
            precision,recall,f1,overlap=mir_eval.transcription.precision_recall_f1_overlap(ref,rp,est,ep,onset_tolerance=.05,pitch_tolerance=50,offset_ratio=offset)
            row[label]={"precision":precision,"recall":recall,"f1":f1,"overlap":overlap}
        rows.append(row)
    print(json.dumps(rows,indent=2))
if __name__=="__main__":
    main()
