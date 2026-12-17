# make_romi_v2.py — wordmarks CRIATIVOS Romi (estilo YouCine/Amazon: pegadinha na letra).
# Grade 2×2: 1) O=TV com play + i sinalizado · 2) R com recorte negativo
#            3) A da Play=virou botão play · 4) ponto do i=virou play ▶
from PIL import Image, ImageDraw, ImageFont
import os

B = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', 'webapp', 'brand'))
ESCURO, AMBAR, BRANCO, CINZA, LINHA = '#0F0F13', '#F5A623', '#F4F4F6', '#8A8A99', '#26262F'
FB = 'C:/Windows/Fonts/arialbd.ttf'
FR = 'C:/Windows/Fonts/arial.ttf'
SZ = 66
CELL = 540

img = Image.new('RGB', (CELL * 2, CELL * 2), ESCURO)
d = ImageDraw.Draw(img)
f = ImageFont.truetype(FB, SZ)
f3 = ImageFont.truetype(FR, 22)


def larg(text):
    return d.textlength(text, font=f)


def desenha_word(cx, y, main, sub, o_mode=None, i_mode=None, r_cut=False):
    """main=BRANCO, sub=AMBAR. Pegadinhas: o_mode/o=tv|playcirc, i_mode=sinal|seta, r_cut=True."""
    wm, ws = larg(main), larg(sub)
    gap = 12
    x = cx - (wm + gap + ws) / 2
    i_r_pos = None  # (cx, cy, w) do 'i' p/ cobrir o ponto
    r_pos = None
    # --- letras do main ---
    for ch in main:
        w = larg(ch)
        if ch == 'o' and o_mode == 'tv':
            rw, rh = w * 1.05, SZ * 0.60
            rx = x + (w - rw) / 2
            ry = y + SZ * 0.52 - rh / 2
            d.rounded_rectangle([rx, ry, rx + rw, ry + rh], radius=rh * 0.28, outline=AMBAR, width=int(SZ * 0.09))
            tw, th = rw * 0.30, rh * 0.46
            tx = rx + rw / 2 - tw * 0.35
            ty = ry + rh / 2
            d.polygon([(tx, ty - th / 2), (tx, ty + th / 2), (tx + tw, ty)], fill=AMBAR)
        elif ch == 'o' and o_mode == 'playcirc':
            r = SZ * 0.30
            ccx, ccy = x + w / 2, y + SZ * 0.55
            d.ellipse([ccx - r, ccy - r, ccx + r, ccy + r], fill=AMBAR)
            tw, th = r * 0.8, r * 1.0
            tx = ccx - tw * 0.38
            d.polygon([(tx, ccy - th / 2), (tx, ccy + th / 2), (tx + tw, ccy)], fill=ESCURO)
        elif ch == 'a' and o_mode == 'tri_a':
            # A/ a da "Play" vira BOTÃO PLAY âmbar (cunha = triângulo)
            tw, th = w * 0.96, SZ * 0.62
            tx = x + (w - tw) / 2
            ty = y + SZ * 0.55
            d.polygon([(tx, ty - th / 2), (tx, ty + th / 2), (tx + tw, ty)], fill=AMBAR)
        else:
            d.text((x, y), ch, font=f, fill=BRANCO)
        if ch == 'i':
            i_r_pos = (x + larg('i') / 2, y + SZ * 0.10, w)
        if ch == 'R':
            r_pos = (x, y, w)
        x += w
    # --- recorte negativo no R ---
    if r_cut and r_pos:
        rx, ry, rw = r_pos
        tw, th = rw * 0.42, SZ * 0.30
        tx = rx + rw * 0.56
        ty = ry + SZ * 0.66
        d.polygon([(tx, ty - th / 2), (tx, ty + th / 2), (tx + tw, ty)], fill=ESCURO)
    # --- ponto do i customizado ---
    if i_r_pos and i_mode:
        cx, cy, _ = i_r_pos
        cov = SZ * 0.155
        d.ellipse([cx - cov, cy - cov, cx + cov, cy + cov], fill=ESCURO)  # apaga o ponto original
        if i_mode == 'sinal':
            r = SZ * 0.075
            d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=AMBAR)
            for k, rr in enumerate((SZ * 0.16, SZ * 0.25)):
                d.arc([cx - rr, cy - rr, cx + rr, cy + rr], start=200, end=340, fill=AMBAR, width=max(2, int(SZ * 0.035)))
        elif i_mode == 'seta':
            tw, th = SZ * 0.20, SZ * 0.20
            d.polygon([(cx - tw * 0.4, cy - th / 2), (cx - tw * 0.4, cy + th / 2), (cx + tw * 0.6, cy)], fill=AMBAR)
    # --- sufixo AMBAR ---
    x = cx + (wm + gap - ws) / 2
    for ch in sub:
        w = larg(ch)
        if ch == 'a' and o_mode == 'tri_a':
            # "a" da Play vira BOTÃO PLAY âmbar (cunha = triângulo)
            tw, th = w * 0.96, SZ * 0.62
            tx = x + (w - tw) / 2
            ty = y + SZ * 0.55
            d.polygon([(tx, ty - th / 2), (tx, ty + th / 2), (tx + tw, ty)], fill=AMBAR)
        else:
            d.text((x, y), ch, font=f, fill=AMBAR)
        x += w


def celula(col, lin, draw_fn, rotulo):
    x0, y0 = col * CELL, lin * CELL
    draw_fn(x0 + CELL / 2, y0 + CELL / 2 - SZ * 0.75)
    wl = d.textlength(rotulo, font=f3)
    d.text((x0 + CELL / 2 - wl / 2, y0 + CELL - 56), rotulo, font=f3, fill=CINZA)


def w_flix_tv(cx, y):
    desenha_word(cx, y, 'Romi', 'Flix', o_mode='tv', i_mode='sinal')


def w_flix_cut(cx, y):
    desenha_word(cx, y, 'Romi', 'Flix', r_cut=True)


def w_play_tri(cx, y):
    desenha_word(cx, y, 'Romi', 'Play', o_mode='tri_a')


def w_play_i(cx, y):
    desenha_word(cx, y, 'Romi', 'Play', i_mode='seta')


celula(0, 0, w_flix_tv, '1 · O = mini TV com play + i com sinal')
celula(1, 0, w_flix_cut, '2 · R com recorte (espaco negativo)')
celula(0, 1, w_play_tri, '3 · "a" da Play = botao de play')
celula(1, 1, w_play_i, '4 · ponto do i = play')

d.line([CELL, 0, CELL, CELL * 2], fill=LINHA, width=3)
d.line([0, CELL, CELL * 2, CELL], fill=LINHA, width=3)

out = os.path.join(B, 'romi_grade_criativa.png')
img.save(out)
print('ok:', out)