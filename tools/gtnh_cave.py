"""Build the GTNH 2.9.2 workshop with Python 3, nbtlib and NumPy."""

import gzip
from itertools import product
from pathlib import Path

import nbtlib
import numpy as np
from nbtlib import Byte, ByteArray, Compound, Int, IntArray, Short, String

SCENES = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/menu_camera/scene'
MACHINE = 'gregtech:gt.blockmachines'
CASING = 'gregtech:gt.blockcasings[meta=11]'
COIL = 'gregtech:gt.blockcasings5[meta=2,activeMeta=18]'
STEEL = 'gregtech:gt.blockcasings2[meta=0]'
FROST = 'gregtech:gt.blockcasings2[meta=1]'
LAMP = 'minecraft:lit_redstone_lamp'
FLUIX = 'appliedenergistics2:tile.BlockFluix'
GLASS = 'IC2:blockAlloyGlass'
DOWN, UP, NORTH, SOUTH, WEST, EAST = range(6)
OFFSETS = ((0, -1, 0), (0, 1, 0), (0, 0, -1), (0, 0, 1), (-1, 0, 0), (1, 0, 0))
CONTROLLER = 'appliedenergistics2:tile.BlockController[meta=0,activeMeta=1]'
LANTERN = 'etfuturum:lantern[meta=1]'
SOUL = 'etfuturum:soul_lantern[meta=1]'
LIGHTS = {
    LANTERN: (15, 11, 6),
    SOUL: (4, 12, 15),
    'etfuturum:cave_vine[meta=1]': (11, 7, 2),
    'etfuturum:cave_vine_plant[meta=1]': (11, 7, 2),
    LAMP: (15, 11, 6),
    FLUIX: (8, 3, 12),
    'Botania:shinyFlower[meta=3]': (4, 10, 15),
    'Botania:shinyFlower[meta=10]': (11, 5, 15),
    'Botania:shinyFlower[meta=2]': (13, 5, 14),
    'Botania:shinyFlower[meta=6]': (15, 7, 9),
    'Thaumcraft:blockCandle[meta=10]': (12, 6, 14),
    'Thaumcraft:blockCandle[meta=3]': (6, 10, 15),
}


def bake_light(scene):
    """Flood colored light through open cells, then average the lit neighbors of each vertex."""
    shape = tuple(int(scene[k]) for k in ('Height', 'Length', 'Width'))
    blocks = np.asarray(scene['BlockData']).reshape(shape)
    channels = ['BlockLight' + color for color in ('Red', 'Green', 'Blue')]
    base = np.stack([np.asarray(scene[k]).reshape(shape) for k in channels], axis=-1).clip(0, 15)
    palette = scene['Palette']
    transparent = ('minecraft:air', 'minecraft:rail', 'minecraft:soul_wall_torch', 'minecraft:glass',
                   'minecraft:oak_fence', 'minecraft:cobweb', 'Botania:shinyFlower', 'Thaumcraft:blockCandle',
                   'etfuturum:', GLASS, MACHINE + '[meta=9]')
    air = np.isin(blocks, [int(i) for name, i in palette.items() if name.startswith(transparent)])
    corners = tuple(n + 1 for n in shape)
    for active, key in ((False, 'MenuCameraIdleLight'), (True, 'MenuCameraLight')):
        emitted = np.zeros_like(base)
        sources = LIGHTS.copy()
        if active:
            sources.update({COIL: (15, 7, 3), CONTROLLER: (12, 4, 8)})
        for state, rgb in sources.items():
            if state in palette:
                emitted[blocks == palette[state]] = rgb
        if active:
            for tile in scene['BlockEntities']:
                if tile.get('mActive'):
                    x, y, z = tile['Pos']
                    emitted[y, z, x] = (5, 10, 8) if tile['mID'] == 1002 else (11, 9, 6)
        light = emitted.copy()
        for _ in range(14):
            neighbors = np.pad(light, ((1, 1), (1, 1), (1, 1), (0, 0)))
            for dx, dy, dz in OFFSETS:
                region = tuple(slice(1 + d, 1 + d + n) for d, n in zip((dy, dz, dx), shape))
                np.maximum(light, neighbors[region] - 1, out=light)
            light[~air] = emitted[~air]
        total = np.maximum(base, light)
        if active:
            for c, name in enumerate(channels):
                scene[name] = ByteArray(total[..., c].ravel())
            scene['BlockLight'] = ByteArray(total.max(axis=-1).ravel())

        # Terrain already contains the original light. Store its relative gain beside the new blocks' tint.
        open_cells = air | emitted.any(axis=-1)
        samples = np.zeros(corners + (1,), dtype=np.float32)
        values = np.zeros(corners + (6,), dtype=np.float32)
        rgb = np.concatenate((total, total - base), axis=-1) * open_cells[..., None]
        for offset in product((0, 1), repeat=3):
            region = tuple(slice(d, d + n) for d, n in zip(offset, shape))
            samples[region] += open_cells[..., None]
            values[region] += rgb
        values /= np.maximum(1, samples) * 15
        values[..., :3] = 255 * (.34 + .66 * values[..., :3])
        values[..., 3:] = 96 * (1 + 1.55 * values[..., 3:])
        scene['Metadata'][key] = ByteArray(values.round().astype(np.uint8).view(np.int8).ravel())


