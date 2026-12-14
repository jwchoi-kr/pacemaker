"""Destructive only to the dedicated validation app on a specified emulator.
Seeds post-BLE arrival state; does not claim to test the BLE hardware path.
"""
import shlex, subprocess, time, sys, pathlib, xml.etree.ElementTree as ET, re
ADB='adb'
serial=sys.argv[1]
assert serial.startswith('emulator-'), 'Never seed state on a real phone'
pkg='kr.showerhelper.app.validation'
component=pkg+'/kr.showerhelper.app.ShowerAccessibilityService'
def adb(*args, input=None):
 return subprocess.check_output([ADB,'-s',serial,*args],input=input,text=True).strip()
def shell(*args):return adb('shell',shlex.join(args))
def top():
 return '\n'.join(x for x in shell('dumpsys','activity','activities').splitlines() if 'topResumedActivity=' in x)
def wait_face():
 for _ in range(30):
  if 'kr.showerhelper.app.Face' in top(): return
  time.sleep(.2)
 raise AssertionError('No redirect: '+top())
def state():return shell('run-as',pkg,'cat','shared_prefs/lock.xml')
def seed():
 shell('settings','put','secure','enabled_accessibility_services','')
 shell('am','force-stop',pkg)
 boot=shell('settings','get','global','boot_count')
 xml=f'<map><int name="boot" value="{boot}"/><boolean name="locked" value="false"/><boolean name="test" value="true"/><string name="pending">2026-11-24</string></map>'
 shell('run-as',pkg,'mkdir','-p','shared_prefs')
 adb('shell','run-as',pkg,'sh','-c',"'cat > shared_prefs/lock.xml'",input=xml)
 adb('shell','run-as',pkg,'sh','-c',"'cat > shared_prefs/watch.xml'",input='<map/>')
 shell('am','start','-n',pkg+'/kr.showerhelper.app.SetupActivity')
 time.sleep(.5)
 shell('input','keyevent','KEYCODE_HOME')
 time.sleep(.5)
 # No permission: pending state cannot bring an activity to the foreground.
 assert 'kr.showerhelper.app.Face' not in top(), top()
 shell('settings','put','secure','enabled_accessibility_services',component)
 shell('settings','put','secure','accessibility_enabled','1')
 wait_face()
 for _ in range(20):
  if 'name="locked" value="true"' in state():break
  time.sleep(.1)
 assert 'name="locked" value="true"' in state(),state()
print(adb('install','-r',str(pathlib.Path(__file__).resolve().parents[1]/'app/build/outputs/apk/debug/app-debug.apk')),flush=True)
shell('input','keyevent','KEYCODE_WAKEUP');shell('wm','dismiss-keyguard')
seed()
print('PASS: no service -> no redirect; service connected -> pending arrival enters Face',flush=True)
assert shell('dpm','list-owners')=='no owners'
for name, command in [('home',('input','keyevent','KEYCODE_HOME')),('settings',('am','start','-a','android.settings.SETTINGS'))]:
 shell(*command);time.sleep(.4);wait_face();print('PASS redirect: '+name,flush=True)
shell('uiautomator','dump','/sdcard/guard-ui.xml')
root=ET.fromstring(shell('cat','/sdcard/guard-ui.xml'))
button=next(n for n in root.iter('node') if n.get('text')=='Start')
x1,y1,x2,y2=map(int,re.findall(r'\d+',button.get('bounds')))
shell('input','tap',str((x1+x2)//2),str((y1+y2)//2))
print('Started validation timer; waiting for real 30-second completion',flush=True)
for _ in range(40):
 if 'name="locked" value="false"' in state():break
 time.sleep(1)
else:raise AssertionError('Timer never released: '+state())
shell('input','keyevent','KEYCODE_HOME');time.sleep(1.5)
assert 'kr.showerhelper.app.Face' not in top(),top()
print('PASS timer completion -> home usable; evening quota retained',flush=True)
assert '<string>2026-11-24</string>' in state(),state()
print('ALL ACCESSIBILITY EMULATOR CHECKS PASSED',flush=True)
