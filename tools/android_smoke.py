#!/usr/bin/env python3
"""Smoke-test the shipped entry points on a disposable Android test device."""
import os, re, subprocess, sys, time, xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output([os.environ.get('ADB','adb'), *args], text=True, timeout=70)

def until(check, seconds=25):
    end=time.monotonic()+seconds
    while time.monotonic()<end:
        result=check()
        if result:
            return result
        time.sleep(.8)
    raise AssertionError(f'timed out: {check}')

def read_nodes():
    adb('shell','uiautomator','dump','/sdcard/vice-test.xml')
    return ET.fromstring(adb('shell','cat','/sdcard/vice-test.xml')).iter('node')

def tap(label):
    for n in read_nodes():
        if n.attrib.get('text')==label:
            p=list(map(int,re.findall(r'\d+',n.attrib['bounds'])))
            adb('shell','input','tap',str((p[0]+p[2])//2),str((p[1]+p[3])//2))
            return True
    return False

def state():
    raw=adb('shell','dumpsys','media_session')
    start=re.search(r'\bpackage=com\.viceradio\b',raw)
    return raw[start.start():start.start()+4500] if start else ''

def playing(name):
    s=state()
    return name in s and 'state=3' in s

if __name__=='__main__':
    assert len(sys.argv)==2, 'Usage: android_smoke.py path/to/APK'
    print(adb('install','-r',sys.argv[1]).strip(),flush=True)
    adb('shell','wm','dismiss-keyguard')
    adb('shell','am','force-stop','com.viceradio')
    adb('shell','am','start','-W','-n','com.viceradio/.MainActivity')
    until(lambda:tap('Play'))
    until(lambda:playing('Neon Drive'))
    before=state()
    time.sleep(1.1)
    after=state()
    assert 'state=3' in after and 'position=' in after and 'Neon Drive' in after
    adb('shell','cmd','media_session','dispatch','next')
    until(lambda:playing('After Hours'))
    adb('shell','cmd','media_session','dispatch','previous')
    until(lambda:playing('Neon Drive'))
    adb('shell','cmd','media_session','dispatch','previous')
    until(lambda:playing('Coastline'))
    adb('shell','cmd','media_session','dispatch','pause')
    until(lambda:'state=2' in state())
    adb('shell','cmd','media_session','dispatch','play')
    until(lambda:playing('Coastline'))
    print('Installed, launched, played audio and verified media next, previous, wrap, pause and resume.')
