import sys
for f in sys.argv[1:]:
    s=open(f,encoding='utf-8').read(); i=0; n=len(s); b=p=0; st=None
    while i<n:
        c=s[i]
        if st=='lc':
            if c=='\n': st=None
        elif st=='bc':
            if s.startswith('*/',i): st=None; i+=1
        elif st in('"',"'"):
            if c=='\\': i+=1
            elif c==st: st=None
        else:
            if s.startswith('//',i): st='lc'; i+=1
            elif s.startswith('/*',i): st='bc'; i+=1
            elif c in'"\'': st=c
            elif c=='{': b+=1
            elif c=='}': b-=1
            elif c=='(': p+=1
            elif c==')': p-=1
        i+=1
    print(f.split('/')[-1], 'llaves',b,'paréntesis',p)
