#!/usr/bin/env python3
"""DEX method_id/invoke audit for MC210 headless refresh. No app code is executed."""
import json, struct, zipfile, hashlib
from pathlib import Path
from collections import defaultdict

def uleb(b, p):
    value=0; shift=0
    while True:
        x=b[p]; p+=1
        value |= (x & 0x7f) << shift
        if not x & 0x80: return value,p
        shift += 7

def read_string(b, off):
    _,p=uleb(b,off)
    end=b.index(b"\0",p)
    return b[p:end].decode("utf-8","replace")

def parse_dex(data, origin):
    b=data
    if b[:4] != b"dex\n": raise ValueError(f"not dex: {origin}")
    u32=lambda o: struct.unpack_from("<I",b,o)[0]
    u16=lambda o: struct.unpack_from("<H",b,o)[0]
    ssz,soff=u32(56),u32(60)
    tsz,toff=u32(64),u32(68)
    psz,poff=u32(72),u32(76)
    msz,moff=u32(88),u32(92)
    csz,coff=u32(96),u32(100)
    strings=[read_string(b,u32(soff+i*4)) for i in range(ssz)]
    types=[strings[u32(toff+i*4)] for i in range(tsz)]
    protos=[]
    for i in range(psz):
        shorty,ret,params=struct.unpack_from("<III",b,poff+i*12)
        args=[]
        if params:
            n=u32(params); args=[types[u16(params+4+j*2)] for j in range(n)]
        protos.append("("+ "".join(args) +")"+types[ret])
    methods=[]
    for i in range(msz):
        ci,pi,ni=struct.unpack_from("<HHI",b,moff+i*8)
        methods.append({"idx":i,"owner":types[ci],"name":strings[ni],"proto":protos[pi]})
    defined={}
    invokes=[]
    for ci in range(csz):
        cbase=coff+ci*32
        class_idx=u32(cbase); class_data=u32(cbase+24)
        if not class_data: continue
        owner=types[class_idx]; p=class_data
        sf,p=uleb(b,p); inf,p=uleb(b,p); dm,p=uleb(b,p); vm,p=uleb(b,p)
        for group,count in (("static",sf),("instance",inf)):
            idx=0
            for _ in range(count):
                diff,p=uleb(b,p); flags,p=uleb(b,p); idx+=diff
        for group,count in (("direct",dm),("virtual",vm)):
            idx=0
            for _ in range(count):
                diff,p=uleb(b,p); flags,p=uleb(b,p); code,p=uleb(b,p); idx+=diff
                if idx>=len(methods): continue
                m=methods[idx]
                current_method_idx=idx
                defined[current_method_idx]={"owner":owner,"name":m["name"],"proto":m["proto"],"access_flags":flags,"code_off":code,"group":group}
                if not code: continue
                insns_size=u32(code+12); q=code+16; end=q+insns_size*2; pc=0
                while q<end:
                    if q+2>end: raise ValueError(f'truncated instruction {origin} {owner}->{m["name"]} pc={pc}')
                    unit=u16(q); op=unit & 0xff
                    # Dalvik instruction widths (16-bit code units).
                    if op == 0x00:
                        width = 1
                    elif op in (0x02,0x05,0x08,0x13,0x15,0x16,0x19,0x1a,0x1c,0x1f,0x20,0x22,0x23,0x29,0xfe,0xff):
                        width = 2
                    elif op in (0x03,0x06,0x09,0x14,0x17,0x1b,0x24,0x25,0x26,0x2a,0x2b,0x2c,0x6e,0x6f,0x70,0x71,0x72,0x74,0x75,0x76,0x77,0x78,0xfc,0xfd):
                        width = 3
                    elif op == 0x18:
                        width = 5
                    elif op in (0xfa,0xfb):
                        width = 4
                    elif 0x2d <= op <= 0x3d or 0x44 <= op <= 0x6d or 0x90 <= op <= 0xaf or 0xd0 <= op <= 0xe2:
                        width = 2
                    else:
                        width = 1
                    mid=None
                    if op in (0x6e,0x6f,0x70,0x71,0x72,0x74,0x75,0x76,0x77,0x78,0xfa,0xfb): mid=u16(q+2)
                    if op == 0x00 and unit in (0x0100,0x0200,0x0300):
                        if unit == 0x0100:
                            width = 4 + 2 * u16(q+2)
                        elif unit == 0x0200:
                            width = 2 + 4 * u16(q+2)
                        else:
                            elem = u16(q+2); size = u32(q+4); width = 4 + (elem*size+1)//2
                    if width<=0 or q+width*2>end:
                        raise ValueError(f'invalid instruction width {width} at {origin} {owner}->{m["name"]} pc={pc} op={hex(op)}')
                    if mid is not None and mid<len(methods):
                        invokes.append({"caller":f'{owner}->{m["name"]}{m["proto"]}',
                                        "caller_method_idx":current_method_idx,"pc":pc,"opcode":hex(op),
                                        "target":methods[mid]})
                    q += width*2; pc += width
    return {"origin":origin,"dex_version":b[4:7].decode("ascii","replace"),
            "method_ids":methods,"defined":defined,"invokes":invokes}

