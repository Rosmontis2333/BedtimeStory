import hashlib
import sys
import zipfile


def bundle(source, target):
    with open(source, 'rb') as stream:
        if hashlib.file_digest(stream, 'sha256').hexdigest() != 'cba17ceac5c3a0e6d9d0f3f90f18df2f1917576ae0933adf88df1e002340bba3':
            raise ValueError('Unexpected model pack')
    manifest = ['model-v1', 'gen=gen_cba17ceac5c3a0e6']
    with zipfile.ZipFile(source) as pack, zipfile.ZipFile(target, 'a') as output:
        for name in pack.namelist():
            if name.startswith('assets/accel/qnn/'):
                leaf = name.split('/')[-1]
                destination = 'assets/graphs/' + leaf
            elif name == 'assets/voxcpm2.qtts':
                destination = 'assets/model.qtts'
            else:
                continue
            digest = hashlib.sha256()
            with pack.open(name) as stream, output.open(destination, 'w') as asset:
                while data := stream.read(1024 * 1024):
                    asset.write(data)
                    digest.update(data)
            if destination != 'assets/model.qtts':
                manifest.append(f'{leaf}\t{pack.getinfo(name).file_size}\t{digest.hexdigest()}')
        output.writestr('assets/backend.txt', '\n'.join(manifest) + '\n')


if __name__ == '__main__':
    bundle(*sys.argv[1:])
