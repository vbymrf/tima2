"""Сверка переноса: у среза «перенос без изменения поведения» надписи, строки журнала и метки — те же.

    python -X utf8 .cursor/skills/adaptive-test-runner/project/scripts/move_check.py <было> [<стало>]

`<было>` и `<стало>` — коммиты; без `<стало>` сравнивается рабочее дерево. Считается по рабочему коду
каталога `client/shared/src` (другой — ключом `--path`), тесты не считаются.

Что сверяется, каждое — как набор с повторами:

- строковые литералы — это и есть тексты журнала, метки `testTag`, ключи настроек, адреса;
- обращения к словарю — цепочки от `Tima.words` и от имён со словом `words`;
- вызовы `Journal.note(`, `testTag(`, коды `LogCode.*`, `LaunchedEffect(`, `DisposableEffect(`,
  `SideEffect`, `remember`-подобные — числом.

У переноса разница пустая. Не пустая — срез не принят, пока каждая строка разницы не объяснена:
либо это изменение поведения (тогда оно идёт отдельным коммитом `fix(behavior):`), либо сознательная
замена способа записи, названная в отчёте.

Заведён планом РК (doc_mig/ПЛАН-(РК)-РАЗБОРА-КОРНЯ-И-СЛОВАРЯ.md, правило 4).
Сверка грубая: текст разбирается простым разборщиком, а не компилятором. Её дело — поймать
потерянную или задвоенную строку, а не доказать равенство программ.
"""
import argparse
import os
import re
import subprocess
import sys
from collections import Counter

TEST_MARKS = ("/commonTest/", "/jvmTest/", "/androidUnitTest/", "/androidInstrumentedTest/", "/iosTest/", "/test/")


def git(*args):
    out = subprocess.run(["git", "-c", "core.quotepath=false", *args], capture_output=True)
    if out.returncode != 0:
        sys.exit("git %s: %s" % (" ".join(args), out.stderr.decode("utf-8", "replace")))
    return out.stdout.decode("utf-8", "replace")


def files_at(rev, path):
    """Рабочие файлы Kotlin каталога: имя → текст."""
    result = {}
    if rev is None:
        for d, _dirs, names in os.walk(path):
            for name in names:
                rel = os.path.join(d, name).replace("\\", "/")
                if rel.endswith(".kt") and not any(m in rel for m in TEST_MARKS):
                    with open(rel, encoding="utf-8") as f:
                        result[rel] = f.read()
        return result
    for rel in git("ls-tree", "-r", "--name-only", rev, "--", path).splitlines():
        if rel.endswith(".kt") and not any(m in rel for m in TEST_MARKS):
            result[rel] = git("show", "%s:%s" % (rev, rel))
    return result


def split(text):
    """Текст Kotlin → (код без комментариев и строк, список строковых литералов)."""
    code = []
    literals = []
    i = 0
    n = len(text)

    def string(at):
        """Литерал, начинающийся в `at` с кавычки. Возвращает конец и текст вместе с шаблонами."""
        raw = text.startswith('"""', at)
        j = at + (3 if raw else 1)
        start = j
        while j < n:
            if raw:
                if text.startswith('"""', j):
                    end = j
                    j += 3
                    while j < n and text[j] == '"':
                        j += 1
                        end += 1
                    return j, text[start:end]
            else:
                if text[j] == "\\":
                    j += 2
                    continue
                if text[j] == '"':
                    return j + 1, text[start:j]
                if text[j] == "\n":
                    return j, text[start:j]
            if text.startswith("${", j):
                depth = 1
                j += 2
                while j < n and depth:
                    if text[j] == '"':
                        j, inner = string(j)
                        literals.append(inner)
                        continue
                    if text[j] == "{":
                        depth += 1
                    elif text[j] == "}":
                        depth -= 1
                    j += 1
                continue
            j += 1
        return n, text[start:]

    while i < n:
        if text.startswith("//", i):
            j = text.find("\n", i)
            i = n if j < 0 else j
        elif text.startswith("/*", i):
            depth = 1
            i += 2
            while i < n and depth:
                if text.startswith("/*", i):
                    depth += 1
                    i += 2
                elif text.startswith("*/", i):
                    depth -= 1
                    i += 2
                else:
                    i += 1
        elif text[i] == '"':
            i, lit = string(i)
            literals.append(lit)
            code.append('""')
        elif text[i] == "'":
            j = i + 1
            while j < n and text[j] != "'":
                j += 2 if text[j] == "\\" else 1
            code.append(text[i:j + 1])
            i = j + 1
        else:
            code.append(text[i])
            i += 1
    return "".join(code), literals


