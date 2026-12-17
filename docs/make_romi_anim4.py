# make_romi_anim4.py — splash "estilo YouTube":
# 1) triângulo de play POPa no centro (back-out, som de pop);
# 2) as letras saem DE TRÁS do play (começam empilhadas atrás dele, escalam 0.25→1
#    e deslizam suaves ease-out pra cada lado: Romi/Pl esquerda, y direita);
# 3) o triângulo ("a") fica por cima durante a saída e assenta no slot no fim.
# Sem clique/ripple/elástico — fluido como a abertura do YouTube.
from PIL import Image, ImageDraw, ImageFont
import os, math, wave, struct, subprocess

B = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', 'webapp', 'brand'))
FR = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '_tmp', 'romi_frames4'))
BG, AMBAR, BRANCO = '#060608', '#F5A623', '#F4F4F6'
FB = 'C:/Windows/Fonts/arialbd.ttf'
W, H = 540, 960
FPS, N, SZ = 20, 60, 78
os.makedirs(FR, exist_ok=True)

f = ImageFont.truetype(FB, SZ)
d0 = ImageDraw.Draw(Image.new('RGB', (10, 10)))
larg = lambda ch: d0.textlength(ch, font=f)

main, sub = 'Romi', 'Play'
wm_main = sum(larg(c) for c in main)
w_a = larg('a')
gap = 12
tri_w = w_a * 1.02
ws = sum(larg(c) for c in sub if c != 'a') + tri_w
total = wm_main + gap + ws
x0 = (W - total) / 2
y0 = (H - SZ) / 2 + SZ * 0.06
letters = []
x = x0
for c in main:
    letters.append((c, BRANCO, x)); x += larg(c)
x += gap
for c in sub:
    letters.append((c, AMBAR, x))
    x += (tri_w if c == 'a' else larg(c))
tri_cx = next(l for l in letters if l[0] == 'a')[2] + tri_w / 2
CXM, CYM = W / 2, H / 2

PAD = 30


def glifo(ch, cor):
    im = Image.new('RGBA', (int(larg(ch)) + PAD * 2, int(SZ * 1.6)), (0, 0, 0, 0))
    ImageDraw.Draw(im).text((PAD, int(SZ * 0.3)), ch, font=f, fill=cor)
    return im


glyphs = {ch: glifo(ch, cor) for ch, cor, _ in letters if ch != 'a'}


def desenha_tri(d, cx, cy, w, h, fill=AMBAR):
    d.polygon([(cx - w * 0.42, cy - h / 2), (cx - w * 0.42, cy + h / 2), (cx + w * 0.58, cy)], fill=fill)


lerp = lambda a, b, p: a + (b - a) * p
smooth = lambda p: p * p * (3 - 2 * p)
ease_out = lambda p: 1 - (1 - p) ** 3


def back_out(p):
    c1, c3 = 1.70158, 2.70158
    q = p - 1
    return 1 + c3 * q ** 3 + c1 * q ** 2


P0 = 10    # pop do play
S0, S1 = 10, 42   # letras saem de trás do play
S2 = 52           # triângulo assenta no slot
frames = []
for t in range(N):
    img = Image.new('RGB', (W, H), BG)
    d = ImageDraw.Draw(img)
    if t < P0:
        s = back_out(t / P0)
        desenha_tri(d, CXM, CYM, SZ * 0.85 * s, SZ * 0.95 * s)
    else:
        p = min(1.0, (t - S0) / (S1 - S0))
        pe = ease_out(p)
        ps = smooth(p)
        # letras: EMBAIXO do triângulo, saindo de trás dele
        for ch, cor, xf in letters:
            if ch == 'a':
                continue
            sc = lerp(0.25, 1.0, ps)
            g = glyphs[ch]
            gw, gh = max(1, int(g.width * sc)), max(1, int(g.height * sc))
            gs = g.resize((gw, gh), Image.BILINEAR)
            PT = int(SZ * 0.3)
            tx = lerp(CXM - (larg(ch) * sc) / 2, xf, pe)
            ty = lerp(CYM - PT * 0.5, y0, ps)
            img.paste(gs, (int(tx - PAD * sc), int(ty - PT * sc)), gs)
        # triângulo POR CIMA: no centro durante a saída; assenta no slot depois
        tp = smooth(max(0.0, (t - S1) / (S2 - S1)))
        tcx = lerp(CXM, tri_cx, tp)
        tcy = lerp(CYM, y0 + SZ * 0.55, tp)
        tw = lerp(SZ * 0.85, tri_w, tp)
        th = lerp(SZ * 0.95, SZ * 0.62, tp)
        desenha_tri(d, tcx, tcy, tw, th)
    img.save(os.path.join(FR, '%03d.png' % t))
    frames.append(img)

gif_path = os.path.join(B, 'romi_play_youtube.gif')
frames[0].save(gif_path, save_all=True, append_images=frames[1:], duration=int(1000 / FPS), loop=0, optimize=True)

SR = 44100
pop_len = int(SR * 0.22)
pop = []
for i in range(pop_len):
    tt = i / SR
    env = math.exp(-tt * 26)
    fq = lerp(760, 190, min(1.0, tt / 0.16))
    v = math.sin(2 * math.pi * fq * tt) * env * 0.85 + math.sin(2 * math.pi * 1500 * tt) * math.exp(-tt * 60) * 0.5
    pop.append(max(-1, min(1, v)))
wav_path = os.path.join(FR, 'pop.wav')
with wave.open(wav_path, 'w') as wv:
    wv.setnchannels(1); wv.setsampwidth(2); wv.setframerate(SR)
    wv.writeframes(b'\x00\x00' * int(SR * 0.45) + b''.join(struct.pack('<h', int(v * 32767)) for v in pop) + b'\x00\x00' * (int(SR * 3) - int(SR * 0.45) - pop_len))

import imageio_ffmpeg
mp4_path = os.path.join(B, 'romi_play_youtube.mp4')
subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(), '-y', '-framerate', str(FPS), '-i', os.path.join(FR, '%03d.png'),
                '-i', wav_path, '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '20', '-c:a', 'aac', '-b:a', '96k', '-shortest', mp4_path],
               check=True, capture_output=True)
print('gif:', os.path.getsize(gif_path), '| mp4:', os.path.getsize(mp4_path))