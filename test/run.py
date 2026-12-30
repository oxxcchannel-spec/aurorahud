import subprocess,json,time,re,random,threading,queue,os
OUT='/tmp/out/'; bad=0; log=open(OUT+'test.log','w')
def say(*a):
    print(*a,flush=True); print(*a,file=log,flush=True)
def ck(n,ok):
    global bad
    say(('ок    ' if ok else 'ПЛОХО ')+n)
    if not ok: bad+=1
def adb(*a,t=60):
    try: return subprocess.run(['adb']+list(a),capture_output=True,text=True,timeout=t).stdout
    except subprocess.TimeoutExpired: return ''
n=0
def shot(name):
    global n; n+=1
    d=subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout; open(f'{OUT}{n:02d}_{name}.png','wb').write(d)
def dump():
    for _ in range(4):
        adb('shell','uiautomator','dump','/sdcard/u.xml'); x=adb('shell','cat','/sdcard/u.xml')
        if '<node' in x: return x
        time.sleep(.5)
    return ''
def find(w,x=None):
    x=x or dump()
    for m in re.finditer(r'<node[^>]*>',x):
        s=m.group(0); t=re.search(r' text="([^"]*)"',s).group(1); d=re.search(r'content-desc="([^"]*)"',s).group(1)
        if w in (t,d) or (w.endswith('*') and (t.startswith(w[:-1]) or d.startswith(w[:-1])) ):
            b=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',s).group(1)))); return (b[0]+b[2])//2,(b[1]+b[3])//2
def tap(w,wait=12):
    e=time.time()+wait
    while time.time()<e:
        p=find(w)
        if p: adb('shell','input','tap',str(p[0]),str(p[1])); time.sleep(.7); return True
        time.sleep(.5)
    say('  не нашёл',w); return False
def seen(w,wait=15):
    e=time.time()+wait
    while time.time()<e:
        if find(w): return True
        time.sleep(.5)
    return False
sfx=str(random.randint(10000,99999)); PEER='Friend'+sfx; ME='tel_'+sfx
p=subprocess.Popen(['java','-cp','/tmp/peer:/tmp/lib/*','Peer',PEER],stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=open(OUT+'peer.log','w'),text=True,bufsize=1)
def peer(c='st x'):
    p.stdin.write(c+'\n'); p.stdin.flush()
    while True:
        l=p.stdout.readline()
        if not l: raise SystemExit('peer умер')
        if l[0]=='@': return json.loads(l[1:])
def until(f,wait=30):
    e=time.time()+wait
    while time.time()<e:
        s=peer()
        if f(s): return True
        time.sleep(.4)
    return False
