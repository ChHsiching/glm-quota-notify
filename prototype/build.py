#!/usr/bin/env python3
"""Assemble the single-file UI prototype: inline CSS, markup and JS.

    python -I build.py            -> ui-prototype.html next to this script
    python -I build.py <file>     -> the same output written elsewhere, for a comparison

Sources live next to this script under src/. Nothing is embedded and nothing is fetched at build time: the page asks
the browser for the system font, so it is set in whatever the device that shows it uses, as the app will be.

The owner may edit the built prototype in a design tool. So the build refuses to overwrite ui-prototype.html when
that file differs both from what this build wrote last (.last-build.html, its copy of that output) and from what
the sources produce now.
"""
import pathlib
import shutil
import subprocess
import sys

HERE = pathlib.Path(__file__).resolve().parent
SRC = HERE / "src"
OUT = HERE / "ui-prototype.html"
LAST = HERE / ".last-build.html"


def parses(js):
    """Refuse a script that does not parse: such a page still builds, opens, and shows nothing but an empty phone."""
    node = shutil.which("node")
    if not node:
        print("node was not found, so the script was not checked for syntax errors")
        return
    r = subprocess.run([node, "--check", "-"], input=js.encode("utf-8"), stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if r.returncode:
        raise SystemExit("app.js does not parse:\n" + r.stderr.decode("utf-8", "replace"))


def main():
    head = (SRC / "head.html").read_text(encoding="utf-8")
    body = (SRC / "body.html").read_text(encoding="utf-8")
    js = (SRC / "app.js").read_text(encoding="utf-8")
    css = (SRC / "styles.css").read_text(encoding="utf-8")
    skins = "\n".join(p.read_text(encoding="utf-8") for p in sorted(SRC.glob("skin-*.css")))   # each one a second design for the same screens
    parses(js)
    html = head.replace("/*__CSS__*/", css + "\n" + skins) + body + "\n<script>\n" + js + "\n</script>\n</body>\n</html>\n"
    out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else OUT
    current = OUT.read_text(encoding="utf-8") if OUT.exists() else None
    if out == OUT and current is not None and LAST.exists():
        if current != LAST.read_text(encoding="utf-8") and current != html:
            raise SystemExit("ui-prototype.html was changed outside this build; not overwriting it")
    out.write_text(html, encoding="utf-8")
    if out == OUT:
        LAST.write_text(html, encoding="utf-8")
    print("wrote", out)
    print("size %.0f KB" % (len(html) / 1024))


if __name__ == "__main__":
    main()