class Workshop:
    def __init__(self):
        self.scene = nbtlib.load(SCENES / 'normal_cave.schem')
        self.scene['BlockData'] = self.scene['BlockData'].copy()
        self.width, self.height, self.length = (int(self.scene[k]) for k in ('Width', 'Height', 'Length'))
        self.palette = self.scene['Palette']
        self.scene['Metadata']['MenuCameraBasePalette'] = Int(len(self.palette))
        self.ports = {}
        self.cables = set()

    def place(self, pos, state, tile=None):
        x, y, z = pos
        index = (y * self.length + z) * self.width + x
        data = self.scene['BlockData']
        if not (0 <= x < self.width and 0 <= y < self.height and 0 <= z < self.length) or data[index] != self.palette['minecraft:air']:
            raise ValueError(f'Occupied or invalid position {pos}')
        palette_id = self.palette.setdefault(state, Int(len(self.palette)))
        if palette_id < self.scene['Metadata']['MenuCameraBasePalette']:
            raise ValueError(f'Use explicit legacy metadata for additions to the baked palette: {state}')
        data[index] = palette_id
        if tile is not None:
            tile['Pos'] = IntArray(pos)
            self.scene['BlockEntities'].append(Compound(tile))

    def machine(self, pos, mid, facing, *, active=False, port=None, front=None, texture=11):
        tag = dict(Id=String('BaseMetaTileEntity'), mID=Int(mid), mFacing=Short(facing),
                   mActive=Byte(active), mWorks=Byte(0))
        if front is not None:
            tag['mMainFacing'] = Int(front)
        if port is not None:
            self.ports[pos] = port
        if mid < 100:
            tag['textureIndex'] = Int(texture)
        if mid in (1000, 1002):
            for tool in ('Wrench', 'Screwdriver', 'SoftMallet', 'HardHammer', 'SolderingTool', 'Crowbar'):
                tag['m' + tool] = Byte(1)
        self.place(pos, f'{MACHINE}[meta={2 if mid in (1000, 1002) else 1}]', tag)

    def wire(self):
        # ForgeDirection flags describe both ends of a cable and only the wired face of each machine.
        connected = set()
        for x, y, z in sorted(self.cables):
            mask = 0
            for side, (dx, dy, dz) in enumerate(OFFSETS):
                neighbor = (x + dx, y + dy, z + dz)
                if neighbor in self.cables or self.ports.get(neighbor) == (side ^ 1):
                    mask |= 1 << side
                    if neighbor in self.ports:
                        connected.add(neighbor)
            if mask.bit_count() < 2:
                raise ValueError(f'Dangling cable at {(x, y, z)}')
            self.place((x, y, z), MACHINE + '[meta=9]',
                       dict(Id=String('BaseMetaPipeEntity'), mID=Int(1447), mColor=Byte(9), mConnections=Byte(mask)))
        if connected != self.ports.keys():
            raise ValueError(f'Unwired ports: {self.ports.keys() - connected}')

    def save(self):
        self.wire()
        bake_light(self.scene)
        self.scene['PaletteMax'] = Int(len(self.palette))
        if len(self.palette) > 128:
            raise ValueError('This cave uses single-byte palette indices')
        with (SCENES / 'gtnh_cave.schem').open('wb') as file:
            with gzip.GzipFile(filename='', mode='wb', fileobj=file, mtime=0) as stream:
                self.scene.write(stream)


