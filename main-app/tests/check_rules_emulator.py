"""Read-only rules navigation smoke check; run only on a disposable emulator."""
import subprocess,time,sys,re,pathlib,xml.etree.ElementTree as ET
adb='adb'
serial=sys.argv[1];assert serial.startswith('emulator-')
base=pathlib.Path(__file__).resolve().parents[1]
def run(*args):return subprocess.check_output([adb,'-s',serial,*args],text=True)
def shell(*args):return run('shell',*args)
def nodes():
 shell('uiautomator','dump','/sdcard/rules-ui.xml')
 return list(ET.fromstring(shell('cat','/sdcard/rules-ui.xml')).iter('node'))
def click(n):
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));shell('input','tap',str((x1+x2)//2),str((y1+y2)//2))
def screenshot(name):
 with open(base/'verification/rules'/name,'wb') as f:subprocess.run([adb,'-s',serial,'exec-out','screencap','-p'],stdout=f,check=True)
for _ in range(40):
 p=subprocess.run([adb,'-s',serial,'shell','getprop','sys.boot_completed'],capture_output=True,text=True)
 if p.stdout.strip()=='1':break
 time.sleep(1)
else:raise AssertionError('Emulator not ready')
print(run('install','-r',str(base/'app/build/outputs/apk/release/app-release.apk')),flush=True)
shell('input','keyevent','KEYCODE_WAKEUP');shell('wm','dismiss-keyguard')
shell('am','start','-n','kr.showerhelper.app/.SetupActivity')
ns=nodes();click(next(n for n in ns if n.get('text')=='잠금 규칙'))
ns=nodes();assert any(n.get('text')=='18:00 – 01:00' for n in ns)
texts={n.get('text') for n in ns}
for title in ['08:30 – 13:00','20분 이상 미수신','4시간 이상 미수신','귀가 후 비콘 30초 연속 수신','타이머 누적 10분 · 일시정지 제외']:
 assert title in texts,title
click(next(n for n in ns if n.get('content-desc')=='설정으로 돌아가기'))
ns=nodes();assert any(n.get('text')=='앱 차단' for n in ns)
click(next(n for n in ns if n.get('text')=='잠금 규칙'))
ns=nodes();click(next(n for n in ns if n.get('content-desc')=='Setting'))
ns=nodes();assert any(n.get('text')=='앱 차단' for n in ns)
click(next(n for n in ns if n.get('text')=='잠금 규칙'))
ns=nodes();click(next(n for n in ns if n.get('content-desc')=='Timer'))
ns=nodes();assert any(n.get('text')=='Start' for n in ns)
print('PASS rules entry, all sections, header back, Setting tab, Timer tab',flush=True)
