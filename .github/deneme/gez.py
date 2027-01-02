import subprocess,re,time,os
os.makedirs('ekran',exist_ok=True)
def sh(*a,t=90):
    try: return subprocess.run(['adb','shell',*a],capture_output=True,text=True,timeout=t).stdout
    except Exception as e: return 'HATA '+str(e)
n=0
def shot(name):
    global n; n+=1
    with open(f'ekran/{n:02d}-{name}.png','wb') as f: subprocess.run(['adb','exec-out','screencap','-p'],stdout=f,timeout=60)
def dump():
    sh('uiautomator','dump','/sdcard/u.xml'); return sh('cat','/sdcard/u.xml')
def texts(x): return [t for t in re.findall(r'text="([^"]+)"',x)]
def tap(label,tries=6,scroll=True):
    for i in range(tries):
        x=dump()
        if "responding" in x:
            for b in re.findall(r'text="Wait"[^>]*bounds="([^"]+)"',x):
                q=list(map(int,re.findall(r'\d+',b))); sh('input','tap',str((q[0]+q[2])//2),str((q[1]+q[3])//2)); time.sleep(4)
            x=dump()
        for m in re.finditer(r'<node [^>]*>',x):
            s=m.group(0)
            if re.search(r'(text|content-desc)="[^"]*'+re.escape(label),s):
                a=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]+)"',s).group(1))))
                if a[3]-a[1]>10:
                    sh('input','tap',str((a[0]+a[2])//2),str((a[1]+a[3])//2)); print('BASTI',label,flush=True); time.sleep(2.5); return True
        if scroll: sh('input','swipe','500','1500','500','800','300')
        time.sleep(1.5)
    print('BULUNAMADI',label,texts(dump())[:25],flush=True); return False
print('ABI',sh('getprop','ro.product.cpu.abilist'))
sh('pm','grant','com.ozdemir.konusbakalim','android.permission.RECORD_AUDIO')
sh('settings','put','global','hide_error_dialogs','1'); time.sleep(20)
if "isn't responding" in dump(): sh('input','keyevent','4'); time.sleep(3)
sh('logcat','-c'); sh('am','start','-n','com.ozdemir.konusbakalim/.MainActivity'); time.sleep(12)
shot('acilis'); tap('Sohbet etmek istiyorum'); tap('Başlayalım'); time.sleep(2); shot('ana')
tap('Arkadaşım',scroll=False); shot('arkadas')
tap('Oliver',scroll=False); shot('oliver')
tap('Sofia',scroll=False)
sh('input','swipe','500','1700','500','500','400'); time.sleep(1); shot('arkadas-alt')
tap('Anahtarı ekle'); shot('anahtar'); tap('Vazgeç',scroll=False)
tap('Görüntüyü indir')
for i in range(60):
    x=dump()
    if 'canlı görüntü' not in x and '%' not in ' '.join(texts(x)): break
    if i%5==0: print('indirme',[t for t in texts(x) if '%' in t or 'ndirile' in t],flush=True)
    time.sleep(6)
shot('indi')
tap('İnternetsiz ders yap'); time.sleep(3); shot('ders')
for i in range(3): tap('Devam',scroll=False); time.sleep(1)
time.sleep(12)
tap('Sofia: tekrar dinle',scroll=False)
for i in range(40): shot('dudak'); time.sleep(2)
tap('Kapat',scroll=False); time.sleep(3); shot('ana')
tap('Çevirmen',scroll=False); tap('Altyazı',scroll=False); time.sleep(1); shot('altyazi'); print(texts(dump())[:40])
print('CALISIYOR',sh('pidof','com.ozdemir.konusbakalim'))
