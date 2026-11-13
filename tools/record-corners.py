"""Record the device-specific corner gesture, retaining only the finished video."""
import argparse
from datetime import datetime
from pathlib import Path
import subprocess
import tempfile
import time
import uuid

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', help='ADB device serial; otherwise use the ADB default')
    parser.add_argument('--output', help='Output directory, relative to the repository root')
    args = parser.parse_args()
    session = datetime.now().strftime('%Y%m%d-%H%M%S') + '-' + uuid.uuid4().hex[:8]
    output = ROOT / (args.output or f'evidence/record-corners/{session}')
    destination = output / 'corner-stable.mp4'
    if destination.exists():
        raise FileExistsError(destination)
    prefix = ['adb'] + (['-s', args.serial] if args.serial else [])

    def adb(*command):
        return subprocess.run(prefix + list(command), check=True, capture_output=True, text=True).stdout

    scratch_root = ROOT / '.tmp'
    scratch_root.mkdir(exist_ok=True)
    remote = '/data/local/tmp/soundbar-corners-' + uuid.uuid4().hex + '.mp4'
    with tempfile.TemporaryDirectory(prefix='record-corners-', dir=scratch_root) as scratch:
        record = None
        try:
            adb('shell', 'input', 'keyevent', '224')
            adb('shell', 'input', 'keyevent', '4')
            adb('shell', 'input', 'keyevent', '25')
            time.sleep(.6)
            record = subprocess.Popen(prefix + ['shell', 'screenrecord', '--time-limit', '5', remote])
            time.sleep(.6)
            adb('shell', 'input', 'tap', '1131', '1229')
            if record.wait(timeout=12) != 0:
                raise RuntimeError('Device screenrecord failed')
            video = Path(scratch) / 'corner-stable.mp4'
            adb('pull', remote, str(video))
            output.mkdir(parents=True, exist_ok=True)
            video.replace(destination)
            print('Saved:', destination)
            print(adb('shell', 'cmd', 'media_session', 'volume', '--stream', '3', '--get'))
        finally:
            try:
                if record is not None and record.poll() is None:
                    record.terminate()
                    try:
                        record.wait(timeout=5)
                    except subprocess.TimeoutExpired:
                        record.kill()
                        record.wait()
            finally:
                adb('shell', 'rm', '-f', remote)


if __name__ == '__main__':
    main()
