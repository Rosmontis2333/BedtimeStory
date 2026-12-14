import hashlib
import re
import sys
import zipfile
from pathlib import Path


def digest(archive, name):
    with archive.open(name) as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


with zipfile.ZipFile(sys.argv[1]) as apk, zipfile.ZipFile(sys.argv[2]) as model:
    assert digest(apk, 'assets/model.qtts') == digest(model, 'assets/voxcpm2.qtts')
    expected = {name.split('/')[-1] for name in model.namelist() if name.startswith('assets/accel/qnn/')}
    rows = apk.read('assets/backend.txt').decode().splitlines()
    assert rows[:2] == ['model-v1', 'gen=gen_cba17ceac5c3a0e6']
    for row in rows[2:]:
        name, size, sha = row.split('\t')
        expected.remove(name)
        entry = 'assets/graphs/' + name
        assert apk.getinfo(entry).file_size == int(size)
        assert digest(apk, entry) == sha == digest(model, 'assets/accel/qnn/' + name)
    assert not expected
    bridge = apk.read('lib/arm64-v8a/libvoice_jni.so')
    source = (Path(__file__).resolve().parents[1] / 'src/EngineBridge.java').read_text()
    for method in re.findall(r'native \w+ (\w+)\(', source):
        assert b'Java_io_bellbird_tts_EngineBridge_' + method.encode() + b'\0' in bridge, method
    if len(sys.argv) > 3:
        assert apk.read('assets/ros.wav') == Path(sys.argv[3]).read_bytes()
    if len(sys.argv) > 4:
        for index in range(1,9):
            leaf = f'ros{index}.wav'
            assert apk.read('assets/'+leaf) == (Path(sys.argv[4]) / leaf).read_bytes()
    print('Model, graphs, JNI exports and supplied sample verified')
