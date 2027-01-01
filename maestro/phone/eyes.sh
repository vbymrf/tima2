# Холодный запуск глазами человека: снимки экрана подряд с самого нажатия (навык телефонов, PH-78).
#
#     sh maestro/phone/eyes.sh <телефон> <каталог для снимков>
#
# Печатает время каждого снимка от «am start» и отмечает, где экран изменился; смены кадра складывает в одну
# картинку <каталог>.png. Каталог очищается. Экран телефона должен быть включён и разблокирован.
#
# Журнал приложения говорит, когда экран построен, `am start -W` — когда нарисован первый кадр. Когда человек
# увидел строки, не говорит ни то, ни другое. Шаг съёмки на слабом телефоне 0,6 с, и сама она запуск замедляет:
# сравнивать варианты между собой, снятые одинаково, а не с числами из журнала.
export MSYS_NO_PATHCONV=1
[ -z "$2" ] && { sed -n '2,11p' "$0"; exit 1; }
D=$1; OUT=$2; APP=io.tima.app.v2
mkdir -p "$OUT" && rm -f "$OUT"/*.raw.gz "$OUT"/*.t "$OUT"/t0
adb -s "$D" shell "rm -rf /data/local/tmp/eyes; mkdir -p /data/local/tmp/eyes; cd /data/local/tmp/eyes; am force-stop $APP; sleep 2; date +%s%3N > t0; am start -n $APP/io.tima.app.MainActivity >/dev/null; i=10; while [ \$i -lt 34 ]; do date +%s%3N > \$i.t; screencap \$i.raw; i=\$((i+1)); done; for f in *.raw; do gzip -1 \$f; done"
adb -s "$D" pull /data/local/tmp/eyes/. "$OUT" >/dev/null
adb -s "$D" shell rm -rf /data/local/tmp/eyes
python -X utf8 - "$OUT" <<'EOF'
import glob, gzip, os, struct, sys, zlib

d = sys.argv[1].rstrip('/')
start = int(open(d + '/t0').read())
last, tiles = None, []
STEP = 4                                # каждая четвёртая точка: для сравнения и обзора хватает
for path in sorted(glob.glob(d + '/*.raw.gz')):
    data = gzip.open(path).read()
    name = os.path.basename(path)[:2]
    w, h = struct.unpack('<II', data[:8])
    off = len(data) - w * h * 4
    rows = []
    for y in range(0, h - STEP + 1, STEP):
        row = data[off + y * w * 4: off + (y + 1) * w * 4]
        rows.append(b''.join(row[x * 4:x * 4 + 3] for x in range(0, w, STEP)))
    body = b''.join(rows[20:])          # без строки часов
    at = int(open(d + '/' + name + '.t').read()) - start
    same = last is not None and sum(a != b for a, b in zip(body[::7], last[::7])) < 40
    print('%s %6d мс %s' % (name, at, '=' if same else 'изменилось'))
    if not same:
        tiles.append((at, rows))
    last = body
tiles = tiles[:9]
if tiles:
    gap = b'\xff\x00\x00' * 4
    height = len(tiles[0][1])
    raw = b''.join(b'\0' + gap.join(t[1][y] for t in tiles) for y in range(height))
    width = (len(tiles[0][1][0]) + len(gap)) * len(tiles) // 3 - 4

    def chunk(kind, body):
        return struct.pack('>I', len(body)) + kind + body + struct.pack('>I', zlib.crc32(kind + body))

    with open(d + '.png', 'wb') as out:
        out.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', width, height, 8, 2, 0, 0, 0))
                  + chunk(b'IDAT', zlib.compress(raw, 6)) + chunk(b'IEND', b''))
    print('смены кадра:', [t[0] for t in tiles], d + '.png')
EOF
