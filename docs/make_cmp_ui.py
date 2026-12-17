# make_cmp_ui.py — comparativo "versão atual | com otimizações" da auditoria de UI.
# Renderiza o mock da tela da IA (Luzia) com os valores reais de cor do app.
from PIL import Image, ImageDraw, ImageFont

W, H = 1610, 1900
BG = "#060608"
FONE = "#0B0B0E"
BORDA = "#23232B"
SURF = "#17171C"
SURF2 = "#1B1B22"
BRANCO = "#FFFFFF"
DIM_OLD = "#6B6B74"      # alpha 0.4 sobre preto (antes)
DIM_NEW = "#C9C9D4"      # alpha ~0.78 (depois)
ROXO = "#8B5CF6"
ROXO_E = "#6D4AE0"
ROXO_C = "#A78BFA"
AMBAR = "#F08C1B"
AMBAR_E = "#9A6206"
AMBAR_C = "#FFD469"
SOBRE = "#201000"

img = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(img)

def f(path, size):
    return ImageFont.truetype(path, size)

FB = "C:/Windows/Fonts/segoeuib.ttf"
FR = "C:/Windows/Fonts/segoeui.ttf"
FT = lambda s: f(FB, s)
TR = lambda s: f(FR, s)

def rr(box, r, fill=None, outline=None, width=1):
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)

def vgrad(box, r, c1, c2):
    x0, y0, x1, y1 = [int(v) for v in box]
    w, h = x1 - x0, y1 - y0
    grad = Image.new("RGB", (w, h))
    gd = ImageDraw.Draw(grad)
    for y in range(h):
        t = y / max(1, h - 1)
        col = tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3))
        gd.line([(0, y), (w, y)], fill=col)
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, w - 1, h - 1], radius=r, fill=255)
    img.paste(grad, (x0, y0), mask)

def hexc(h):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))

def center_text(cx, y, s, font, fill):
    w = d.textlength(s, font=font)
    d.text((cx - w / 2, y), s, font=font, fill=fill)

def star(cx, cy, r, fill):
    import math
    pts = []
    for i in range(8):
        ang = math.pi / 4 * i - math.pi / 2
        rad = r if i % 2 == 0 else r * 0.38
        pts.append((cx + rad * math.cos(ang), cy + rad * math.sin(ang)))
    d.polygon(pts, fill=fill)

def speaker(x, y, s, fill):
    # caixinha + cone + onda
    d.rectangle([x, y + s * 0.32, x + s * 0.3, y + s * 0.68], fill=fill)
    d.polygon([(x + s * 0.3, y + s * 0.32), (x + s * 0.62, y + s * 0.05), (x + s * 0.62, y + s * 0.95), (x + s * 0.3, y + s * 0.68)], fill=fill)
    d.arc([x + s * 0.55, y + s * 0.2, x + s * 1.05, y + s * 0.8], -60, 60, fill=fill, width=max(2, int(s * 0.09)))

# ---------- título ----------
center_text(W / 2, 46, "Romi Play — auditoria de UI", FT(46), BRANCO)
center_text(W / 2, 106, "tela da IA (Luzia) — antes e depois das otimizações", TR(26), DIM_OLD)

# ---------- telefones ----------
PW, PH = 700, 1420
M = 70
GAP = 70
TY = 165

