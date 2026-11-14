from pathlib import Path
from PIL import Image, ImageOps, ImageDraw
import zipfile

root = Path(__file__).resolve().parents[2]
folder = root / 'output/pdf/certificates_png'
files = sorted(folder.glob('*.png'))
assert len(files) == 13, len(files)
sheet = Image.new('RGB', (1250, 4 * 450), '#dddddd')
draw = ImageDraw.Draw(sheet)
for i, file in enumerate(files):
    with Image.open(file) as im:
        im.load()
        assert im.size == (2481, 3508), (file.name, im.size)
        thumb = ImageOps.contain(im.convert('RGB'), (295, 415))
        x, y = (i % 4) * 312, (i // 4) * 450
        sheet.paste(thumb, (x, y))
        draw.text((x + 5, y + 420), file.name, fill='black')
        print(file.name, im.size)
sheet.save(root / 'tmp/pdfs/contact_sheet.jpg')
archive = root / 'output/pdf/certificates_png_13.zip'
with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED) as z:
    for file in files:
        z.write(file, file.name)
with zipfile.ZipFile(archive) as z:
    assert len(z.namelist()) == 13
    assert z.testzip() is None
print(archive)
