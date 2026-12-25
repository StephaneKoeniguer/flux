import cairocffi as cairo, math, sys, os
from PIL import Image
out = sys.argv[1]
os.makedirs(out, exist_ok=True)

def vagues(ctx, s, couleur, epaisseur):
    ctx.set_source_rgba(*couleur)
    ctx.set_line_width(epaisseur * s)
    ctx.set_line_cap(cairo.LINE_CAP_ROUND)
    for y in (0.36, 0.52, 0.68):
        ctx.move_to(0.24*s, y*s)
        ctx.curve_to(0.38*s, (y-0.09)*s, 0.50*s, (y+0.09)*s, 0.62*s, y*s)
        ctx.curve_to(0.68*s, (y-0.045)*s, 0.72*s, (y-0.045)*s, 0.76*s, (y-0.01)*s)
        ctx.stroke()

def application(s, marge=0.0):
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, s, s)
    ctx = cairo.Context(surf)
    m = marge*s; c = s-2*m; r = 0.225*c
    ctx.new_sub_path()
    ctx.arc(m+c-r, m+r, r, -math.pi/2, 0); ctx.arc(m+c-r, m+c-r, r, 0, math.pi/2)
    ctx.arc(m+r, m+c-r, r, math.pi/2, math.pi); ctx.arc(m+r, m+r, r, math.pi, 3*math.pi/2)
    ctx.close_path()
    g = cairo.LinearGradient(0, m, 0, m+c)
    g.add_color_stop_rgb(0, 0.10, 0.62, 0.58)
    g.add_color_stop_rgb(1, 0.03, 0.38, 0.40)
    ctx.set_source(g); ctx.fill()
    ctx.save(); ctx.translate(m, m); vagues(ctx, c, (1,1,1,1), 0.075); ctx.restore()
    return surf

def vers_pil(surf):
    s = surf.get_width()
    img = Image.frombuffer("RGBA", (s, s), bytes(surf.get_data()), "raw", "BGRA", 0, 1)
    return img.copy()

# Icône d'application (macOS : marge de ~10 % comme les icônes système)
grande = vers_pil(application(1024, 0.09))
grande.save(f"{out}/flux.png")
grande.save(f"{out}/flux.icns", sizes=[(16,16),(32,32),(64,64),(128,128),(256,256),(512,512),(1024,1024)])
plein = vers_pil(application(256, 0.0))
plein.save(f"{out}/flux.ico", sizes=[(16,16),(24,24),(32,32),(48,48),(64,64),(128,128),(256,256)])
# Icônes de fenêtre (ressources de l'application)
for t in (16, 32, 64, 128, 256):
    vers_pil(application(t*4, 0.0)).resize((t, t), Image.LANCZOS).save(f"{out}/fenetre-{t}.png")
# Icône de barre système : vagues seules, sur fond transparent
for t in (16, 32, 44, 64):
    s = t*4
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, s, s); ctx = cairo.Context(surf)
    ctx.translate(-0.12*s, -0.02*s); ctx.scale(1.24, 1.24)
    vagues(ctx, s, (0.1,0.62,0.58,1), 0.10)
    vers_pil(surf).resize((t, t), Image.LANCZOS).save(f"{out}/barre-{t}.png")
print("ok")
