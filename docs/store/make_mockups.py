"""Builds the Google Play screenshots (1080x1920) and feature graphic (1024x500).

Inputs: clean device captures in captures/clean, Unsplash photos (Unsplash License) in docs/store/unsplash,
the app's film LUTs in app/src/main/assets/luts. Output: docs/store/mockups/.
Run from the repo root: python docs/store/make_mockups.py
"""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
CAP = os.path.join(ROOT, "captures", "clean")
UNS = os.path.join(ROOT, "docs", "store", "unsplash")
LUTS = os.path.join(ROOT, "app", "src", "main", "assets", "luts")
OUT = os.path.join(ROOT, "docs", "store", "mockups")
os.makedirs(OUT, exist_ok=True)

FONT_BOLD = "C:/Windows/Fonts/segoeuib.ttf"
FONT_REG = "C:/Windows/Fonts/segoeui.ttf"
LOGO_COLORS = [(255, 230, 0), (46, 213, 115), (30, 79, 216), (224, 87, 79), (14, 150, 200), (176, 58, 132), (16, 110, 100)]

# ---------- film look: the app's LUTs + grain, vignette, fade ----------

def load_lut(name, n=33):
    a = np.asarray(Image.open(os.path.join(LUTS, name + ".png")).convert("RGB"), dtype=np.float32) / 255.0
    # image is (N rows = b) x (N*N cols = r + N*g)
    return a.reshape(n, n, n, 3)  # [b, g, r, c]

def apply_lut(img, lut):
    n = lut.shape[0]
    x = np.asarray(img, dtype=np.float32) / 255.0 * (n - 1)
    r, g, b = x[..., 0], x[..., 1], x[..., 2]
    r0, g0, b0 = [np.clip(np.floor(c).astype(int), 0, n - 2) for c in (r, g, b)]
    fr, fg, fb = (r - r0)[..., None], (g - g0)[..., None], (b - b0)[..., None]
    def at(db, dg, dr):
        return lut[b0 + db, g0 + dg, r0 + dr]
    c00 = at(0, 0, 0) * (1 - fr) + at(0, 0, 1) * fr
    c01 = at(0, 1, 0) * (1 - fr) + at(0, 1, 1) * fr
    c10 = at(1, 0, 0) * (1 - fr) + at(1, 0, 1) * fr
    c11 = at(1, 1, 0) * (1 - fr) + at(1, 1, 1) * fr
    c0 = c00 * (1 - fg) + c01 * fg
    c1 = c10 * (1 - fg) + c11 * fg
    return c0 * (1 - fb) + c1 * fb

def film(img, lut_name, seed, warm=0.04, fade=0.05, grain=0.035, vignette=0.35):
    img = img.convert("RGB")
    x = apply_lut(img, load_lut(lut_name))
    x[..., 0] += warm; x[..., 2] -= warm * 0.8
    x = fade + x * (1 - fade * 1.6)
    h, w = x.shape[:2]
    yy, xx = np.mgrid[0:h, 0:w]
    d = np.sqrt(((xx - w / 2) / (w / 2)) ** 2 + ((yy - h / 2) / (h / 2)) ** 2)
    x *= (1 - vignette * np.clip((d - 0.55) / 0.9, 0, 1) ** 1.5)[..., None]
    rng = np.random.default_rng(seed)
    x += rng.normal(0, grain, (h, w, 1)) + rng.normal(0, grain * 0.3, (h, w, 3))
    return Image.fromarray((np.clip(x, 0, 1) * 255).astype(np.uint8))

def cover(img, w, h):
    s = max(w / img.width, h / img.height)
    img = img.resize((round(img.width * s), round(img.height * s)), Image.LANCZOS)
    l, t = (img.width - w) // 2, (img.height - h) // 2
    return img.crop((l, t, l + w, t + h))

def rounded_paste(dst, src, xy, radius):
    m = Image.new("L", src.size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, src.width - 1, src.height - 1), radius, fill=255)
    dst.paste(src, xy, m)

PHOTOS = {  # Unsplash id -> film LUT
    "jWBQiZSQKkY": "kodak_gold_200", "lfho8r2GT6o": "fuji_superia_400", "3yCNPaCVa8o": "kodak_portra_400",
    "Ybi_w600sXI": "kodak_colorplus_200", "b4NfPTp99nM": "kodak_ultra_max_400", "mZGMMVugZmI": "fuji_pro_400h",
    "5IvIhQ-5vKY": "kodak_portra_400", "Gm_1cfBvW0I": "agfa_vista_200", "ED5CvCnUS9A": "kodak_ektar_100",
    "qZ8uAtKutw0": "kodak_gold_200", "SfnOJ6c3ySw": "fuji_superia_400", "WCLZ50CQzdc": "kodak_gold_200",
}

def photo(pid, w, h, seed):
    return film(cover(Image.open(os.path.join(UNS, pid + ".jpg")), w, h), PHOTOS[pid], seed)

# ---------- app screens with new photos ----------

def screen_camera():
    s = Image.open(os.path.join(CAP, "1-camera.png")).convert("RGB")
    rounded_paste(s, photo("3yCNPaCVa8o", 677, 902, 1), (201, 536), 22)       # viewfinder
    rounded_paste(s, photo("jWBQiZSQKkY", 127, 153, 2), (93, 2137), 6)       # last shot thumbnail
    return s

