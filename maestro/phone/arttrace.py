"""Трасса методов ART: на что поток потратил время — запуск приложения, застывший кадр.

    python -X utf8 maestro/phone/arttrace.py <файл.trace> [поток=main] [строк=40] [метод …]

Снять трассу холодного запуска (приложение отладочное; навык телефонов, PH-76):

    adb -s <телефон> shell "am force-stop io.tima.app.v2; am start -n io.tima.app.v2/io.tima.app.MainActivity; \\
        while [ -z \\"\\$(pidof io.tima.app.v2)\\" ]; do :; done; \\
        am profile start --sampling 1000 io.tima.app.v2 /data/local/tmp/tima.trace; sleep 14; am profile stop io.tima.app.v2"
    # файл дописывается несколько секунд — дождаться, пока он перестанет быть пустым и расти
    adb -s <телефон> pull /data/local/tmp/tima.trace .
    adb -s <телефон> shell rm -f /data/local/tmp/tima.trace

Что печатает:
  — методы потока по времени «вместе с вызванными» (настенные часы);
  — методы по времени «сами по себе»: здесь видно ожидание замка, арифметику, открытие файлов;
  — для каждого названного метода — кто его зовёт: цепочки только из кадров `io.tima.*` и `io.kodium.*`.

Выборка сама замедляет приложение — на слабом телефоне в полтора-два раза. Верить долям, а не секундам;
секунды сверять с журналом приложения, снятым без трассы.

Первое применение — беда doc_mig/БЕДЫ/2026-12-31-запуск-redmi-шесть-секунд.md.
"""
import collections
import struct
import sys


def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    path = sys.argv[1]
    want = sys.argv[2] if len(sys.argv) > 2 else "main"
    top_n = int(sys.argv[3]) if len(sys.argv) > 3 else 40
    targets = sys.argv[4:]

    data = open(path, "rb").read()
    end = data.index(b"\n*end\n") + len(b"\n*end\n")
    head = data[:end].decode("utf-8", errors="replace").split("\n")
    threads, methods = {}, {}
    section = None
    for line in head:
        if line.startswith("*"):
            section = line[1:]
            continue
        if section == "threads" and "\t" in line:
            tid, name = line.split("\t", 1)
            threads[int(tid)] = name
        elif section == "methods" and "\t" in line:
            parts = line.split("\t")
            methods[int(parts[0], 16)] = (parts[1] + "." + parts[2]) if len(parts) > 2 else parts[1]
    clock = next((line.split("=")[1] for line in head if line.startswith("clock=")), "dual")

    magic, version, offset = struct.unpack_from("<IHH", data, end)
    if magic != 0x574F4C53:
        raise SystemExit("не трасса методов ART: %s" % path)
    size = struct.unpack_from("<H", data, end + 16)[0] if version >= 2 else (14 if clock == "dual" else 10)
    pos = end + offset
    ids = [t for t, n in threads.items() if n == want]
    if not ids:
        raise SystemExit("потока «%s» в трассе нет; есть: %s" % (want, ", ".join(sorted(set(threads.values())))[:400]))
    tid_want = ids[0]

    incl = collections.Counter()      # метод -> время вместе с вызванными, мкс
    own = collections.Counter()       # метод -> время без вызванных
    calls = collections.Counter()
    tree = collections.Counter()      # цепочка своих кадров + метод -> время вместе с вызванными
    stack = []                        # [метод, время входа, время вызванных]
    first = last = None
    count = 0

    def ours(name):
        return name.startswith(("io.tima.", "io.kodium.")) and "$r8$lambda" not in name and "ExternalSyntheticLambda" not in name

    while pos + size <= len(data):
        if clock == "dual":
            tid, action_word, _cpu, wall = struct.unpack_from("<HIII", data, pos)
        else:
            tid, action_word, wall = struct.unpack_from("<HII", data, pos)
        pos += size
        if tid != tid_want:
            continue
        count += 1
        method, action = action_word & ~3, action_word & 3
        first = wall if first is None else first
        last = wall
        if action == 0:
            stack.append([method, wall, 0])
            continue
        # выход или раскрутка стека: закрываем кадры до названного метода
        while stack:
            m, entered, kids = stack.pop()
            spent = wall - entered
            name = methods.get(m, hex(m))
            if not any(frame[0] == m for frame in stack):      # рекурсию дважды не считать
                incl[name] += spent
            own[name] += spent - kids
            calls[name] += 1
            chain = tuple(x for x in (methods.get(frame[0], hex(frame[0])) for frame in stack) if ours(x))
            tree[chain + (name,)] += spent
            if stack:
                stack[-1][2] += spent
            if m == method:
                break

    total = (last - first) if count else 0
    print("поток %s: записей %d, от первой до последней %.2f с" % (want, count, total / 1e6))
    if top_n:
        print("\n— вместе с вызванными, с —")
        for name, spent in incl.most_common(top_n):
            print("%7.2f  %5d×  %s" % (spent / 1e6, calls[name], name[:150]))
        print("\n— сами по себе, с —")
        for name, spent in own.most_common(25):
            print("%7.2f  %s" % (spent / 1e6, name[:150]))
    for target in targets:
        chains = collections.Counter()
        for chain, spent in tree.items():
            if chain[-1].endswith(target):
                short = [x.replace("io.tima.", "").replace("io.kodium.", "kodium.") for x in chain[-11:]]
                chains[" > ".join(short)] += spent
        print("\n— кто зовёт %s (вместе с вызванными, с) —" % target)
        for chain, spent in chains.most_common(8):
            print("%6.2f  %s" % (spent / 1e6, chain[:520]))


if __name__ == "__main__":
    main()
