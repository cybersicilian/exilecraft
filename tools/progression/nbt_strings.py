"""The namespaced strings in a structure piece's NBT (loot tables, jigsaw pools, spawner mobs, blocks), read without an
NBT parser. index_jars.py stores them per piece in the content index and check_purpose.py reads them from the jars."""
import gzip, re

NS_STRING = re.compile(rb"[a-z0-9_.-]+:[a-z0-9_/.-]+")


def nbt_ids(b):
    """The namespaced strings in a structure's NBT (raw or gzipped). A string sits behind its two-byte length, and a
    length of 45, 46, 48-57, 95 or 97-122 is itself a character an id may hold ('.', '2', 'a'), so the match starts one
    byte early: that byte is dropped. Left in, a jigsaw's 46-character pool read as '.minecraft:illager_mansion/...'
    and the manor behind it was never followed (#1403)."""
    try:
        b = gzip.decompress(b)
    except (OSError, EOFError):
        pass
    out = set()
    for m in NS_STRING.finditer(b):
        s = m.group()
        if s[0] == len(s) - 1 and b[m.start() - 1:m.start()] == b"\x00":
            s = s[1:]
        out.add(s.decode())
    return out