def phone(px, antigo):
    # moldura
    rr([px, TY, px + PW, TY + PH], 46, fill=FONE, outline=BORDA, width=3)
    # label
    center_text(px + PW / 2, TY - 0 + 0, "", TR(20), BRANCO)
    pad = 30
    ix0, ix1 = px + pad, px + PW - pad
    cx = px + PW / 2
    suauve = DIM_OLD if antigo else DIM_NEW
    # header: avatar + nome
    av = 104
    ay = TY + 40
    if antigo:
        vgrad([cx - av / 2, ay, cx + av / 2, ay + av], av // 2, hexc(ROXO), hexc(ROXO_E))
    else:
        d.ellipse([cx - av / 2, ay, cx + av / 2, ay + av], fill=AMBAR)
    d.ellipse([cx - av / 2, ay, cx + av / 2, ay + av], outline=(ROXO_C if antigo else AMBAR_C), width=3)
    # "ícone" dentro do avatar (faísca da IA)
    star(cx, ay + av / 2, 30, SOBRE if not antigo else BRANCO)
    ny = ay + av + 18
    center_text(cx, ny, "Luzia · IA", FT(36), BRANCO)
    center_text(cx, ny + 46, "pergunta e ela monta seu cardápio de drama", TR(24), suauve)
    # chip DUBLADO (antes: emoji como ícone; depois: texto limpo)
    chy = ny + 120
    chw = d.textlength("DUBLADO", font=TR(26)) + 84
    rr([cx - chw / 2, chy, cx + chw / 2, chy + 52], 26, fill=SURF2, outline=BORDA, width=2)
    if antigo:
        speaker(cx - chw / 2 + 18, chy + 12, 28, AMBAR_C)
        d.text((cx - chw / 2 + 56, chy + 12), "DUBLADO", font=TR(26), fill=AMBAR_C)
    else:
        d.text((cx - chw / 2 + 26, chy + 12), "DUBLADO", font=FT(26), fill=AMBAR_C)    # card de pergunta
    qy = chy + 120
    if antigo:
        rr([ix0 + 6, qy + 10, ix1 + 6, qy + 250], 26, fill="#221A33")  # sombra roxa (antes)
    rr([ix0, qy, ix1, qy + 240], 26, fill=SURF, outline=BORDA, width=2)
    d.text((ix0 + 26, qy + 26), "Qual drama pra hoje?", font=FT(30), fill=BRANCO)
    d.text((ix0 + 26, qy + 72), "42 sessões assistidas", font=TR(24), fill=suauve)
    d.text((ix0 + 26, qy + 108), "seus filtros salvos", font=TR(24), fill=suauve)
    d.text((ix0 + 26, qy + 150), "drama · 2026 · PT-BR", font=TR(24), fill=suauve)
    # número gigante com sombra (antes) vs chapado (depois)
    nny = qy + 280
    if antigo:
        d.text((ix0 + 8, nny + 6), "140", font=FT(120), fill="#000000")
    d.text((ix0, nny), "140", font=FT(120), fill=AMBAR)
    d.text((ix0 + d.textlength("140", font=FT(120)) + 16, nny + 56), "filmes no catálogo", font=TR(26), fill=suauve)
    # botões
    by = nny + 190
    if antigo:
        vgrad([ix0, by, ix1, by + 84], 22, hexc(AMBAR_C), hexc(AMBAR_E))  # gradiente genérico
    else:
        rr([ix0, by, ix1, by + 84], 22, fill=AMBAR)
    center_text(cx, by + 24, "Perguntar à Luzia", FT(30), SOBRE)
    by2 = by + 104
    rr([ix0, by2, ix1, by2 + 84], 22, outline=(BORDA if not antigo else "#3A3A46"), width=2)
    center_text(cx, by2 + 24, "Ver tokens da API", FT(30), BRANCO)
    # nav inferior
    nv = TY + PH - 118
    rr([px + 22, nv, px + PW - 22, nv + 84], 26, fill=SURF2, outline=BORDA, width=2)
    itens = ["Início", "TV", "Filmes", "Séries", "Perfil"]
    ativo = 2
    iw = (PW - 44) / 5
    for i, it in enumerate(itens):
        x = px + 22 + i * iw
        if i == ativo:
            rr([x + 6, nv + 10, x + iw - 6, nv + 74], 18, fill=AMBAR)
        center_text(x + iw / 2, nv + 28, it, FT(22) if i == ativo else TR(22), SOBRE if i == ativo else DIM_NEW)
    # label do lado
    center_text(cx, TY + PH + 16, "VERSÃO ATUAL" if antigo else "COM OTIMIZAÇÕES", FT(30), DIM_OLD if antigo else AMBAR)
phone(M, True)
phone(M + PW + GAP, False)

# ---------- rodapé ----------
fy = TY + PH + 70
lines = [
    "1  roxo da IA → âmbar da marca      4  texto alpha 0.4/0.55 → 0.66–0.72 (AA)",
    "2  botões gradiente → chapados      5  emojis → ícone limpo (grade)",
    "3  nav e abas com clique seco →     6  sombras roxas/órfãs → removidas (hierarquia = cor/peso)",
    "    movimento elástico + haptic",
]
for i, ln in enumerate(lines):
    d.text((M, fy + i * 44), ln, font=TR(26), fill=DIM_NEW)

img.save("docs/ui_cmp_antes_depois.png")
print("ok", img.size)