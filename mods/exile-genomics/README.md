# Exile Genomics

The one genome for everything you breed (#54), crops first. Design, how it plays, and the code map:
[docs/genomics.md](../../docs/genomics.md).

```bash
./gradlew :exile-genomics:build                 # jar to mods/exile-genomics/dist/exile_genomics.jar
./gradlew :exile-genomics:runGameTestServer     # CropGenomicsGameTest (waits for the game slot, AGENTS.md)
cd libs/exile-rules && ../../gradlew test       # the genome rules (GenomeTest)
```
