# make_romi_anim2.py — splash 9:16 (540×960), 3 s, fundo preto:
# play triangular no centro → clique (press + ripple + pop) → letras escorregam do
# play para os lados e se encaixam: "Romi" branco, "Play" âmbar, triângulo = "a".
# Gera: romi_play_splash.gif + romi_play_splash.mp4 (com som de pop) + frames/ e pop.wav.
from PIL import Image, ImageDraw, ImageFont
import os, math, wave, struct, subprocess, shutil

B = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', 'webapp', 'brand'))
FR = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '_tmp', 'romi_frames'))
BG = '#060608'
AMBAR = '#F5A623'
BRANCO = '#F4F4F6'
FB = 'C:/Windows/Fonts/arialbd.ttf'

W, H = 540, 960
FPS = 20
N = 60
SZ = 78
os.makedirs(FR, exist_ok=True)

f = ImageFont.truetype(FB, SZ)
d0 = ImageDraw.Draw(Image.new('RGB', (10, 10)))


def larg(ch):
    return d0.textlength(ch, font=f)


# ---------- layout final ----------
main, sub = 'Romi', 'Play'
wm_main = sum(larg(c) for c in main)
w_a = larg('a')
gap = 12
tri_w = w_a * 1.02
ws = sum(larg(c) for c in sub if c != 'a') + tri_w
total = wm_main + gap + ws
x0 = (W - total) / 2
y0 = (H - SZ) / 2 + SZ * 0.06

letters = []  # (char, cor, x_final)
x = x0
for c in main:
    letters.append((c, BRANCO, x))
    x += larg(c)
x += gap
for c in sub:
    if c == 'a':
        letters.append(('a', AMBAR, x))  # triângulo
    else:
        letters.append((c, AMBAR, x))
    x += larg(c)
tri_final = next(l for l in letters if l[0] == 'a')
tri_cx = tri_final[2] + tri_w / 2

# ---------- glifos pré-renderizados (RGBA) ----------
PAD = 30


def glifo(ch, cor):
    wch = int(larg(ch)) + PAD * 2
    im = Image.new('RGBA', (wch, int(SZ * 1.6)), (0, 0, 0, 0))
    dd = ImageDraw.Draw(im)
    dd.text((PAD, int(SZ * 0.3)), ch, font=f, fill=cor)
    return im


glyphs = {}
for ch, cor, xf in letters:
    if ch != 'a':
        glyphs[ch] = glifo(ch, cor)


def desenha_tri(d, cx, cy, w, h, fill=AMBAR):
    d.polygon([(cx - w * 0.42, cy - h / 2), (cx - w * 0.42, cy + h / 2), (cx + w * 0.58, cy)], fill=fill)


def lerp(a, b, p):
    return a + (b - a) * p


def ease_out(p):
    return 1 - (1 - p) ** 3


def ease_smooth(p):
    return p * p * (3 - 2 * p)


T_PRESS0, T_PRESS1 = 8, 16   # clique + ripple
T_SLIDE0, T_SLIDE1 = 16, 44  # letras escorregando
CXM, CYM = W / 2, H / 2

