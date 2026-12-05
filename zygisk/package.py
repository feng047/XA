from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import json,struct
root=Path(__file__).resolve().parent.parent
out=root/'app/build/outputs/apk/debug'; meta=json.loads((out/'output-metadata.json').read_text())
assert len(meta['elements'])==1,'expected one APK'
apk=out/meta['elements'][0]['outputFile']
so=root/'zygisk/out/arm64/libxa_zygisk.so'
with ZipFile(apk) as z:
    assert z.testzip() is None
    for n in ('AndroidManifest.xml','classes.dex','assets/default_conf','lib/arm64-v8a/libxa_native.so'):
        assert n in z.namelist(), f'missing {n}'
    assert 'assets/xposed_init' not in z.namelist()
    # Confirm actual independent Java entry in some compiled DEX.
    assert any(b'Lme/teble/xposed/autodaily/zygisk/ZygiskEntry;' in z.read(n) for n in z.namelist() if n.startswith('classes') and n.endswith('.dex'))
raw=so.read_bytes();assert raw[:5]==b'\x7fELF\x02' and struct.unpack_from('<H',raw,18)[0]==183
assert b'zygisk_module_entry\0' in raw
module=root/'zygisk/module'; dest=root/'dist/XA-Zygisk-experimental.zip';dest.parent.mkdir(exist_ok=True)
with ZipFile(dest,'w',ZIP_DEFLATED,compresslevel=6) as z:
    for f in sorted(module.rglob('*')):
        if f.is_file():z.write(f,f.relative_to(module).as_posix())
    z.write(apk,'payload.apk');z.write(so,'zygisk/arm64-v8a.so')
    z.write(root/'LICENSE','licenses/XAutoDaily-GPL-3.0.txt')
    z.write(root/'zygisk/TCQT-LICENSE','licenses/TCQT-GPL-3.0.txt')
    z.write(root/'zygisk/TCQT-THIRD-PARTY-LICENSES','licenses/TCQT-third-party.txt')
with ZipFile(dest) as z:assert z.testzip() is None
print(dest, dest.stat().st_size, 'bytes; package checks passed')
