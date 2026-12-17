# make_menu_demo.py — demo do menu fluido: pílula âmbar desliza entre as abas com
# spring, ícone "pop" no clique e o conteúdo dá crossfade direcional. GIF 640×220.
from PIL import Image, ImageDraw, ImageFont
import os, math

B = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', 'webapp', 'brand'))
BG, NAV, AMBAR, BRANCO, CINZA, CARD = '#060608', '#131318', '#F5A623', '#F4F4F6', '#8A8A99', '#1E1E28'
FB = 'C:/Windows/Fonts/arialbd.ttf'
FR = 'C:/Windows/Fonts/arial.ttf'
W, H = 640, 220
ABAS = ['Início', 'TV', 'Filmes', 'Séries', 'Perfil']
N = 48  # frames (~2.4s)

f_label = ImageFont.truetype(FR, 15)
f_chip = ImageFont.truetype(FB, 13)

bw = W // len(ABAS)


def ease_spring(p):
    # mola: overshoot + assentamento
    return 1 - math.exp(-6.5 * p) * math.cos(9.5 * p)


frames = []
for t in range(N):
    img = Image.new('RGB', (W, H), BG)
    d = ImageDraw.Draw(img)

    # ---- conteúdo (faixa acima) dá crossfade direcional ----
    # fase 1: conteúdo A some deslizando p/ esquerda; fase 2: B entra da direita
    tA0, tA1, tB0, tB1 = 0, 16, 14, 32
    if t < tA1:
        p = max(0.0, min(1.0, (t - tA0) / (tA1 - tA0)))
        dx = -int(90 * p)
        a = int(255 * (1 - p))
        cor = tuple(int(c * (0.35 + 0.65 * (1 - p))) for c in (0x2A, 0x2A, 0x36))
        d.rounded_rectangle([30 + dx, 26, W - 30 + dx, 118], radius=14, fill=cor)
        d.rounded_rectangle([50 + dx, 46, 240 + dx, 66], radius=8, fill='#33333F')
        d.rounded_rectangle([50 + dx, 78, 170 + dx, 92], radius=6, fill='#2B2B36')
    if t >= tB0:
        p = max(0.0, min(1.0, (t - tB0) / (tB1 - tB0)))
        dx = int(90 * (1 - ease_spring(min(1.0, p))))
        d.rounded_rectangle([30 + dx, 26, W - 30 + dx, 118], radius=14, fill=CARD)
        # "cards" do conteúdo novo entram em cascata (stagger)
        for i in range(3):
            pi = max(0.0, min(1.0, (p - 0.15 * i) / 0.7))
            if pi > 0:
                cy = 44 + int(14 * (1 - ease_spring(pi)))
                al = int(0x1E + (0x33 - 0x1E) * pi)
                d.rounded_rectangle([50 + i * 120 + dx, cy, 150 + i * 120 + dx, cy + 52], radius=10,
                                    fill=(al, al, al + 8))
        if p > 0.55:
            d.text((52, 102), 'Filmes', font=f_chip, fill=AMBAR)

    # ---- nav ----
    d.rounded_rectangle([0, H - 74, W, H], radius=0, fill=NAV)
    d.line([0, H - 74, W, H - 74], fill='#232330', width=2)

    # posição da pílula: 0 → 4 com spring (clica em "Séries")
    alvo = 3  # Séries
    p = max(0.0, min(1.0, (t - 4) / 22.0))
    pos = ease_spring(p) * alvo if t >= 4 else 0.0
    pos = max(0.0, min(float(alvo) + 0.12, pos))  # clamp leve do overshoot
    cx = pos * bw + bw / 2
    # pílula (fundo do item ativo)
    d.rounded_rectangle([cx - 44, H - 66, cx + 44, H - 30], radius=18, fill='#241C0E')
    # ícone do item ativo com POP (scale no clique)
    pop = 1.0
    if 6 <= t <= 14:
        k = (t - 6) / 8.0
        pop = 1 + 0.35 * math.sin(math.pi * k)
    r = 9 * pop
    d.rounded_rectangle([cx - r, H - 58 - r / 2, cx + r, H - 58 + r / 2], radius=4, fill=AMBAR if t >= 4 else CINZA)
    for i, nome in enumerate(ABAS):
        icx = i * bw + bw / 2
        ativo = (i == alvo and t >= 12) or (i == 0 and t < 4)
        cor = AMBAR if (i == alvo and t >= 10) or (i == 0 and t < 10) else CINZA
        wl = d.textlength(nome, font=f_label)
        d.text((icx - wl / 2, H - 34), nome, font=f_label, fill=cor)

    frames.append(img)

out = os.path.join(B, 'romi_menu_demo.gif')
frames[0].save(out, save_all=True, append_images=frames[1:], duration=50, loop=1, optimize=True)
print('ok:', out, os.path.getsize(out))