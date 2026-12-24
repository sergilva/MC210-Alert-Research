#!/usr/bin/env python3
"""Independent DEX callsite cross-check using apktool/baksmali smali output."""
import json, re, subprocess, zipfile
from pathlib import Path

APKM=Path("com.mercusys.halo.apkm")
ROOT=Path("work/apks")
OUT=Path("work/smali")
REPORT=Path("output/dex-independent-smali-audit.json")
TXT=Path("output/dex-independent-smali-audit.txt")
TARGETS={
 "Lcom/tplink/libtpnetwork_tapo/IoTNetwork/TPHomeLoadingManager;":{"D"},
 "Lcom/tplink/libtpnetwork_tapo/IoTNetwork/TPIoTClientManager;":{"X3","e4","d4","x2","W2","F4","l4","w4"},
 "Lcom/tplink/libmediaapi/init/TPMediaKit;":{"initSDK"},
 "Lcom/tplink/hellotp/service/appstartuptaskexecutor/AppStartUpTaskExecutor;":{"j","h"},
 "Lcom/tplink/hellotp/service/appstartuptaskexecutor/AppStartUpTaskRegistry;":{"b"},
}
INVOKE=re.compile(r'^\\s*invoke-[^\\s]+\\s+\\{.*?\\},\\s*(L[^;]+;)->([^\\s(]+)(\\(.*)$')
METHOD=re.compile(r'^\\s*\\.method\\s+.*?([^\\s]+)(\\(.*)$')

def main():
    OUT.mkdir(parents=True,exist_ok=True); Path("output").mkdir(exist_ok=True)
    with zipfile.ZipFile(APKM) as z:
        entries=[n for n in z.namelist() if n.lower().endswith(".apk")]
        if len(entries)!=33: raise SystemExit(f"expected 33 APK entries, got {len(entries)}")
        apk_paths=[]
        for i,n in enumerate(entries):
            p=ROOT/f"{i:02d}_{n.rsplit('/',1)[-1]}"
            p.parent.mkdir(parents=True,exist_ok=True); p.write_bytes(z.read(n))
            with zipfile.ZipFile(p) as az:
                dex=[x for x in az.namelist() if re.fullmatch(r"classes(\\d+)?\\.dex",x)]
            if dex: apk_paths.append((p,dex))
    results=[]; decode_errors=[]; total_dex=0; smali_files=0
    for i,(apk,dex_entries) in enumerate(apk_paths):
        total_dex+=len(dex_entries)
        dest=OUT/f"apk_{i:02d}"
        cp=subprocess.run(["apktool","d","-f","-r","-o",str(dest),str(apk)],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
        if cp.returncode:
            decode_errors.append({"apk":apk.name,"returncode":cp.returncode,"tail":cp.stdout[-4000:]})
            continue
        for sf in dest.rglob("*.smali"):
            smali_files+=1
            owner=None; caller=None
            lines=sf.read_text(encoding="utf-8",errors="replace").splitlines()
            for line_no,line in enumerate(lines,1):
                if line.startswith(".class "):
                    m=re.search(r"(L[^;]+;)",line)
                    owner=m.group(1) if m else owner
                elif line.startswith(".method "):
                    mm=METHOD.match(line)
                    caller=(mm.group(1)+mm.group(2)) if mm else line.strip()
                elif line.startswith(".end method"):
                    caller=None
                im=INVOKE.match(line)
                if owner in TARGETS and caller and im and im.group(1) in TARGETS and im.group(2) in TARGETS[im.group(1)]:
                    results.append({"apk":apk.name,"smali":str(sf.relative_to(dest)),"line":line_no,
                                    "caller_owner":owner,"caller":caller,"target_owner":im.group(1),
                                    "target_name":im.group(2),"target_proto":im.group(3),"instruction":line.strip()})
    counts={}
    for x in results:
        k=x["target_owner"]+"->"+x["target_name"]
        counts[k]=counts.get(k,0)+1
    expected=[
      ("Lcom/tplink/libtpnetwork_tapo/IoTNetwork/TPHomeLoadingManager;","D","Lcom/tplink/iot/viewmodel/home/HomeMainViewModel;","s5()V"),
      ("Lcom/tplink/libtpnetwork_tapo/IoTNetwork/TPIoTClientManager;","X3","Lcom/tplink/camera/tmp/viewmodel/play/CameraPreviewViewModel;","f3(Lcom/tplink/camera/tmp/viewmodel/play/CameraPreviewViewModel;Ljava/lang/Long;)Ltv1/u;"),
      ("Lcom/tplink/libtpnetwork_tapo/IoTNetwork/TPIoTClientManager;","W2","Ll90/d$f;","run()V"),
      ("Lcom/tplink/libmediaapi/init/TPMediaKit;","initSDK","Ll90/d$e;","run()V"),
      ("Lcom/tplink/hellotp/service/appstartuptaskexecutor/AppStartUpTaskExecutor;","j","Lru/h;","l(Landroid/app/Application;)V"),
    ]
    missing=[]
    for to,tn,co,cm in expected:
        if not any(x["target_owner"]==to and x["target_name"]==tn and x["caller_owner"]==co and x["caller"]==cm for x in results):
            missing.append({"target":to+"->"+tn,"caller":co+"->"+cm})
    report={"tool":"apktool smali disassembly (independent of custom DEX instruction walker)",
            "apk_count":len(entries),"apk_with_dex":len(apk_paths),"dex_count":total_dex,
            "smali_files":smali_files,"decode_errors":decode_errors,"target_invoke_count":len(results),
            "target_counts":counts,"missing_expected_callsites":missing,"callsites":results}
    REPORT.write_text(json.dumps(report,indent=2),encoding="utf-8")
    lines=[f"APK_COUNT={len(entries)} APK_WITH_DEX={len(apk_paths)} DEX_COUNT={total_dex} SMALI_FILES={smali_files}",
           f"DECODE_ERRORS={len(decode_errors)} TARGET_INVOKES={len(results)} MISSING_EXPECTED={len(missing)}"]
    lines += [f"{k} INVOKES={v}" for k,v in sorted(counts.items())]
    for x in results:
        lines.append(f'{x["caller_owner"]}->{x["caller"]} => {x["target_owner"]}->{x["target_name"]}{x["target_proto"]} [{x["smali"]}:{x["line"]}]')
    for x in missing: lines.append("MISSING "+json.dumps(x))
    TXT.write_text("\\n".join(lines)+"\\n",encoding="utf-8")
    print("\\n".join(lines))
    if decode_errors or missing: raise SystemExit("independent smali cross-check failed")
if __name__=="__main__": main()
