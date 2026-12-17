# make_romi_anim3.py — splash 9:16 com ELÁSTICO (pedido do Rodrigo):
# play no centro → clique (press+ripple+pop) → letras saem FLUIDAS COM ELÁSTICO
# (overshoot+assentamento), cada uma pro seu lado: "Romi" e "Pl" pra esquerda,
# "y" pra direita; o "a" (triângulo) PERMANECE centralizado e só assenta no fim.
from PIL import Image, ImageDraw, ImageFont
import os, math, wave, struct, subprocess

B = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', 'webapp', 'brand'))
FR = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '_tmp', 'romi_frames3'))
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


def elastic_out(p):
    # elástico clássico: overshoot + assentamento
    if p <= 0: return 0.0
    if p >= 1: return 1.0
    return math.pow(2, -10 * p) * math.sin((p - 0.075) * (2 * math.pi) / 0.3) + 1


def smooth(p):
    return p * p * (3 - 2 * p)


T0, T1 = 8, 16     # clique
S0, S1 = 16, 46    # elástico
frames = []
for t in range(N):
    img = Image.new('RGB', (W, H), BG)
    d = ImageDraw.Draw(img)
    if t < T0:
        s = 1 + 0.05 * math.sin(2 * math.pi * t / 16)
        desenha_tri(d, CXM, CYM, SZ * 0.85 * s, SZ * 0.95 * s)
    elif t < T1:
        k = t - T0
        s = {0: 1.0, 1: 0.84, 2: 0.84, 3: 1.10, 4: 1.04, 5: 1.0, 6: 1.0, 7: 1.0}[k]
        desenha_tri(d, CXM, CYM, SZ * 0.85 * s, SZ * 0.95 * s)
        for off, lw in ((0, 3), (4, 2)):
            p = max(0.0, (k - off) / 7.0)
            if 0 < p < 1:
                r = 30 + 190 * (1 - (1 - p) ** 3)
                cor = '#%02X%02X%02X' % tuple(int(lerp(a, b, p)) for a, b in ((0xF5, 0x06), (0xA6, 0x06), (0x23, 0x08)))
                d.ellipse([CXM - r, CYM - r, CXM + r, CYM + r], outline=cor, width=lw)
    else:
        p = min(1.0, (t - S0) / (S1 - S0))
        pe = elastic_out(p)          # elástico pras letras
        ps = smooth(min(1.0, p))     # suave pro triângulo
        # triângulo ("a") PERMANECE centralizado; só assenta no slot no fim
        tp = smooth(max(0.0, (p - 0.55) / 0.45))
        tcx = lerp(CXM, tri_cx, tp)
        tcy = lerp(CYM, y0 + SZ * 0.55, tp)
        tw = lerp(SZ * 0.85, tri_w, tp)
        th = lerp(SZ * 0.95, SZ * 0.62, tp)
        desenha_tri(d, tcx, tcy, tw, th)
        # letras: saem do play com ELÁSTICO (cada uma pro seu lado)
        for ch, cor, xf in letters:
            if ch == 'a':
                continue
            sc = lerp(0.3, 1.0, ps)
            g = glyphs[ch]
            gw, gh = max(1, int(g.width * sc)), max(1, int(g.height * sc))
            gs = g.resize((gw, gh), Image.BILINEAR)
            PT = int(SZ * 0.3)
            tx = lerp(CXM - (larg(ch) * sc) / 2, xf, pe)   # elástico: estica e volta
            ty = lerp(CYM - PT * 0.5, y0, ps)
            img.paste(gs, (int(tx - PAD * sc), int(ty - PT * sc)), gs)
    img.save(os.path.join(FR, '%03d.png' % t))
    frames.append(img)

gif_path = os.path.join(B, 'romi_play_elastico.gif')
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
mp4_path = os.path.join(B, 'romi_play_elastico.mp4')
subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(), '-y', '-framerate', str(FPS), '-i', os.path.join(FR, '%03d.png'),
                '-i', wav_path, '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '20', '-c:a', 'aac', '-b:a', '96k', '-shortest', mp4_path],
               check=True, capture_output=True)
print('gif:', os.path.getsize(gif_path), '| mp4:', os.path.getsize(mp4_path))