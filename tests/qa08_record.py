"""Record silent UI demonstrations on the isolated emulator."""
import argparse
import subprocess
import time
from qa08_ui import adb, ADB, OUT


def tap(x, y):
    adb('shell', 'input', 'tap', str(x), str(y))


def pause(seconds=1):
    time.sleep(seconds)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('mode', choices=['export', 'playback'])
    a = p.parse_args()
    remote = '/sdcard/qa08-' + a.mode + '.mp4'
    proc = subprocess.Popen(ADB + ['shell', 'screenrecord', '--size', '720x1280',
        '--bit-rate', '3000000', '--time-limit', '35' if a.mode == 'playback' else '20', remote])
    pause(2)
    if a.mode == 'export':
        tap(500, 1110)  # export setting
        pause(2)
        tap(500, 957)   # choose location
        pause(2)
        tap(930, 1790)  # save
        pause(5)
    else:
        tap(540, 1740)  # play
        pause(12)
        adb('shell', 'input', 'keyevent', '3')
        pause(2)
        adb('shell', 'input', 'swipe', '530', '0', '530', '1500', '650')
        pause(2)
        adb('shell', 'cmd', 'statusbar', 'expand-notifications')
        pause(2)
        (OUT / 'screens' / 'playback-notification.png').write_bytes(adb('exec-out', 'screencap', '-p'))
        tap(930, 740)  # pause in the media control
        pause(4)
    proc.wait(timeout=35)
    subprocess.run(ADB + ['pull', remote, str(OUT / (a.mode + '.mp4'))], check=True)


if __name__ == '__main__':
    main()