try:
    say(adb('install','-r','-g','app/build/outputs/apk/debug/app-debug.apk',t=200)); adb('logcat','-c')
    adb('shell','am','start','-n','kz.alish.craftofon/kz.alish.craftofon.app.MainActivity'); time.sleep(5); shot('hello')
    tap('Имя'); adb('shell','input','text',ME); time.sleep(1); adb('shell','input','keyevent','4'); time.sleep(1); tap('Начать'); time.sleep(3); shot('main')
    ck('приложение на связи',seen('на связи',40)); ck('друг на связи',until(lambda s:s['online'],30))
    peer('add '+ME); ck('просьба друга пришла',seen('Принять '+PEER,40)); shot('request'); tap('Принять '+PEER)
    ck('в книжке, в игре',seen('в игре',40)); shot('book'); ck('друг видит телефон',until(lambda s:s['online2'],40))
    peer('text Привет из игры! Как дела?'); ck('сообщение видно',seen('Недавние 1',20)); tap('Чат '+PEER); time.sleep(1.5)
    tap('Сообщение'); adb('shell','input','text','hello_from_phone'); tap('Отправить',5); ck('ответ дошёл',until(lambda s:'hello_from_phone' in json.dumps(s.get('msg',{})),20)); time.sleep(1); shot('chat')
    adb('shell','input','keyevent','4'); time.sleep(1); 
    if find('Назад'): tap('Назад')
    adb('shell','am','start','--ez','fake','true','-n','kz.alish.craftofon/kz.alish.craftofon.app.MainActivity'); time.sleep(1)
    # звоню я
    tap('Звонок '+PEER); time.sleep(2); shot('dial'); ck('у друга звонит',until(lambda s:s.get('call',{}).get('from') not in (None,s['me']) ,20)); peer('zero x'); peer('accept audio')
    ck('разговор идёт',until(lambda s:s['mic'],25)); ck('таймер на экране',seen('0:*',20)); time.sleep(5); shot('talk'); s=peer(); ck('друг слышит голос: %d'%s['voice'],s['voice']>100)
    peer('video x'); time.sleep(4); shot('friend_video'); tap('Камера'); time.sleep(7); shot('both_video'); s=peer(); ck('друг видит камеру: %d'%s['frames'],s['frames']>10)
    tap('Микрофон'); time.sleep(1); ck('друг видит «без звука»',until(lambda s:'"muted": true' in json.dumps(s['call']),10)); shot('muted'); tap('Без звука')
    tap('Завершить'); ck('конец у друга',until(lambda s:not s['mic'],15)); time.sleep(1)
    # звонят мне, приложение свёрнуто и экран погашен
    adb('shell','input','keyevent','3'); time.sleep(1); adb('shell','input','keyevent','26'); time.sleep(4)
    peer('dial video'); ck('экран включился сам',seen('Ответить',25)); shot('incoming'); peer('zero x'); tap('С видео'); ck('ответил — говорим',until(lambda s:s['mic'],25)); time.sleep(8); shot('incoming_talk'); s=peer(); ck('видео с телефона: %d'%s['frames'],s['frames']>10)
    peer('hangup x'); time.sleep(3); shot('after')
    adb('shell','input','keyevent','82'); adb('shell','am','start','-n','kz.alish.craftofon/kz.alish.craftofon.app.MainActivity'); time.sleep(2)
    peer('dial audio'); ck('звонок в открытое приложение',seen('Ответить',20)); shot('incoming2'); tap('Отклонить'); ck('друг узнал об отказе',until(lambda s:s.get('ended',{}).get('why')=='declined',15))
    tap('Недавние*'); time.sleep(1); shot('recent'); tap('Опции'); time.sleep(1); shot('options'); tap('Книжка'); tap('+ Добавить друга'); time.sleep(1); shot('add'); tap('Отмена')
    # пропал из процессов: служба поднимается заново
    adb('shell','input','keyevent','3'); time.sleep(1); adb('shell','am','kill','kz.alish.craftofon'); time.sleep(3); ck('служба жива в фоне','PhoneService' in adb('shell','dumpsys','activity','services','kz.alish.craftofon'))
    # эхо-проверка
    adb('shell','am','start','-n','kz.alish.craftofon/kz.alish.craftofon.app.MainActivity'); time.sleep(2); tap('Звонок Проверка связи'); ck('проверка связи отвечает',seen('0:*',15)); tap('Завершить')
except Exception as e:
    import traceback; say(traceback.format_exc()); bad+=1
L=adb('logcat','-d',t=60); open(OUT+'logcat.log','w').write('\n'.join(l for l in L.split('\n') if 'Craftofon' in l or 'AndroidRuntime' in l or 'craftofon' in l)[-60000:])
nums=re.findall(r'отправлено (\d+), сыграно (\d+)',L)+re.findall(r'(видео): отправлено \d+, принято (\d+)',L); say(nums); ck('я слышу голос',any(int(b)>200 for a,b in nums if a!='видео')); ck('я вижу видео друга',any(int(b)>20 for a,b in nums if a=='видео'))
ck('не падало','FATAL EXCEPTION' not in L)
try:
    import glob
    B=sorted(glob.glob(os.environ['ANDROID_HOME']+'/build-tools/*'))[-1]
    subprocess.run('keytool -genkeypair -keystore /tmp/t.p12 -storepass android -alias a -keyalg RSA -keysize 2048 -dname CN=t',shell=True,check=True)
    subprocess.run([B+'/apksigner','sign','--ks','/tmp/t.p12','--ks-pass','pass:android','--out','/tmp/rel.apk',glob.glob('app/build/outputs/apk/release/*.apk')[0]],check=True)
    adb('uninstall','kz.alish.craftofon'); say(adb('install','-g','/tmp/rel.apk',t=200)); adb('logcat','-c'); adb('shell','am','start','-n','kz.alish.craftofon/kz.alish.craftofon.app.MainActivity'); time.sleep(4)
    tap('Имя'); adb('shell','input','text',ME+'r'); time.sleep(1); adb('shell','input','keyevent','4'); time.sleep(1); tap('Начать'); ck('сборка для телефона: на связи',seen('на связи',40)); tap('Видео Проверка связи'); ck('и звонит',seen('0:*',15)); time.sleep(3); shot('release'); ck('и не падает','FATAL EXCEPTION' not in adb('logcat','-d'))
except Exception as e: ck('сборка для телефона '+repr(e),False)
say('ошибок',bad)
