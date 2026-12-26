# sha256 of a file, for the unit's micropython (M.I.B.) and CPython alike
#   sha256.py FILE              prints its checksum
#   sha256.py unpack FILE DIR   takes apart what the customizer packed for the own menus (a line "NAME SIZE" for each file, an
#                               empty line, the bytes) and reads it all again: prints "ok N", N files, only if every byte is there
import sys
try:
    import hashlib
except ImportError:
    import uhashlib as hashlib
try:
    import binascii
except ImportError:
    import ubinascii as binascii


def each(pack, folder, mode):
    f = open(pack, 'rb')
    names = []
    while True:
        line = f.readline().decode().split()
        if not line:
            break
        if len(line) != 2 or not all([c in 'abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_.' for c in line[0]]):
            raise ValueError('not a pack')
        names.append((line[0], int(line[1])))
    for name, left in names:
        g = open(folder + '/' + name, mode)
        while left:
            b = f.read(min(left, 32768))
            if not b:
                raise ValueError('the pack ends early')
            left -= len(b)
            if mode == 'wb':
                g.write(b)
            elif g.read(len(b)) != b:
                raise ValueError(name + ' is not as it was packed')
        if mode == 'rb' and g.read(1):
            raise ValueError(name + ' is too long')
        g.close()
    if f.read(1):
        raise ValueError('the pack is too long')
    f.close()
    return len(names)


if sys.argv[1] == 'unpack':
    each(sys.argv[2], sys.argv[3], 'wb')
    print('ok', each(sys.argv[2], sys.argv[3], 'rb'))
    sys.exit(0)
h = hashlib.sha256()
f = open(sys.argv[1], 'rb')
while True:
    b = f.read(65536)
    if not b:
        break
    h.update(b)
f.close()
print(binascii.hexlify(h.digest()).decode())
