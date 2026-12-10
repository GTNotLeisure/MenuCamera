from hashlib import sha1
from io import BytesIO
import json
from pathlib import Path
import sys
from zipfile import ZipFile

from PIL import Image, ImageOps


archive = Path(sys.argv[1])
theme = Path(sys.argv[2]) if len(sys.argv) > 2 else archive.with_name('fancy-theme.jar')
if sha1(archive.read_bytes()).hexdigest() != 'f5fa4f4a2741d92b1099e12a5767d0ebb27261b4':
    sys.exit('Expected the 51.1 production common.jar')
if sha1(theme.read_bytes()).hexdigest() != 'aee037fa741f282c0951bacfdc1adb07717dacd6':
    sys.exit('Expected the 51.1 fancy-theme.jar')

destination = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/menu_camera'
scene_assets = {
    'data/normal_cave.schem': 'scene/normal_cave.schem',
    'models/cave_entities.geo.json': 'scene/cave_entities.geo.json',
    'animations/cave_entities.animation.json': 'scene/cave_entities.animation.json',
    'textures/splash/cave/entities.png': 'textures/scene/entities.png',
}
with ZipFile(archive) as resources:
    schematic = next(name for name in resources.namelist() if name.endswith('/data/normal_cave.schem'))
    prefix = schematic.removesuffix('data/normal_cave.schem')
    for name, relative_path in scene_assets.items():
        target = destination / relative_path
        target.parent.mkdir(parents=True, exist_ok=True)
        data = resources.read(prefix + name)
        if target.suffix == '.json':
            data = json.dumps(json.loads(data), indent=2, ensure_ascii=False).encode('utf-8')
        if name == 'textures/splash/cave/entities.png':
            # The bat atlas only supplies the front wing membranes.
            with Image.open(BytesIO(data)) as source:
                atlas = source.convert('RGBA')
                for x, y, width, height in ((163, 19, 10, 16), (145, 35, 8, 12)):
                    front = atlas.crop((x, y, x + width, y + height))
                    atlas.paste(ImageOps.mirror(front), (x + width + 1, y))
                atlas.save(target)
        else:
            target.write_bytes(data)

    output = destination / 'textures/title'
    output.mkdir(parents=True, exist_ok=True)
    frame_width, frame_height = 600, 187
    for sheet in range(9):
        name = f'{prefix}textures/splash/minecraft/minecraft_{sheet}.png'
        with Image.open(BytesIO(resources.read(name))) as image:
            atlas = Image.new('RGBA', (frame_width * 2, frame_height * 4))
            for row in range(min(8, 69 - sheet * 8)):
                frame = image.crop((0, row * 749, 2403, (row + 1) * 749)).convert('RGBA')
                frame = frame.resize((frame_width, frame_height), Image.Resampling.LANCZOS)
                atlas.paste(frame, ((row % 2) * frame_width, (row // 2) * frame_height))
            atlas.save(output / f'frames_{sheet}.png')

with ZipFile(theme) as resources:
    background = next(name for name in resources.namelist() if name.endswith('/textures/background.png'))
    with Image.open(BytesIO(resources.read(background))) as image:
        image.convert('RGB').resize((1920, 1080), Image.Resampling.LANCZOS).save(
            destination / 'textures/scene/waiting.png')
