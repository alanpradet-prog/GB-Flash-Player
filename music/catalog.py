"""Extract all GB2MID 4c5909b GAMELIST.XML records (GPLv3), preserving shared CRCs.
Usage: python3 music/catalog.py GAMELIST.XML > music/src/main/assets/gb2mid.tsv
"""
import re
import sys
from pathlib import Path

xml = Path(sys.argv[1]).read_text(encoding="latin1")
formats = set(re.findall(r'case "([^"]+)"', (Path(__file__).parent / "src/main/java/music/SongTables.java").read_text()))
for block in re.findall(r"<rom>(.*?)</rom>", xml, re.S):
    fields = dict(re.findall(r"<(\w+)>(.*?)</\1>", block))
    crc = fields["crc32"].strip().lower()
    assert re.fullmatch("[0-9a-f]{1,8}", crc) and int(crc, 16)
    banks = fields.get("banks", "").strip()
    if not re.fullmatch("[0-9a-fA-F, ]+", banks):
        banks = ""
    params = fields.get("parameters", "").split(chr(92))
    params = [p if re.fullmatch("[0-9a-fA-F]{1,4}", p) else "-" for p in (params+[""])[:2]]
    name = fields["name"].strip()
    engine = fields["format"].strip()
    level = "Table expérimentale" if engine in formats else "Référencé"
    if crc in {"5933e3fa","3800a387","3272e6f9","dbac1357","d7e9f5d7","e42538f0"}:
        level = "Profil Oracle"
    if crc in {"63f9407d","46df91ad"}:
        level = "Profil Tetris"
    if "Link's Awakening DX" in name or "Yume o Miru Shima DX" in name:
        level = "Profil Zelda DX"
    # Upstream lists Yellow's CRC for French Red. Match the No-Intro
    # fingerprint while retaining the original value in the final column.
    original = crc
    if name.startswith("Pokemon - Version Rouge (F)"):
        crc = "337fce11"
    if crc in {"d6da8a1a","9f7fdd53","50e2fc1d","337fce11","9c336307","89197825",
               "d95416f9","d8507d8a","4d0984a9","2945aceb"}:
        level = "Profil Pokémon"
    details = [fields.get(k, "").strip() or "-" for k in ("gamecode","rev","checksum","part","banks","parameters")]
    row = (crc.zfill(8), engine, banks.replace(" ", "") or "-", *params, name, level, *details, original)
    assert all("\t" not in v and "\n" not in v for v in row)
    print(*row, sep="\t")
