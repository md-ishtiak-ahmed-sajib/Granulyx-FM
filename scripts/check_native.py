"""Inspect ZIP alignment and ELF PT_LOAD alignment; device runtime checks remain separate."""
import argparse
import json
import struct
import zipfile

def inspect(path):
    result=[]
    with zipfile.ZipFile(path) as apk:
        for entry in apk.infolist():
            if not entry.filename.startswith(('lib/arm64-v8a/', 'lib/x86_64/')) or not entry.filename.endswith('.so'): continue
            data=apk.read(entry)
            if data[:5]!=b'\x7fELF\x02': raise ValueError('Expected 64-bit ELF')
            phoff=struct.unpack_from('<Q',data,32)[0]
            size,count=struct.unpack_from('<HH',data,54)
            alignments=[struct.unpack_from('<Q',data,phoff+i*size+48)[0] for i in range(count) if struct.unpack_from('<I',data,phoff+i*size)[0]==1]
            result.append({'library':entry.filename,'loadAlignments':alignments,'supports16KBAlignment':bool(alignments) and min(alignments)>=16384})
    return result

if __name__=='__main__':
    parser=argparse.ArgumentParser(); parser.add_argument('apk'); args=parser.parse_args()
    result=inspect(args.apk); print(json.dumps(result,indent=2))
    if not result or not all(x['supports16KBAlignment'] for x in result): raise SystemExit(1)
