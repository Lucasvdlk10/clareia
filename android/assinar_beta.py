from pathlib import Path
import ctypes as ct,subprocess,os,secrets
from ctypes import wintypes as wt
base=Path(__file__).parent
source=base/'app/build/outputs/apk/release/app-release-unsigned.apk'
assert source.is_file()
java=Path('C:/Users/Lucas/Apps/Android/jdk17/jdk-17.0.21.1+2')/'bin'; tools=Path('C:/Users/Lucas/Apps/Android/sdk-clareia/build-tools/36.0.0')
folder=Path(os.environ['LOCALAPPDATA'])/'Clareia'/'assinatura-beta'
p12=folder/'local.p12'; secret=folder/'senha.dpapi';dest=base/'Clareia.apk'
class Blob(ct.Structure):_fields_=[('size',wt.DWORD),('data',ct.c_void_p)]
def protect(data,encode):
    buf=ct.create_string_buffer(data);inp=Blob(len(data),ct.addressof(buf));out=Blob()
    fn=ct.windll.crypt32.CryptProtectData if encode else ct.windll.crypt32.CryptUnprotectData
    if not fn(ct.byref(inp),None,None,None,None,1,ct.byref(out)):raise ct.WinError()
    try:return ct.string_at(out.data,out.size)
    finally:ct.windll.kernel32.LocalFree(ct.c_void_p(out.data))
def execute(*args,env=None):subprocess.run(list(map(str,args)),check=True,env=env)
new=not folder.exists()
if new:
    folder.mkdir(parents=True)
    name=subprocess.check_output(['whoami.exe'],text=True).strip()
    execute('icacls.exe',folder,'/inheritance:r','/grant:r',name+':(OI)(CI)F')
    secret.write_bytes(protect(secrets.token_hex(36).encode(),True))
env=dict(os.environ,CLAREIA_SIGN=protect(secret.read_bytes(),False).decode())
if new:execute(java/'keytool.exe','-genkeypair','-keystore',p12,'-storetype','PKCS12','-storepass:env','CLAREIA_SIGN','-keypass:env','CLAREIA_SIGN','-alias','clareia-beta','-keyalg','RSA','-keysize','3072','-validity','11000','-dname','CN=Clareia Android Beta',env=env)
cmd=[java/'java.exe','-jar',tools/'lib/apksigner.jar']
execute(*cmd,'sign','--ks',p12,'--ks-key-alias','clareia-beta','--ks-pass','env:CLAREIA_SIGN','--v4-signing-enabled','false','--out',dest,source,env=env)
execute(*cmd,'verify','--verbose','--print-certs',dest)
execute(tools/'zipalign.exe','-c','-P','16','4',dest);print('zipalign OK')