def blast_furnace(shop):
    # The controller faces the lava fall. The north hatch receives power at floor level.
    for x in range(30, 33):
        for z in range(26, 29):
            if (x, z) != (31, 27):
                for y in (12, 13):
                    shop.place((x, y, z), COIL)
                shop.place((x, 14, z), CASING)
    shop.machine((31, 14, 27), 93, UP)
    shop.machine((30, 11, 27), 1000, WEST, active=True)
    shop.machine((30, 11, 26), 73, WEST)
    shop.machine((30, 11, 28), 83, WEST)
    shop.machine((31, 11, 26), 43, NORTH, port=NORTH)
    shop.machine((31, 11, 28), 90, SOUTH)
    shop.machine((32, 11, 26), 53, NORTH)
    shop.machine((32, 11, 28), 63, SOUTH)
    shop.place((31, 11, 27), CASING)
    shop.place((32, 11, 27), CASING)


def freezer(shop):
    # Fit under the elevated rail beside the original crafting table.
    hatches = {
        (14, 12, 20): (43, EAST),
        (14, 12, 19): (73, EAST),
        (14, 12, 21): (83, SOUTH),
        (13, 12, 19): (90, NORTH),
        (12, 12, 19): (53, NORTH),
        (12, 12, 21): (63, SOUTH),
    }
    shop.machine((14, 13, 20), 1002, EAST, active=True)
    for x in range(12, 15):
        shop.place((x, 11, 21), STEEL)
        for z in range(19, 22):
            for y in range(12, 15):
                pos = (x, y, z)
                if pos in hatches:
                    mid, face = hatches[pos]
                    shop.machine(pos, mid, face, port=face if mid == 43 else None, texture=17)
                elif pos not in ((13, 13, 20), (14, 13, 20)):
                    shop.place(pos, FROST)


def cold_workshop(shop):
    # The stone shelf descends one block just outside the freezer.
    shop.place((15, 11, 20), STEEL)
    shop.cables.add((15, 12, 20))
    shop.cables.update((x, 12, 21) for x in range(15, 19))
    shop.machine((15, 11, 21), 1112, UP, port=UP, active=True)
    shop.machine((16, 11, 21), 213, SOUTH, front=NORTH, port=UP, active=True)
    shop.machine((17, 11, 21), 353, SOUTH, front=NORTH, port=UP)
    shop.machine((18, 11, 21), 1117, UP, port=UP, active=True)
    # Widen the existing stone crossing by one block, leaving the original walkway open.
    for x, mid in enumerate((293, 303, 253, 1117), 19):
        shop.place((x, 10, 21), STEEL if x in (19, 22) else 'gregtech:gt.blockcasings3[meta=10]')
        if mid == 1117:
            shop.machine((x, 11, 21), mid, UP, port=UP, active=True)
        else:
            shop.machine((x, 11, 21), mid, SOUTH, front=NORTH, active=x == 20, port=UP)
        shop.cables.add((x, 12, 21))


def magic_library(shop):
    # The shelves and the apothecary garden follow the stepped east wall.
    for z in range(14, 21):
        for y in range(12, 15):
            if z in (14, 20):
                shop.place((33, y, z), 'Botania:livingwood')
            elif z in (15, 16, 19) or y == 14:
                shop.place((33, y, z), 'minecraft:bookshelf')
    shop.place((33, 12, 17), 'Thaumcraft:blockCosmeticSolid[meta=6]')
    shop.place((33, 12, 18), 'Botania:livingrock[meta=1]')
    shop.place((33, 13, 17), 'Thaumcraft:blockCandle[meta=10]')
    shop.place((33, 13, 18), 'Thaumcraft:blockCandle[meta=3]')
    for z, color in ((14, 3), (15, 10), (19, 2), (20, 6)):
        shop.place((32, 11, z), 'Botania:enchantedSoil')
        shop.place((32, 12, z), f'Botania:shinyFlower[meta={color}]')
    shop.place((32, 11, 17), 'minecraft:enchanting_table[meta=0]',
               dict(Id=String('EnchantTable')))


