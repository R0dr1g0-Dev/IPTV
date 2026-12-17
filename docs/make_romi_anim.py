# make_romi_anim.py — intro RomiPLAY: o botão play sai do centro, encolhe e vira o
# "a" do nome, enquanto o nome se estende a partir dele. GIF (loop).
from PIL import Image, ImageDraw, ImageFont
import os, math, sys

B = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', 'webapp', 'brand'))
ESCURO, AMBAR, BRANCO = '#0F0F13', '#F5A623', '#F4F4F6'
FB = 'C:/Windows/Fonts/arialbd.ttf'
SZ = 96
W, H = 820, 320
# "curta" = versão mais rápida (pedido do Rodrigo): sem pulso longo, transição direta
SHORT = len(sys.argv) > 1 and sys.argv[1] == 'curta'
T_A, T_B = (6, 19) if SHORT else (10, 30)
N = 26 if SHORT else 44
DUR = 50 if SHORT else 55  # ms/frame

f = ImageFont.truetype(FB, SZ)
d0 = ImageDraw.Draw(Image.new('RGB', (10, 10)))


def larg(ch):
    return d0.textlength(ch, font=f)


# ---- layout final: "Romi" branco + "Pl" âmbar + TRIÂNGULO (o "a") + "y" âmbar ----
main = 'Romi'
sub = 'Play'  # P l [tri] y
wm_main = sum(larg(c) for c in main)
w_a = larg('a')
gap = 14
tri_w = w_a * 1.02
ws = sum(larg(c) for c in sub if c != 'a') + tri_w
total = wm_main + gap + ws
x0 = (W - total) / 2
y0 = (H - SZ) / 2 + SZ * 0.06

# posições das letras (para montar o wordmark final)
xs = {}
x = x0
for c in main:
    xs[('m', c)] = x
    x += larg(c)
xs[('m', 'end')] = x
x += gap
xs[('s', 'P')] = x
x += larg('P')
xs[('s', 'l')] = x
x += larg('l')
tri_x = x
x += tri_w
xs[('s', 'y')] = x
tri_cx = tri_x + tri_w / 2

# ---- wordmark final (imagem única) ----
WM = Image.new('RGB', (W, H), ESCURO)
dm = ImageDraw.Draw(WM)
for c in main:
    dm.text((xs[('m', c)], y0), c, font=f, fill=BRANCO)
dm.text((xs[('s', 'P')], y0), 'P', font=f, fill=AMBAR)
dm.text((xs[('s', 'l')], y0), 'l', font=f, fill=AMBAR)
dm.text((xs[('s', 'y')], y0), 'y', font=f, fill=AMBAR)


def desenha_tri(d, cx, cy, w, h, fill=AMBAR):
    d.polygon([(cx - w * 0.42, cy - h / 2), (cx - w * 0.42, cy + h / 2), (cx + w * 0.58, cy)], fill=fill)


def smooth(p):
    return p * p * (3 - 2 * p)


frames = []
T_A, T_B = 10, 30  # frames da transição
for t in range(N):
    img = Image.new('RGB', (W, H), ESCURO)
    d = ImageDraw.Draw(img)
    if t < T_A:
        # pulso do play no centro
        s = 1 + 0.10 * math.sin(math.pi * t / T_A)
        desenha_tri(d, W / 2, H / 2, SZ * 0.62 * s, SZ * 0.66 * s)
    elif t < T_B:
        p = smooth((t - T_A) / (T_B - T_A))
        # 1) nome se estende a partir do slot do triângulo (clip expandindo)
        rev = total * 1.35 * p
        left = max(0, int(tri_cx - rev / 2))
        right = min(W, int(tri_cx + rev / 2))
        if right > left:
            img.paste(WM.crop((left, 0, right, H)), (left, 0))
        # 2) triângulo viaja do centro para o slot, encolhendo
        cx = W / 2 + (tri_cx - W / 2) * p
        cy = H / 2 + (y0 + SZ * 0.55 - H / 2) * p
        w = SZ * 0.62 + (tri_w - SZ * 0.62) * p
        h = SZ * 0.66 + (SZ * 0.62 - SZ * 0.66) * p
        desenha_tri(d, cx, cy, w, h)
    else:
        # final: wordmark completo + triângulo no lugar do "a"
        img.paste(WM, (0, 0))
        desenha_tri(d, tri_cx, y0 + SZ * 0.55, tri_w, SZ * 0.62)
        # brilho sutil no final (2 frames)
        if t >= N - 4:
            dd = ImageDraw.Draw(img)
            dd.ellipse([tri_cx - tri_w * 0.75, y0 + SZ * 0.55 - tri_w * 0.75,
                        tri_cx + tri_w * 0.75, y0 + SZ * 0.55 + tri_w * 0.75],
                       outline='#3A2E14', width=2)
    frames.append(img)

out = os.path.join(B, 'romi_play_intro_curta.gif' if SHORT else 'romi_play_intro.gif')
frames[0].save(out, save_all=True, append_images=frames[1:], duration=DUR, loop=0, optimize=True)
print('ok:', out, os.path.getsize(out), 'bytes')