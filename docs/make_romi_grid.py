# make_romi_grid.py — grade 2×2: RomiFLIX/RomiPLAY × Logo A (TV)/Logo C (Raio).
from PIL import Image, ImageDraw, ImageFont
import os

B = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', 'webapp', 'brand'))
ESCURO = '#0F0F13'
LINHA = '#26262F'
AMBAR = '#F5A623'
BRANCO = '#F4F4F6'
CINZA = '#8A8A99'
FB = 'C:/Windows/Fonts/arialbd.ttf'
FR = 'C:/Windows/Fonts/arial.ttf'

CELL = 540
img = Image.new('RGB', (CELL * 2, CELL * 2), ESCURO)
d = ImageDraw.Draw(img)

logoA = Image.open(os.path.join(B, 'logoA_192.png')).convert('RGBA')
logoC = Image.open(os.path.join(B, 'logoC_192.png')).convert('RGBA')


def wordmark(d, cx, y, sufixo, sz=64):
    f = ImageFont.truetype(FB, sz)
    w1 = d.textlength('ROMI', font=f)
    w2 = d.textlength(sufixo.upper(), font=f)
    x = cx - (w1 + w2) / 2
    d.text((x, y), 'ROMI', font=f, fill=BRANCO)
    d.text((x + w1, y), sufixo.upper(), font=f, fill=AMBAR)


def celula(col, lin, logo, sufixo, rotulo):
    x0, y0 = col * CELL, lin * CELL
    cx = x0 + CELL / 2
    lg = logo.resize((220, 220), Image.LANCZOS)
    img.paste(lg, (int(cx - 110), y0 + 52), lg)
    wordmark(d, cx, y0 + 320, sufixo)
    f = ImageFont.truetype(FR, 22)
    wl = d.textlength(rotulo, font=f)
    d.text((cx - wl / 2, y0 + CELL - 52), rotulo, font=f, fill=CINZA)


celula(0, 0, logoA, 'FLIX', 'RomiFLIX + logo A (TV Play)')
celula(1, 0, logoC, 'FLIX', 'RomiFLIX + logo C (Raio)')
celula(0, 1, logoA, 'PLAY', 'RomiPLAY + logo A (TV Play)')
celula(1, 1, logoC, 'PLAY', 'RomiPLAY + logo C (Raio)')

# divisórias
d.line([CELL, 0, CELL, CELL * 2], fill=LINHA, width=3)
d.line([0, CELL, CELL * 2, CELL], fill=LINHA, width=3)

out = os.path.join(B, 'romi_grade_2x2.png')
img.save(out)
print('ok:', out)