def hot_workshop(shop):
    # Feed the north-facing energy hatch from two generators and share their line with the presses.
    shop.machine((30, 11, 25), 1117, EAST, port=EAST, active=True)
    shop.machine((31, 11, 24), 1112, SOUTH, port=SOUTH, active=True)
    shop.cables.add((31, 11, 25))
    shop.cables.update((x, 12, 25) for x in range(31, 34))
    shop.cables.update((33, 12, z) for z in range(26, 30))
    shop.cables.update((32, 12, z) for z in range(29, 34))
    for z, mid in enumerate((223, 603, 243, 353), 30):
        shop.machine((32, 11, z), mid, EAST, front=WEST, active=z == 31, port=UP)
    shop.place((32, 11, 34), FLUIX)
    shop.place((32, 12, 34), LAMP)
    shop.place((30, 12, 25), GLASS)
    shop.place((30, 13, 25), LAMP)


def storage(shop):
    # A compact ME network occupies the recess beside the rear rail.
    for x, kind in enumerate(('Drive', 'Controller', 'EnergyCell', 'Drive'), 14):
        tag = dict(Id=String('Block' + kind), orientation_forward=String('NORTH'), orientation_up=String('UP'))
        state = 'appliedenergistics2:tile.Block' + kind
        if kind == 'Controller':
            state += '[meta=0,activeMeta=1]'
        shop.place((x, 12, 41), state, tag)
    shop.machine((14, 13, 41), 137, NORTH)
    shop.machine((15, 13, 41), 137, NORTH)
    shop.place((16, 13, 41), LAMP)
    shop.machine((17, 13, 41), 132, NORTH)
    for x in (15, 16):
        for z in (38, 39):
            shop.place((x, 10, z), 'minecraft:planks[meta=0]')
    for z in range(16, 19):
        shop.place((11, 12, z), CONTROLLER, dict(Id=String('BlockController')))
        shop.place((11, 13, z), 'appliedenergistics2:tile.BlockDrive',
                   dict(Id=String('BlockDrive'), orientation_forward=String('EAST'), orientation_up=String('UP')))
    shop.place((11, 12, 15), 'appliedenergistics2:tile.BlockEnergyCell', dict(Id=String('BlockEnergyCell')))
    shop.place((11, 13, 15), LAMP)
    shop.place((11, 14, 18), FLUIX)


def cave_details(shop):
    # Frame the storage alcove and the track with timber resting on existing rock.
    for x in (13, 18):
        for y in range(12, 16):
            shop.place((x, y, 40), 'minecraft:log[meta=1]')
    for x in range(13, 19):
        shop.place((x, 16, 40), 'minecraft:log[meta=5]')
    for x in (29, 31):
        for y in range(11, 15):
            shop.place((x, y, 39), 'minecraft:log[meta=0]')
    for x in range(29, 32):
        shop.place((x, 15, 39), 'minecraft:log[meta=4]')
    shop.place((30, 14, 39), LANTERN)
    shop.place((16, 15, 40), LANTERN)

    # Stop chains and vines at the first natural ceiling block.
    def ceiling(x, z):
        data = shop.scene['BlockData']
        return next(y for y in range(17, shop.height) if data[(y * shop.length + z) * shop.width + x])

    for x, y, z, lamp in ((31, 16, 16, SOUL), (29, 18, 27, LANTERN), (13, 18, 20, LANTERN),
                          (20, 15, 21, LANTERN), (26, 19, 36, SOUL)):
        for level in range(y + 1, ceiling(x, z)):
            shop.place((x, level, z), 'etfuturum:chain')
        shop.place((x, y, z), lamp)

    for x, z, length in ((32, 16, 3), (31, 18, 4), (30, 18, 3), (32, 20, 6), (31, 28, 4),
                         (28, 33, 6), (29, 33, 3), (24, 33, 4), (16, 37, 6), (15, 37, 3),
                         (14, 32, 5), (15, 31, 3), (12, 24, 5), (11, 24, 3), (14, 20, 4)):
        top = ceiling(x, z)
        for i in range(length):
            block = 'cave_vine' if i == length - 1 else 'cave_vine_plant'
            berries = int((x + z + i) % 4 == 1)
            shop.place((x, top - i - 1, z), f'etfuturum:{block}[meta={berries}]')


if __name__ == '__main__':
    workshop = Workshop()
    blast_furnace(workshop)
    freezer(workshop)
    cold_workshop(workshop)
    magic_library(workshop)
    hot_workshop(workshop)
    storage(workshop)
    cave_details(workshop)
    workshop.save()
