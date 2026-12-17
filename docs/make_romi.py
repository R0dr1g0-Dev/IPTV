# make_romi.py — marcas RomiFlix / RomiPlay + mockups da home (paleta do app).
# Saída: webapp/brand/romi_*.png
from PIL import Image, ImageDraw, ImageFont
import os

OUT = os.path.join(os.path.dirname(__file__), '..', 'webapp', 'brand')
OUT = os.path.abspath(OUT)

ESCURO = '#0F0F13'
CARD = '#1B1B24'
CARD2 = '#23232E'
AMBAR = '#F5A623'
AMBAR2 = '#FFC65C'
BRANCO = '#F4F4F6'
CINZA = '#8A8A99'

FB = 'C:/Windows/Fonts/arialbd.ttf'
FR = 'C:/Windows/Fonts/arial.ttf'


def font(f, sz):
    return ImageFont.truetype(f, sz)


def marca_logo(d, cx, cy, r, letra='R'):
    """Logo: TV arredondada âmbar com play + letra."""
    # corpo da TV
    d.rounded_rectangle([cx - r, cy - int(r * 0.72), cx + r, cy + int(r * 0.72)],
                        radius=int(r * 0.3), fill=AMBAR)
    #play
    tri = [(cx - int(r * 0.22), cy - int(r * 0.30)),
           (cx - int(r * 0.22), cy + int(r * 0.30)),
           (cx + int(r * 0.34), cy)]
    d.polygon(tri, fill=ESCURO)
    # antena
    d.line([cx, cy - int(r * 0.72), cx - int(r * 0.5), cy - int(r * 1.15)], fill=AMBAR, width=max(3, r // 8))
    d.line([cx, cy - int(r * 0.72), cx + int(r * 0.5), cy - int(r * 1.15)], fill=AMBAR, width=max(3, r // 8))


def wordmark(nome1, nome2, caminho):
    """Wordmark: ROMI (branco) + segundo nome (âmbar) sobre escuro."""
    W, H = 1080, 360
    img = Image.new('RGB', (W, H), ESCURO)
    d = ImageDraw.Draw(img)
    f1 = font(FB, 150)
    w1 = d.textlength('ROMI', font=f1)
    w2 = d.textlength(nome2.upper(), font=f1)
    gap = 28
    total = w1 + gap + w2
    x = (W - total) // 2
    y = (H - 150) // 2 - 18
    d.text((x, y), 'ROMI', font=f1, fill=BRANCO)
    d.text((x + w1 + gap, y), nome2.upper(), font=f1, fill=AMBAR)
    # tagline
    f3 = font(FR, 34)
    tag = 'canais · filmes · séries · dramas'
    wt = d.textlength(tag, font=f3)
    d.text(((W - wt) // 2, y + 190), tag, font=f3, fill=CINZA)
    img.save(caminho)
    return img


def mockup(nome, caminho):
    """Home do celular: marca + hero + 2 rails + bottom nav (5 abas)."""
    W, H = 430, 900
    img = Image.new('RGB', (W, H), ESCURO)
    d = ImageDraw.Draw(img)
    # ---- header ----
    marca_logo(d, 44, 52, 22)
    fh = font(FB, 30)
    d.text((80, 34), 'ROMI', font=fh, fill=BRANCO)
    wn = d.textlength('ROMI', font=fh)
    d.text((80 + wn + 2, 34), nome.upper(), font=fh, fill=AMBAR)
    # busca (gaveta B4)
    d.rounded_rectangle([24, 84, W - 24, 124], radius=14, fill=CARD)
    fd = font(FR, 15)
    d.text((44, 95), 'Buscar canais, filmes, dramas…', font=fd, fill=CINZA)
    # ---- hero ----
    d.rounded_rectangle([24, 140, W - 24, 350], radius=18, fill=CARD2)
    d.rounded_rectangle([24, 300, W - 24, 350], radius=18, fill=CARD)
    fh2 = font(FB, 22)
    d.text((44, 306), 'A Lágrima da Sereia', font=fh2, fill=BRANCO)
    fd2 = font(FR, 14)
    d.text((44, 332), 'Episódio 12 · tocar agora', font=fd2, fill=AMBAR2)
    # ---- rails ----
    def rail(y, titulo, n=3):
        ft = font(FB, 17)
        d.text((24, y), titulo, font=ft, fill=BRANCO)
        x = 24
        for i in range(n):
            d.rounded_rectangle([x, y + 30, x + 112, y + 195], radius=12, fill=CARD2)
            d.rounded_rectangle([x, y + 30, x + 112, y + 130], radius=12, fill='#2A2A36')
            # brilho âmbar sutil na thumb
            d.rounded_rectangle([x + 8, y + 138, x + 70, y + 150], radius=6, fill=AMBAR if i == 0 else '#3A3A46')
            d.rounded_rectangle([x + 8, y + 160, x + 96, y + 170], radius=5, fill='#33333F')
            x += 124
    rail(370, 'Populares')
    rail(600, 'Dramas')
    # ---- bottom nav (5 abas) ----
    d.rounded_rectangle([0, H - 76, W, H], radius=0, fill='#141419')
    d.line([0, H - 76, W, H - 76], fill='#26262F', width=2)
    abas = ['Início', 'TV', 'Filmes', 'Séries', 'Perfil']
    fa = font(FR, 12)
    bw = W // 5
    for i, nome_ab in enumerate(abas):
        cx = i * bw + bw // 2
        cor = AMBAR if i == 0 else CINZA
        d.rounded_rectangle([cx - 11, H - 62, cx + 11, H - 44], radius=6, fill=cor)
        wt2 = d.textlength(nome_ab, font=fa)
        d.text((cx - wt2 / 2, H - 38), nome_ab, font=fa, fill=cor)
    # home indicator
    d.rounded_rectangle([W // 2 - 60, H - 12, W // 2 + 60, H - 6], radius=3, fill='#3A3A46')
    img.save(caminho)


os.makedirs(OUT, exist_ok=True)
wordmark('romi', 'FLIX', os.path.join(OUT, 'romi_wordmark_flix.png'))
wordmark('romi', 'PLAY', os.path.join(OUT, 'romi_wordmark_play.png'))
mockup('FLIX', os.path.join(OUT, 'romi_mockup_flix.png'))
mockup('PLAY', os.path.join(OUT, 'romi_mockup_play.png'))
print('ok:', os.listdir(OUT))