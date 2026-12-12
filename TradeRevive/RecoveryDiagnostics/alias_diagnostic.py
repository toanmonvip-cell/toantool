# Compilation-only alias of a package which is shadowed by fields in decompiled sources.
# Never execute the generated JARs or classes. Original archives are read-only.
from pathlib import Path
import zipfile,struct,re
root=Path(__file__).resolve().parent
pkg='IIlIiIliiiillIi1lilii1lill1I'
alias='recovery_compile_only_namespace'
def remap(data):
    if data[:4]!=b'\xca\xfe\xba\xbe': raise ValueError('class magic')
    n=int.from_bytes(data[8:10],'big'); p=10; o=bytearray(data[:10]); i=1
    while i<n:
        tag=data[p];p+=1;o.append(tag)
        if tag==1:
            l=int.from_bytes(data[p:p+2],'big');p+=2;v=data[p:p+l];p+=l
            v=v.replace((pkg+'/').encode(),(alias+'/').encode()).replace((pkg+'.').encode(),(alias+'.').encode())
            o.extend(struct.pack('>H',len(v)));o.extend(v)
        else:
            l={3:4,4:4,5:8,6:8,7:2,8:2,9:4,10:4,11:4,12:4,15:3,16:2,17:4,18:4,19:2,20:2}[tag]
            o.extend(data[p:p+l]);p+=l
            if tag in (5,6):i+=1
        i+=1
    return bytes(o)+data[p:]
(root/'alias_jars').mkdir(exist_ok=True)
for jar in sorted((root/'jars').glob('*.jar')):
    with zipfile.ZipFile(jar) as z,zipfile.ZipFile(root/'alias_jars'/jar.name,'w',zipfile.ZIP_DEFLATED) as out:
        for n in z.namelist():
            if n.endswith('.class'):
                out.writestr(n.replace(pkg+'/',alias+'/',1) if n.startswith(pkg+'/') else n,remap(z.read(n)))
(root/'alias_src').mkdir(exist_ok=True)
for f in (root/'work').glob('*.java'):
    s=f.read_text();s=re.sub(r'(?<![\w.])'+re.escape(pkg)+r'\.',alias+'.',s);(root/'alias_src'/f.name).write_text(s)