frames = []
for t in range(N):
    img = Image.new('RGB', (W, H), BG)
    d = ImageDraw.Draw(img)

    # ---- fase do triângulo/play ----
    if t < T_PRESS0:
        s = 1 + 0.05 * math.sin(2 * math.pi * t / 16)
        desenha_tri(d, CXM, CYM, SZ * 0.85 * s, SZ * 0.95 * s)
    elif t < T_PRESS1:
        # clique: press → overshoot → volta
        k = t - T_PRESS0
        s = {0: 1.0, 1: 0.84, 2: 0.84, 3: 1.10, 4: 1.04, 5: 1.0, 6: 1.0, 7: 1.0}[k]
        desenha_tri(d, CXM, CYM, SZ * 0.85 * s, SZ * 0.95 * s)
        # ripple: 2 anéis expandindo
        for off, lw in ((0, 3), (4, 2)):
            p = max(0.0, (k - off) / 7.0)
            if 0 < p < 1:
                r = 30 + 190 * ease_out(p)
                cor = '#%02X%02X%02X' % tuple(int(lerp(a, b, p)) for a, b in
                                              ((0xF5, 0x06), (0xA6, 0x06), (0x23, 0x08)))
                d.ellipse([CXM - r, CYM - r, CXM + r, CYM + r], outline=cor, width=lw)
    else:
        # ---- letras escorregando do play para os lados ----
        p = ease_smooth(min(1.0, (t - T_SLIDE0) / (T_SLIDE1 - T_SLIDE0)))
        p_out = ease_out(min(1.0, (t - T_SLIDE0) / (T_SLIDE1 - T_SLIDE0)))
        for ch, cor, xf in letters:
            wch = larg(ch)
            if ch == 'a':
                # triângulo: do centro para o slot do "a"
                cx = lerp(CXM, tri_cx, p_out)
                cy = lerp(CYM, y0 + SZ * 0.55, p_out)
                desenha_tri(d, cx, cy, lerp(SZ * 0.85, tri_w, p), lerp(SZ * 0.95, SZ * 0.62, p))
            else:
                g = glyphs[ch]
                sc = lerp(0.3, 1.0, p)
                gw, gh = max(1, int(g.width * sc)), max(1, int(g.height * sc))
                gs = g.resize((gw, gh), Image.BILINEAR)
                PT = int(SZ * 0.3)  # offset do texto dentro do glifo
                tx = lerp(CXM - (wch * sc) / 2, xf, p)   # esquerda do texto: do centro p/ final
                ty = lerp(CYM - PT * 0.5, y0, p)          # baseline: quase no centro, assenta em y0
                img.paste(gs, (int(tx - PAD * sc), int(ty - PT * sc)), gs)

    img.save(os.path.join(FR, '%03d.png' % t))
    frames.append(img)

# ---------- GIF ----------
gif_path = os.path.join(B, 'romi_play_splash.gif')
frames[0].save(gif_path, save_all=True, append_images=frames[1:], duration=int(1000 / FPS), loop=0, optimize=True)

# ---------- POP.wav (3 s, pop em 0.45 s) ----------
SR = 44100
pop_len = int(SR * 0.22)
pop = []
for i in range(pop_len):
    tt = i / SR
    env = math.exp(-tt * 26)
    fq = lerp(760, 190, min(1.0, tt / 0.16))
    v = math.sin(2 * math.pi * fq * tt) * env * 0.85
    v += (math.sin(2 * math.pi * 1500 * tt) * math.exp(-tt * 60)) * 0.5  # transient
    pop.append(max(-1, min(1, v)))
wav_path = os.path.join(FR, 'pop.wav')
with wave.open(wav_path, 'w') as wv:
    wv.setnchannels(1)
    wv.setsampwidth(2)
    wv.setframerate(SR)
    silence = b'\x00\x00' * int(SR * 0.45)
    body = b''.join(struct.pack('<h', int(v * 32767)) for v in pop)
    tail = b'\x00\x00' * (int(SR * 3) - int(SR * 0.45) - pop_len)
    wv.writeframes(silence + body + tail)

# ---------- MP4 ----------
import imageio_ffmpeg
ff = imageio_ffmpeg.get_ffmpeg_exe()
mp4_path = os.path.join(B, 'romi_play_splash.mp4')
subprocess.run([ff, '-y', '-framerate', str(FPS), '-i', os.path.join(FR, '%03d.png'),
                '-i', wav_path, '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '20',
                '-c:a', 'aac', '-b:a', '96k', '-shortest', mp4_path],
               check=True, capture_output=True)

print('gif:', gif_path, os.path.getsize(gif_path))
print('mp4:', mp4_path, os.path.getsize(mp4_path))