"""Inspect optional mod class files and custom template pools without loading any game classes.

python3 -B tools/worldgen/tests/check_wayworks_bindings.py /path/to/mods
"""
from collections import defaultdict
import json
from pathlib import Path
import re
from struct import unpack_from
import sys
from zipfile import ZipFile

HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(HERE.parent))
from custom_layouts import MANIFEST
from structure_spread import lenient


def members(data):
    """Read a JVM class member table without running static initializers."""
    if data[:4]!=bytes.fromhex('cafebabe'):
        raise ValueError('bad class file')
    pos=8

    def u2():
        nonlocal pos
        value=unpack_from('>H',data,pos)[0]
        pos+=2
        return value

    strings={}
    count=u2()
    slot=1
    sizes={3:4,4:4,5:8,6:8,7:2,8:2,9:4,10:4,11:4,12:4,15:3,16:2,17:4,18:4,19:2,20:2}
    while slot<count:
        tag=data[pos]
        pos+=1
        if tag==1:
            length=u2()
            strings[slot]=data[pos:pos+length].decode('utf8',errors='replace')
            pos+=length
        else:
            pos+=sizes[tag]
        slot+=2 if tag in (5,6) else 1
    pos+=6
    interfaces=u2()
    pos+=2*interfaces
    for table in ('field','method'):
        for _ in range(u2()):
            access=u2()
            name=strings[u2()]
            desc=strings[u2()]
            if not access & 0x1000:
                yield table,name,re.sub(r'L(?:[^/;]+/)+([^/;]+);',r'\1 ',desc)
            for _ in range(u2()):
                pos+=2
                length=unpack_from('>I',data,pos)[0]
                pos+=4+length


# The link contracts below use JVM primitive codes and unqualified object
# names. They are deliberately independent of PieceFactory's resolver.
CONSTRUCTORS={
    'LargeAercloudChunk':'Set BlockStateProvider BoundingBox Direction',
    'MeteoriteStructurePiece':'BlockPos FCraterType FalloutMode ZZ',
    'IslandPiece':'StructureTemplateManager IslandStructure ResourceLocation BlockPos ConfiguredFeature Rotation Mirror',
    'DonutArchStructurePiece':'BlockPos BlockPos Direction DI',
    'ForlornBridgeStructurePiece':'BlockPos IIDirection',
    'GingerbreadRoadPiece':'StructureTemplateManager BlockPos IIDirection',
    'VolcanoStructurePiece':'BlockPos BlockPos II',
    'FallenTrunkPiece':'IIBlockStateProvider ResourceKey Direction BoundingBox J',
    'HollowTreeTrunk':'IIBoundingBox '+'BlockStateProvider '*9+'ResourceKey Holder',
    'SpiderDungeonBigTunnelPiece':'BlockPos',
    'GuardianFruitTreePiece':'StructureTemplateManager BlockPos ResourceLocation Rotation Mirror BlockPos F',
    'SeapostPieces$SeapostPiece':'StructureTemplateManager ResourceLocation BlockPos Rotation I',
    'EctoplasmicMelonFieldPiece':'StructureTemplateManager BlockPos I',
    'UmvuthanaGrovePieces$FirepitPiece':'StructureTemplateManager Rotation BlockPos',
    'UmvuthanaGrovePieces$Piece':'StructureTemplateManager ResourceLocation Rotation BlockPos',
    'MotherPiece':'RandomSource II',
    'HunterCampPieces$Fireplace':'RandomSource BlockPos',
    'HunterCampPieces$Tent':'BlockPos Direction Z',
    'BaseHornedStatuePiece':'StructurePieceType StructureTemplateManager ResourceLocation BlockPos',
    'WreckedMansionPieces$MansionPiece':'StructureTemplateManager String BlockPos Rotation',
}
for name in ('VampireAltarPieces$VampireAltarPiece','SpectraliburChamberGenerator$Piece'):
    CONSTRUCTORS[name]='StructureTemplateManager ResourceLocation BlockPos'
