"""UI smoke check on disposable emulator only; does not alter phone state."""
import subprocess,sys,time,xml.etree.ElementTree as ET,re
ADB='adb'
serial=sys.argv[1]
assert serial.startswith('emulator-')
def adb(*args):return subprocess.check_output([ADB,'-s',serial,*args],text=True).strip()
def shell(*args):return adb('shell',*args)
def nodes():
 shell('uiautomator','dump','/sdcard/tabs-check.xml')
 return list(ET.fromstring(shell('cat','/sdcard/tabs-check.xml')).iter('node'))
def tap(node):
 x1,y1,x2,y2=map(int,re.findall(r'\d+',node.get('bounds')))
 shell('input','tap',str((x1+x2)//2),str((y1+y2)//2))
def button(ns,text):return next(n for n in ns if n.get('text')==text)
def tab(ns,text):return next(n for n in ns if n.get('content-desc')==text and n.get('clickable')=='true')
def value(ns):
 return next(n.get('text') for n in ns if re.fullmatch(r'\d+:\d\d',n.get('text','')))
pkg='kr.showerhelper.app'
shell('pm','grant',pkg,'android.permission.POST_NOTIFICATIONS')
shell('am','start','-n',pkg+'/.Face')
ns=nodes();start=button(ns,'Start');timer=tab(ns,'Timer');setting=tab(ns,'Setting')
tap(start);time.sleep(1);tap(setting);time.sleep(.5)
ns=nodes();assert tab(ns,'Setting').get('selected')=='true'
assert button(ns,'앱 차단') is not None
assert not any(n.get('text') in ('자동으로 시작','작동 조건','외출 시간') for n in ns)
assert not any('RSSI' in n.get('text','') or '수신 횟수' in n.get('text','') for n in ns)
print('PASS settings selected and raw diagnostics hidden',flush=True)
tap(tab(ns,'Timer'));time.sleep(1);tap(start) # Same timer control is now Pause.
ns=nodes();assert button(ns,'Resume') is not None
elapsed=value(ns);assert elapsed!='00:00',elapsed
print('PASS timer continued across tabs: '+elapsed,flush=True)
tap(tab(ns,'Setting'));time.sleep(.3);shell('input','keyevent','KEYCODE_BACK');time.sleep(.4)
ns=nodes();assert value(ns)==elapsed,(value(ns),elapsed)
assert tab(ns,'Timer').get('selected')=='true'
print('PASS paused timer preserved and Back returns to Timer',flush=True)
tap(button(ns,'Reset'));time.sleep(.4)
ns=nodes();assert value(ns)=='00:00';assert button(ns,'Start') is not None
print('PASS Reset unchanged',flush=True)
