"""Inspect an AAB using official bundletool and GNU readelf."""
import pathlib
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile

def verify(bundle,tool):
    def run(*args):
        return subprocess.check_output(['java','-jar',tool,*args,'--bundle='+bundle],text=True)
    run('validate')
    manifest=ET.fromstring(run('dump','manifest','--module=base'))
    attr='{http://schemas.android.com/apk/res/android}'
    if manifest.get('package')!='ai.chanakya.astra.business':
        raise ValueError('Unexpected application ID')
    target=int(manifest.find('uses-sdk').get(attr+'targetSdkVersion'))
    if target<36:
        raise ValueError('Expected Android 16 or later')
    permissions={e.get(attr+'name') for e in manifest.findall('uses-permission')}
    restricted={'android.permission.READ_SMS','android.permission.READ_CALL_LOG'}
    if permissions & restricted:
        raise ValueError('Restricted permissions present')
    if 'com.android.vending.BILLING' not in permissions:
        raise ValueError('Play billing is absent')
    config=run('dump','config')
    if 'PAGE_ALIGNMENT_16K' not in config:
        raise ValueError('Check native packaging alignment')
    with zipfile.ZipFile(bundle) as z, tempfile.TemporaryDirectory() as tmp:
        libs=[n for n in z.namelist() if n.endswith('.so') and any(abi in n for abi in ['/arm64-v8a/','/x86_64/'])]
        if not libs:
            raise ValueError('No 64-bit libraries found')
        path=pathlib.Path(tmp)/'check.so'
        for name in libs:
            path.write_bytes(z.read(name))
            out=subprocess.check_output(['readelf','-lW',path],text=True)
            align=[int(row.split()[-1],16) for row in out.splitlines() if row.strip().startswith('LOAD ')]
            if not align or min(align)<16384:
                raise ValueError('Check 16 KB support in '+name)
        print('Validated bundle, target',target,'version',manifest.get(attr+'versionCode'),
              'permissions and',len(libs),'64-bit native libraries. Signing and service configuration are separate.')
if __name__=='__main__':
    verify(sys.argv[1],sys.argv[2])