COUNTS = [
    ("Journal.note(", re.compile(r"\bJournal\.note\(")),
    ("testTag(", re.compile(r"\btestTag\(")),
    ("LaunchedEffect(", re.compile(r"\bLaunchedEffect\(")),
    ("DisposableEffect(", re.compile(r"\bDisposableEffect\(")),
    ("SideEffect", re.compile(r"\bSideEffect\b")),
    ("collectAsState(", re.compile(r"\bcollectAsState\(")),
    ("mutableStateOf", re.compile(r"\bmutableStateOf\b")),
    ("mutableStateMapOf", re.compile(r"\bmutableStateMapOf\b")),
    ("produceState", re.compile(r"\bproduceState\b")),
    ("scope.launch", re.compile(r"\bscope\.launch\b")),
    ("runCatching", re.compile(r"\brunCatching\b")),
    ("delay(", re.compile(r"\bdelay\(")),
]
LOG_CODE = re.compile(r"\bLogCode\.(\w+)")
WORDS = re.compile(r"(?:\bTima\.words|\b\w*[wW]ords\w*)(?:\.\w+)+")
TAGS = re.compile(r"\b(\w+Tags)\.(\w+)")


def measure(files):
    literals = Counter()
    words = Counter()
    codes = Counter()
    tags = Counter()
    counts = Counter()
    for text in files.values():
        # Строки import — не код: новый файл со своими импортами числа вызовов менять не должен.
        text = "\n".join(ln for ln in text.split("\n") if not ln.startswith("import "))
        code, lits = split(text)
        literals.update(lits)
        # обращения к словарю бывают и внутри шаблонов строк — берутся по полному тексту без комментариев
        for m in WORDS.finditer(code):
            words[m.group(0)] += 1
        for lit in lits:
            for m in WORDS.finditer(lit):
                words[m.group(0)] += 1
        for m in LOG_CODE.finditer(code):
            codes["LogCode." + m.group(1)] += 1
        for m in TAGS.finditer(code):
            tags[m.group(1) + "." + m.group(2)] += 1
        for name, pat in COUNTS:
            counts[name] += len(pat.findall(code))
    return {"строки": literals, "словарь": words, "коды журнала": codes, "метки": tags, "вызовы": counts}


def main():
    ap = argparse.ArgumentParser(description="Сверка переноса: строки, словарь, метки до и после")
    ap.add_argument("base")
    ap.add_argument("head", nargs="?")
    ap.add_argument("--path", default="client/shared/src")
    ap.add_argument("--show", type=int, default=40, help="сколько строк разницы печатать по каждому набору")
    args = ap.parse_args()
    os.chdir(git("rev-parse", "--show-toplevel").strip())
    before = measure(files_at(args.base, args.path))
    after = measure(files_at(args.head, args.path))
    bad = 0
    for kind in before:
        a, b = before[kind], after[kind]
        diff = [(k, a[k], b[k]) for k in sorted(set(a) | set(b)) if a[k] != b[k]]
        print("%-13s было %6d, стало %6d, различий %d" % (kind, sum(a.values()), sum(b.values()), len(diff)))
        for k, x, y in diff[:args.show]:
            print("    %+d  (%d → %d)  %s" % (y - x, x, y, k.replace("\n", "\\n")[:150]))
        if len(diff) > args.show:
            print("    … ещё %d" % (len(diff) - args.show))
        bad += len(diff)
    print("ИТОГ: %s" % ("разницы нет" if bad == 0 else "различий %d — объяснить каждое" % bad))
    sys.exit(0 if bad == 0 else 1)


if __name__ == "__main__":
    main()