for name in ('SirenIsland','CyclopsCave','HydraCave','PixieVillage'):
    CONSTRUCTORS[name+'Structure$'+name+'Piece']='IBoundingBox'
for name in ('AbyssalRuinsStructurePiece','GingerbreadHousePiece','LicowitchTowerStructurePiece',
             'SodaBottleStructurePiece','UndergroundCabinStructurePiece','WeaponShopPieces$WeaponShopPiece',
             'FrostmawPieces$FrostmawPiece','WroughtnautChamberPieces$Piece','LibraGenerator$Piece',
             'PaleontologyDigSiteGenerator$Piece','WraptorCoopGenerator$Piece','VampireHutPieces$VampireHutPiece'):
    CONSTRUCTORS[name]='StructureTemplateManager ResourceLocation BlockPos Rotation'

METHODS={
    'CryptPlans':'withDoorIn','CryptPlans$Plan':'door obstaclesFor',
    'WindShrinePlans':'shrineWithDoorIn','WindShrinePlans$Plan':'door obstaclesFor',
    'WindShrinePlans$Resolver':'of','WindShrinePlans$Door':'target facing',
    'WindShrineDeadEnds':'prune','WindShrineExits':'center openExits',
    'CryptExits':'openExits closeOpenDoors',
    'CryptStructure':'classic groundAround isSiteSuitable doorLift','WindShrineStructure':'isClassic isSiteSuitable',
    'IslandPlacement':'getHeight','BaseIslandStructure':'getPiece getRadius getIslandHeight',
    'DangerousGeneration':'isFarEnoughFromSpawn',
    'DecorationClearance':'adjustForTerrain',
    'DragonCaveStructure':'getGenerateChance createPiece',
    'DragonRoostStructure':'getGenerateChance createPiece',
    'AbstractCaveGenerationStructure':('getHeightRadius getWidthRadius getGenerateYHeight getYExpandUp '
                                       'getYExpandDown getHeightOverride biomeContinuesInDirectionFor createPiece'),
    'LandmarkStructure':'getFirstPiece findGenerationPoint',
    'DelegatingStructure':'findGenerationPoint','TwilightJigsawPiece':'addJigsaws',
    'StructureTemplateDefinitions':'initializeTemplateFromPool','LichYardBox':'beginYard',
    'FallenTrunkStructure':'computeTargetY','FalloutMode':'fromBiome','BaseHornedStatuePiece':'rot',
    'Contents':'get tarreyTownGoddessStatuePiece netherHornedStatuePiece undergroundHornedStatuePiece',
}


def verify(mods):
    specs=json.loads(MANIFEST.read_text())
    wanted={'data/'+v.replace(':','/worldgen/template_pool/')+'.json' for s in specs.values()
            for k,v in s.items() if k in ('start_pool','exit_pool','classic_start_pool')}
    missing=set(wanted)
    found=defaultdict(list)
    names=set(CONSTRUCTORS)|set(METHODS)
    for jar in sorted(mods.glob('*.jar')):
        with ZipFile(jar) as z:
            for path in z.namelist():
                if path in missing:
                    if lenient(z.read(path).decode('utf-8-sig'))['elements']:
                        missing.remove(path)
                if not path.endswith('.class'):
                    continue
                key=path.rsplit('/',1)[-1][:-6]
                if key in names:
                    found[key].append([(name,sig.replace(' ','')) for table,name,sig in members(z.read(path))
                                       if table=='method'])
    issues=sorted(missing)
    for name,args in CONSTRUCTORS.items():
        expected=('<init>', '('+args.replace(' ','')+')V')
        if not any(expected in cls for cls in found[name]):
            issues.append(name+' '+args)
    for name,keys in METHODS.items():
        if not any(set(keys.split())<={method for method,_ in cls} for cls in found[name]):
            issues.append(name+' '+keys)
    print(f'{len(wanted)} pools, {len(CONSTRUCTORS)} constructors, {len(METHODS)} method groups')
    for issue in issues:
        print('unresolved',issue)
    return int(bool(issues))


if __name__=='__main__':
    raise SystemExit(verify(Path(sys.argv[1])))