def screen_gallery():
    s = Image.open(os.path.join(CAP, "4-galerie.png")).convert("RGB")
    rows, cols = [(432, 788), (794, 1150), (1156, 1512)], [(0, 356), (362, 718), (724, 1080)]
    ids = ["jWBQiZSQKkY", "lfho8r2GT6o", "3yCNPaCVa8o", "Ybi_w600sXI", "b4NfPTp99nM", "mZGMMVugZmI",
           "5IvIhQ-5vKY", "ED5CvCnUS9A", "Gm_1cfBvW0I"]
    k = 0
    for (t, b) in rows:
        for (l, r) in cols:
            s.paste(photo(ids[k], r - l, b - t, 10 + k), (l, t)); k += 1
    return s

# ---------- mockup composition ----------

def background(w, h, seed):
    rng = np.random.default_rng(seed)
    bg = Image.new("RGB", (w, h), (12, 12, 12))
    glow = Image.new("RGB", (w, h), (0, 0, 0))
    d = ImageDraw.Draw(glow)
    for c in rng.permutation(len(LOGO_COLORS))[:4]:
        cx, cy, r = rng.uniform(0, w), rng.uniform(h * 0.35, h), rng.uniform(w * 0.25, w * 0.45)
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=tuple(int(v * 0.55) for v in LOGO_COLORS[c]))
    glow = glow.filter(ImageFilter.GaussianBlur(w * 0.16))
    bg = Image.fromarray(np.clip(np.asarray(bg, np.int16) + np.asarray(glow, np.int16), 0, 255).astype(np.uint8))
    g = rng.normal(0, 6, (h, w, 1))
    return Image.fromarray(np.clip(np.asarray(bg, np.float32) + g, 0, 255).astype(np.uint8))

def phone(screen, height):
    sw = round(height * screen.width / screen.height)
    bez = round(height * 0.018)
    W, H = sw + 2 * bez, height + 2 * bez
    rad = round(W * 0.12)
    ph = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(ph)
    d.rounded_rectangle((0, 0, W - 1, H - 1), rad, fill=(20, 20, 22, 255), outline=(70, 70, 74, 255), width=3)
    scr = screen.resize((sw, height), Image.LANCZOS)
    m = Image.new("L", scr.size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, sw - 1, height - 1), rad - bez, fill=255)
    ph.paste(scr, (bez, bez), m)
    cx, r = W // 2, round(W * 0.016)
    d.ellipse((cx - r, bez + r * 2, cx + r, bez + r * 4), fill=(5, 5, 5, 255))
    return ph

def text_center(d, y, s, font, fill, w):
    tw = d.textlength(s, font=font)
    d.text(((w - tw) / 2, y), s, font=font, fill=fill)

def mockup(screen, title, sub, seed, name):
    W, H = 1080, 1920
    img = background(W, H, seed)
    d = ImageDraw.Draw(img)
    size = 84
    font = ImageFont.truetype(FONT_BOLD, size)
    while d.textlength(title, font=font) > W - 120:
        size -= 4; font = ImageFont.truetype(FONT_BOLD, size)
    text_center(d, 120, title, font, (255, 255, 255), W)
    text_center(d, 120 + size + 28, sub, ImageFont.truetype(FONT_REG, 42), (200, 200, 205), W)
    ph = phone(screen, 1500)
    shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px, py = (W - ph.width) // 2, H - ph.height - 45
    ImageDraw.Draw(shadow).rounded_rectangle((px + 10, py + 30, px + ph.width - 10, py + ph.height + 10), 120, fill=(0, 0, 0, 170))
    img = Image.alpha_composite(img.convert("RGBA"), shadow.filter(ImageFilter.GaussianBlur(40)))
    img.alpha_composite(ph, (px, py))
    img.convert("RGB").save(os.path.join(OUT, name), quality=95)

def feature_graphic():
    W, H = 1024, 500
    img = background(W, H, 99).convert("RGBA")
    icon = Image.open(os.path.join(ROOT, "docs", "store", "play-icon-512.png")).convert("RGB").resize((300, 300), Image.LANCZOS)
    m = Image.new("L", icon.size, 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, 299, 299), 66, fill=255)
    img.paste(icon, (80, 100), m)
    d = ImageDraw.Draw(img)
    d.text((430, 150), "Dazz Cam", font=ImageFont.truetype(FONT_BOLD, 96), fill=(255, 255, 255))
    d.text((436, 280), "Vintage film camera", font=ImageFont.truetype(FONT_REG, 44), fill=(205, 205, 210))
    img.convert("RGB").save(os.path.join(OUT, "feature-graphic-1024x500.png"))

if __name__ == "__main__":
    cam, gal = screen_camera(), screen_gallery()
    picker = Image.open(os.path.join(CAP, "2-cameras.png")).convert("RGB")
    sett = Image.open(os.path.join(CAP, "3-reglages.png")).convert("RGB")
    texts = {
        "en": [("Shoot with real film vibes", "Vintage looks, live in the viewfinder"),
               ("18 vintage cameras", "Film, instant, toy and retro video"),
               ("Date stamp, frames & night mode", "Everything an old camera had"),
               ("Your shots, ready to share", "Select, delete and share in one tap")],
        "fr": [("L'âme de l'argentique", "Des looks vintage, en direct dans le viseur"),
               ("18 appareils vintage", "Argentique, instantané, jouet et vidéo rétro"),
               ("Date, cadres & mode nuit", "Tout ce qu'avait un vieil appareil"),
               ("Vos photos, prêtes à partager", "Sélectionnez, supprimez et partagez")],
    }
    for lang, t in texts.items():
        for i, (scr, (a, b)) in enumerate(zip([cam, picker, sett, gal], t), 1):
            mockup(scr, a, b, i, f"{lang}-{i}.jpg")
    feature_graphic()
    print("done:", sorted(os.listdir(OUT)))