def relevant(m):
    o=m["owner"]; n=m["name"]
    if o.endswith("/TPHomeLoadingManager;"): return n=="D"
    if o.endswith("/TPIoTClientManager;"): return n in {"X3","e4","d4","x2","W2","F4","l4","w4"}
    if o.endswith("/TPMediaKit;"): return n=="initSDK"
    if o.endswith("/AppStartUpTaskExecutor;"): return n in {"j","onHandleWork","onStartCommand"}
    if o.endswith("/AppStartUpTaskRegistry;"): return n=="b"
    return False

def main():
    apkroot=Path("work/apks"); rows=[]; dex_count=0; parse_errors=[]
    for apk in sorted(apkroot.glob("*.apk")):
        with zipfile.ZipFile(apk) as z:
            for name in z.namelist():
                if name.endswith(".dex"):
                    raw=z.read(name); dex_count+=1
                    try: rows.append(parse_dex(raw,f"{apk.name}!{name}"))
                    except Exception as e: parse_errors.append({"dex":f"{apk.name}!{name}","error":repr(e)})
    print(f"DEX_FILES_DISCOVERED={dex_count} PARSED={len(rows)} PARSE_ERRORS={len(parse_errors)}")
    for err in parse_errors[:20]:
        print("DEX_PARSE_ERROR", err["dex"], err["error"])
    if not rows:
        raise SystemExit("No DEX parsed; see per-file errors above")
    targets={}
    for d in rows:
        for m in d["method_ids"]:
            if relevant(m):
                key=(m["owner"],m["name"],m["proto"])
                targets.setdefault(key,{"owner":m["owner"],"name":m["name"],"proto":m["proto"],
                                         "method_id_occurrences":[],"invoke_sites":[],"definitions":[]})
                targets[key]["method_id_occurrences"].append({"dex":d["origin"],"method_idx":m["idx"]})
        for call in d["invokes"]:
            m=call["target"]
            if relevant(m):
                key=(m["owner"],m["name"],m["proto"])
                targets.setdefault(key,{"owner":m["owner"],"name":m["name"],"proto":m["proto"],
                                         "method_id_occurrences":[],"invoke_sites":[],"definitions":[]})
                targets[key]["invoke_sites"].append({"dex":d["origin"],**call})
        for idx,defn in d["defined"].items():
            m={"owner":defn["owner"],"name":defn["name"],"proto":defn["proto"]}
            if relevant(m):
                key=(m["owner"],m["name"],m["proto"])
                targets.setdefault(key,{"owner":m["owner"],"name":m["name"],"proto":m["proto"],
                                         "method_id_occurrences":[],"invoke_sites":[],"definitions":[]})
                targets[key]["definitions"].append({"dex":d["origin"],"method_idx":idx,
                    "code_off":defn["code_off"],"access_flags":defn["access_flags"],"group":defn["group"]})
    # Per-class method_id references are local to each DEX; aggregate exact signatures across splits.
    result={"format":"dex-method-id-invoke-audit-v1","apkm_sha256":"fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2",
            "apk_count":len(list(apkroot.glob("*.apk"))),"dex_count":dex_count,"parsed_dex_count":len(rows),
            "parse_errors":parse_errors,"targets":sorted(targets.values(),key=lambda x:(x["owner"],x["name"],x["proto"])),
            "dex_inventory":[{"origin":d["origin"],"method_id_count":len(d["method_ids"]),
                              "defined_method_count":len(d["defined"]),"invoke_count":len(d["invokes"])} for d in rows]}
    Path("output/dex-method-invoke-audit.json").write_text(json.dumps(result,indent=2),encoding="utf-8")
    lines=[f'APK_COUNT={result["apk_count"]} DEX_COUNT={dex_count} PARSED={len(rows)} PARSE_ERRORS={len(parse_errors)}']
    for t in result["targets"]:
        lines.append(f'\n{t["owner"]}->{t["name"]}{t["proto"]} METHOD_ID={len(t["method_id_occurrences"])} INVOKE={len(t["invoke_sites"])} DEFINITION={len(t["definitions"])}')
        for x in t["invoke_sites"]:
            lines.append(f'  INVOKE {x["dex"]} {x["caller"]} pc={x["pc"]} opcode={x["opcode"]}')
        for x in t["definitions"]:
            lines.append(f'  DEF {x["dex"]} method_idx={x["method_idx"]} code_off={x["code_off"]} flags={x["access_flags"]}')
    Path("output/dex-method-invoke-audit.txt").write_text("\n".join(lines)+"\n",encoding="utf-8")
    print("\n".join(lines[:500]))
    if parse_errors: raise SystemExit("DEX parse errors; inspect report before drawing conclusions")

if __name__=="__main__": main()
