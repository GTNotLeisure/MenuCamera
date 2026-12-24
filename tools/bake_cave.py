"""Rebuild the legacy meshes from the Java Edition 1.20.1 renderer.

Usage: python tools/bake_cave.py PATH_TO_FABRIC_1_20_1_CHECKOUT
Requires the reference project's Gradle toolchain, Pillow and NumPy.
The temporary client uses the same model baker, fluid renderer and entity rig as the reference.
"""
import gzip
import json
import os
from pathlib import Path
import shutil
import struct
import subprocess
import sys

import numpy as np
from PIL import Image


root = Path(__file__).resolve().parents[1]
work = root / '.local/scene-baker'
dump = work / 'run/export'
assets = root / 'src/main/resources/assets/menu_camera'
vertex_type = np.dtype([('xyz', '<f4', (3,)), ('uv', '<f4', (2,)), ('color', 'u1', (4,))])


def patch(file, before, after):
    contents = file.read_text(encoding='utf-8')
    if contents.count(before) != 1:
        raise ValueError(f'Unexpected reference implementation at {file.name}: {before}')
    file.write_text(contents.replace(before, after), encoding='utf-8')


def run_client(reference):
    work.mkdir(parents=True, exist_ok=True)
    for name in ('gradle', 'src'):
        shutil.copytree(reference / name, work / name, dirs_exist_ok=True)
    for name in ('settings.gradle', 'build.gradle', 'gradlew', 'gradlew.bat'):
        shutil.copy2(reference / name, work / name)
    package = work / 'src/main/java/dev/menucamera'
    shutil.copy2(root / 'tools/CaveExport.java', package / 'CaveExport.java')
    patch(package / 'CaveMesh.java', 'gpu.upload(mesh.end());',
          'var data = mesh.end(); CaveExport.terrain(mc, data); gpu.upload(data);')
    actors = package / 'CaveEntities.java'
    patch(actors, 'VertexBuffer mesh;', 'VertexBuffer mesh; byte[] vertices;')
    patch(actors, 'mesh.upload(builder.end());',
          'var data = builder.end(); vertices = CaveExport.vertices(data); mesh.upload(data);')
    # Reuse the production animator, including model-space pivots and the exact sampled light.
    source = actors.read_text(encoding='utf-8')
    transforms = source[source.index('        for (var bone : bones) {', source.index('void draw(Matrix4f')):
                        source.index('            RenderSystem.setShaderColor(light[0]')]
    method = '''
    private void exportTracks(java.io.DataOutputStream out) throws IOException {
        int milliseconds = (int) Math.round(duration * 1000);
        final int interval = 10;
        int steps = (milliseconds + interval - 1) / interval;
        out.writeInt(milliseconds);
        out.writeInt(steps);
        out.writeInt((int) bones.stream().filter(b -> b.mesh != null).count());
        for (var b : bones) {
            if (b.mesh == null) continue;
            out.writeInt(b.vertices.length / 24);
            out.write(b.vertices);
        }
        for (int frame = 0; frame <= steps; frame++) {
            double seconds = duration * frame / steps;
    ''' + transforms + '''
                for (int row = 0; row < 3; row++) {
                    for (int col = 0; col < 4; col++) out.writeFloat(bone.transform.get(col, row));
                }
                for (float value : light) out.writeFloat(value);
            }
        }
    }
'''
    patch(actors, '    private static JsonObject readJson', method + '    private static JsonObject readJson')
    patch(actors, '            return entities;', '''
            try (var output = CaveExport.output("actors.bin")) { entities.exportTracks(output); }
            minecraft.stop();
            return entities;''')
    (work / 'run').mkdir(exist_ok=True)
    (work / 'run/options.txt').write_text('onboardAccessibility:false\nfullscreen:false\n', encoding='utf-8')
    command = 'gradlew.bat' if os.name == 'nt' else 'gradlew'
    subprocess.run([str(work / command), 'runClient'], cwd=work, check=True)


def write_terrain():
    groups = {}
    verts = np.fromfile(dump / 'terrain.raw', dtype=vertex_type).reshape(-1, 4)
    centers = verts['uv'].mean(axis=1)
    sprites = json.loads((dump / 'sprites.json').read_text(encoding='utf-8'))
    covered = np.zeros(len(verts), dtype=bool)
    folder = assets / 'textures/scene'
    for sprite in sprites:
        name, left, top, right, bottom = sprite
        matches = ((centers[:, 0] >= left) & (centers[:, 0] < right)
                   & (centers[:, 1] >= top) & (centers[:, 1] < bottom))
        if not matches.any():
            continue
        if np.any(covered & matches):
            raise ValueError('Overlapping sprites')
        covered |= matches
        quads = verts[matches]
        quads['uv'] -= (left, top)
        quads['uv'] /= (right - left, bottom - top)
        groups[name] = quads
    if not covered.all():
        raise ValueError(f'{sum(~covered)} quads have no material')
    # Keep fluid UVs local for the live block atlas and export a square fallback for each sprite.
    static = []
    batches = []
    for name, quads in groups.items():
        texture = dump / 'textures' / (name + '.png')
        meta = Path(str(texture) + '.mcmeta')
        im = Image.open(texture).convert('RGBA')
        if meta.exists() and im.height > im.width:
            anim = json.loads(meta.read_text(encoding='utf-8'))['animation']
            first = anim.get('frames', [0])[0]
            index = first if isinstance(first, int) else first['index']
            top = index * im.width
            key = name.rsplit('/', 1)[-1]
            im.crop((0, top, im.width, top + im.width)).save(folder / (key + '.png'))
            batches.append((key, quads))
        else:
            static.append((name, quads, im))
    tile = max(max(im.size) for _, _, im in static)
    side = 2 ** int(np.ceil(np.log2(np.ceil(np.sqrt(len(static))))))
    atlas = Image.new('RGBA', (side * tile, side * tile))
    for i, (_, quads, im) in enumerate(static):
        cell = (i % side, i // side)
        atlas.paste(im.resize((tile, tile), Image.Resampling.NEAREST), (cell[0] * tile, cell[1] * tile))
        quads['uv'] += cell
        quads['uv'] /= side
    atlas.save(folder / 'terrain.png')
    batches.insert(0, ('terrain', np.concatenate([q for _, q, _ in static])))
    with gzip.open(assets / 'scene/terrain.mesh.gz', 'wb') as out:
        out.write(struct.pack('>ii', 2, len(batches)))
        for name, quads in batches:
            data = name.encode('ascii')
            out.write(struct.pack('>H', len(data)) + data)
            triangles = quads[:, [0, 1, 2, 2, 3, 0]]
            out.write(struct.pack('>i', triangles.size))
            out.write(triangles.tobytes())
    print(f'{len(verts)} terrain quads, {len(static)} static sprites, {len(batches)-1} fluid sprites')


if __name__ == '__main__':
    run_client(Path(sys.argv[1]).resolve())
    write_terrain()
    with (dump / 'actors.bin').open('rb') as source, gzip.open(assets / 'scene/actors.mesh.gz', 'wb') as out:
        shutil.copyfileobj(source, out)
