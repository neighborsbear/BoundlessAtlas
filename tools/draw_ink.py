"""Draws the ink pictures of the hand-drawn map style. Run from the project folder; needs Pillow."""
import random
from PIL import Image

INK = {'#': (74, 40, 24, 255), '+': (128, 86, 52, 255), '.': (168, 128, 84, 255), 'o': (226, 205, 160, 255),
       'w': (240, 230, 204, 255), 'r': (150, 62, 36, 255)}
OUT = 'src/main/resources/assets/boundless_atlas/textures/gui/ink.png'
SHEET = 256
CELL = 16

STAMPS = {
    'leaf': [" ### ", "#oo+#", "#o++#", "#+++#", " ### ", "  #  ", "  #  "],
    'leaf2': ["  ##  ", " #oo# ", "#ooo+#", "#oo++#", "#++++#", " #### ", "  ##  ", "  ##  "],
    'bush': [" ## ", "#o+#", "#++#", " ## "],
    'birch': [" # ", "#o#", "#o#", "#+#", "#+#", " # ", " # "],
    'pine': ["  #  ", "  #  ", " #+# ", " #+# ", "#o++#", " #+# ", "#o++#", "#####", "  #  "],
    'pine2': ["   #   ", "  #+#  ", "  #+#  ", " #o++# ", "  #+#  ", " #o++# ", "#oo+++#", "#######", "   #   ", "   #   "],
    'snowpine': ["  #  ", " #w# ", " #w# ", "#ww+#", " #w# ", "#ww+#", "#####", "  #  "],
    'palm': [" ## ## ", "#o+#o+#", "#+###+#", " # # # ", "   #   ", "   #   ", "   #   ", "  ##   "],
    'fern': ["# #", " # ", " # "],
    'acacia': [" ##### ", "#oo+++#", " ##### ", "   #   ", "  ##   ", "   #   "],
    'dark': [" ##### ", "#o++++#", "#+++++#", "#+++++#", " ##### ", "  # #  "],
    'cherry': [" ### ", "#w.w#", "#.w.#", "#w.w#", " ### ", "  #  ", " ##  "],
    'grass': ["+ +", " + "],
    'tuft': ["  + ", "+ + ", " ++ "],
    'flower': [" r ", "r+r", " + "],
    'cactus': ["  #  ", "# #  ", "# # #", "### #", "  ###", "  #  "],
    'dune': ["    ####    ", "  ##    ##  ", "##   ..   ##"],
    'dune2': ["   ###  ", " ##   ##", "#   ..  "],
    'dots': [".  . ", "  .  ", ".   ."],
    'peak': ["      #      ", "     #o#     ", "    #oo+#    ", "    #oo+#    ", "   #ooo++#   ", "  #oo#o+++#  ", "  #o#oo+#+#  ",
             " #oooo+++++# ", " #oo#oo+#++# ", "#oo#ooo++#++#"],
    'peak2': ["     #    ", "    #o#   ", "    #o+#  ", "   #oo++# ", "  #oo#++# ", " #ooo++++#", " #o#oo+#+#", "#ooooo++++"],
    'snowpeak': ["      #      ", "     #w#     ", "    #ww+#    ", "   #www+.#   ", "   #w#ww#.#  ", "  #o#oo#++#  ", " #ooooo++++# ",
                 " #oo#oo+#++# ", "#oo#ooo++#++#"],
    'hill': ["   ####   ", " ##ooo+## ", "#oooo+++ #"],
    'hill2': ["  ###  ", " #oo+# ", "#ooo++#"],
    'mesa': ["  #######  ", " #ooooo++# ", " #######+# ", " #ooooo++# ", " #.....++# ", "#ooooooo++#", "###########"],
    'mesa2': [" ##### ", "#ooo++#", "#...++#", "#ooo++#", "#######"],
    'shroom': ["  ###  ", " #wrw# ", "#rwrrw#", "#######", "  #o#  ", "  #o#  "],
    'shroom2': [" ### ", "#rwr#", "#####", "  #  "],
    'reed': ["# #", "# #", "+ +"],
    'ripple': [".... "],
    'flake': [" . ", ". .", " . "],
    'stone': [" ## ", "#o+#", "####"],
    'spike': ["  #  ", "  #  ", " #+# ", " #+# ", "#o++#", "#o++#"],
    'flame': ["  r  ", " rr  ", " r#r ", "r##r ", " ##  "],
    'fungus': [" ##### ", "#rrrrr#", "#r###r#", "   #   ", "   #   ", "   #   "],
    'chorus': ["# #  ", "# # #", "### #", " ### ", "  #  ", "  #  "],
    'pillar': [" ## ", "#o+#", "#o+#", "#o+#", "#o+#", "#o+#"],
    'crack': ["#   ", " #  ", " ## ", "  # ", " #  ", " ## "],
    'island': [" ####### ", "#ooooo++#", " ##+++## ", "   ###   "],
}

# Every look has four pictures, each a list of (stamp, x, y). Stamps lower on the picture stand in front.
LOOKS = [
    ('plains', [[('grass', 3, 4), ('grass', 10, 10)], [('tuft', 8, 5)], [('grass', 2, 11)], [('grass', 11, 3), ('tuft', 3, 9)]]),
    ('flowers', [[('flower', 2, 3), ('flower', 10, 9)], [('flower', 8, 3), ('grass', 3, 10)], [('grass', 10, 4), ('flower', 3, 9)], [('flower', 5, 6), ('flower', 12, 2)]]),
    ('forest', [[('leaf2', 0, 0), ('leaf', 9, 1), ('leaf', 5, 7)], [('leaf', 2, 1), ('leaf2', 9, 2), ('leaf', 3, 9)], [('leaf', 0, 2), ('leaf', 7, 0), ('leaf2', 9, 8)], [('leaf2', 4, 0), ('leaf', 0, 8), ('leaf', 10, 7)]]),
    ('birch', [[('birch', 2, 1), ('birch', 8, 0), ('birch', 5, 7), ('birch', 12, 7)], [('birch', 1, 4), ('birch', 6, 1), ('birch', 11, 5)], [('birch', 3, 0), ('birch', 12, 2), ('birch', 7, 8)], [('birch', 1, 8), ('birch', 7, 3), ('birch', 12, 8)]]),
    ('dark', [[('dark', 0, 0), ('dark', 8, 2), ('dark', 3, 8)], [('dark', 1, 2), ('dark', 8, 0), ('dark', 8, 8)], [('dark', 4, 0), ('dark', 0, 7), ('dark', 8, 9)], [('dark', 0, 1), ('dark', 9, 3), ('dark', 2, 9)]]),
    ('conifer', [[('pine2', 0, 0), ('pine', 9, 0), ('pine', 6, 6)], [('pine', 1, 1), ('pine2', 8, 3), ('pine', 3, 7)], [('pine', 3, 0), ('pine', 10, 2), ('pine', 1, 7), ('pine', 7, 7)], [('pine2', 5, 0), ('pine', 0, 5), ('pine', 11, 6)]]),
    ('snowforest', [[('snowpine', 1, 0), ('snowpine', 9, 2), ('snowpine', 4, 8)], [('snowpine', 3, 1), ('snowpine', 10, 6), ('flake', 1, 11)], [('snowpine', 0, 3), ('snowpine', 7, 0), ('snowpine', 9, 8)], [('snowpine', 5, 2), ('snowpine', 0, 7), ('flake', 12, 2)]]),
    ('jungle', [[('palm', 0, 0), ('palm', 8, 2), ('leaf', 3, 8), ('fern', 12, 12)], [('leaf2', 1, 0), ('palm', 8, 0), ('palm', 3, 7)], [('palm', 5, 0), ('leaf', 0, 6), ('palm', 8, 7)], [('palm', 0, 2), ('leaf2', 9, 0), ('palm', 7, 8), ('fern', 2, 12)]]),
    ('savanna', [[('acacia', 1, 2), ('grass', 11, 11)], [('acacia', 7, 6), ('grass', 2, 3)], [('acacia', 0, 0), ('acacia', 8, 8)], [('grass', 4, 4), ('grass', 10, 9)]]),
    ('desert', [[('dune', 2, 3), ('dune2', 6, 10)], [('dune2', 1, 4), ('cactus', 10, 6)], [('dune', 3, 8), ('dots', 2, 2)], [('dune2', 7, 3), ('dune2', 1, 10)]]),
    ('badlands', [[('mesa', 2, 3)], [('mesa2', 1, 1), ('mesa2', 8, 8)], [('mesa', 4, 7), ('dots', 1, 2)], [('mesa2', 7, 3), ('dots', 1, 11)]]),
    ('snow', [[('flake', 3, 3), ('dots', 9, 10)], [('dune2', 6, 5), ('flake', 1, 11)], [('dots', 2, 5), ('flake', 11, 2)], [('dune2', 1, 9), ('flake', 10, 4)]]),
    ('swamp', [[('leaf', 1, 1), ('reed', 10, 4), ('ripple', 8, 8), ('ripple', 2, 13)], [('reed', 3, 3), ('ripple', 2, 7), ('leaf', 9, 6)], [('ripple', 9, 3), ('leaf2', 2, 5), ('reed', 11, 9)], [('reed', 12, 2), ('leaf', 4, 2), ('ripple', 3, 11), ('ripple', 10, 9)]]),
    ('beach', [[('dots', 3, 4), ('dots', 9, 10)], [('dots', 8, 3), ('dots', 1, 9)], [('dots', 2, 2), ('dots', 10, 7)], [('dots', 6, 6), ('dots', 1, 12)]]),
    ('mushroom', [[('shroom', 1, 1), ('shroom2', 9, 9)], [('shroom2', 2, 3), ('shroom', 8, 7)], [('shroom', 5, 5)], [('shroom2', 1, 9), ('shroom2', 9, 2)]]),
    ('cherry', [[('cherry', 1, 1), ('cherry', 9, 3), ('flower', 4, 12)], [('cherry', 4, 0), ('cherry', 9, 8), ('cherry', 0, 8)], [('cherry', 8, 0), ('cherry', 2, 6)], [('cherry', 0, 2), ('cherry', 6, 7), ('cherry', 11, 1)]]),
    ('mountain', [[('peak', 1, 4)], [('peak2', 0, 1), ('peak2', 6, 7)], [('peak', 2, 2), ('hill2', 0, 12)], [('peak2', 5, 0), ('peak2', 0, 7)]]),
    ('snowmountain', [[('snowpeak', 1, 4)], [('snowpeak', 2, 1), ('hill2', 0, 11)], [('snowpeak', 1, 6)], [('snowpeak', 0, 2), ('flake', 12, 12)]]),
    ('woodmountain', [[('peak', 2, 0), ('pine', 0, 7), ('pine', 9, 7)], [('peak2', 5, 0), ('pine', 1, 3), ('pine', 5, 7)], [('peak', 1, 2), ('leaf', 10, 9)], [('peak2', 0, 2), ('pine', 10, 5), ('leaf', 6, 9)]]),
    ('hills', [[('hill', 3, 3), ('hill2', 0, 10)], [('hill2', 1, 3), ('hill', 5, 9)], [('hill', 0, 6), ('hill2', 9, 11)], [('hill2', 8, 2), ('hill', 1, 8)]]),
    ('woodhills', [[('hill', 5, 2), ('leaf', 1, 0), ('hill2', 0, 11), ('leaf', 9, 8)], [('hill2', 1, 2), ('leaf', 9, 0), ('hill', 5, 11), ('leaf', 2, 7)], [('hill', 0, 4), ('leaf', 10, 2), ('leaf', 4, 8)], [('hill2', 8, 1), ('leaf', 1, 3), ('hill', 1, 12), ('leaf', 10, 7)]]),
    ('nether', [[('spike', 2, 2), ('flame', 10, 8)], [('spike', 9, 4), ('dots', 2, 10)], [('flame', 3, 3), ('spike', 8, 9)], [('spike', 1, 7), ('spike', 10, 1)]]),
    ('fungi', [[('fungus', 1, 1), ('fungus', 8, 8)], [('fungus', 7, 1), ('fungus', 0, 7)], [('fungus', 4, 4), ('fern', 12, 12)], [('fungus', 0, 2), ('fungus', 9, 5)]]),
    ('basalt', [[('pillar', 2, 1), ('pillar', 7, 5), ('pillar', 11, 1)], [('pillar', 4, 2), ('pillar', 9, 8)], [('pillar', 1, 8), ('pillar', 6, 3), ('pillar', 11, 7)], [('pillar', 3, 6), ('pillar', 9, 2)]]),
    ('end', [[('island', 3, 5), ('dots', 1, 1)], [('island', 5, 9), ('stone', 2, 3)], [('stone', 9, 4), ('island', 1, 9)], [('island', 4, 2), ('stone', 9, 11)]]),
    ('chorus', [[('chorus', 2, 1), ('chorus', 9, 7)], [('chorus', 8, 2), ('stone', 2, 10)], [('chorus', 1, 6), ('chorus', 10, 1)], [('stone', 9, 11), ('chorus', 4, 3)]]),
    ('ravine', [[('crack', 2, 1), ('crack', 5, 7), ('crack', 10, 3)], [('crack', 8, 1), ('crack', 9, 8), ('crack', 2, 5)], [('crack', 4, 2), ('crack', 6, 9), ('crack', 12, 7)], [('crack', 10, 1), ('crack', 3, 4), ('crack', 7, 9)]]),
]

# Filled areas: wash, ink of the outer line, ink of the inner line, ink and shape of what is inside.
AREAS = [
    ('water', (196, 196, 166, 255), '#', '+', '.', 'wave'),
    ('swampwater', (190, 184, 140, 255), '#', '+', '+', 'wave'),
    ('ice', (236, 232, 214, 255), '+', '.', '.', 'crack'),
    ('lava', (214, 150, 96, 255), '#', 'r', 'r', 'wave'),
    ('void', (120, 88, 62, 255), '#', '+', 'o', 'star'),
]


def stamp(image, name, ox, oy):
    for y, row in enumerate(STAMPS[name]):
        for x, c in enumerate(row):
            if c != ' ':
                assert 0 <= x + ox < CELL and 0 <= y + oy < CELL, (name, ox, oy)
                image.putpixel((x + ox, y + oy), INK[c])


def picture(stamps):
    image = Image.new('RGBA', (CELL, CELL))
    for name, x, y in sorted(stamps, key=lambda s: s[2] + len(STAMPS[s[0]])):
        stamp(image, name, x, y)
    return image


# Distance from the shore, for the quarter in the north-west corner.
def shore(shape, x, y):
    if shape == 'horizontal':
        return y
    if shape == 'vertical':
        return x
    if shape == 'outer':
        r = 7.5
        return r - ((r - x) ** 2 + (r - y) ** 2) ** 0.5
    if shape == 'inner':
        return (x * x + y * y) ** 0.5
    return 99


def quarter(area, shape, right, bottom, seed):
    _, wash, outer, inner, mark, kind = area
    image = Image.new('RGBA', (8, 8))
    for y in range(8):
        for x in range(8):
            d = shore(shape, x, y)
            if shape in ('outer', 'inner'):
                d = round(d)
            if d < 1:
                continue
            c = INK[outer] if d == 1 else INK[inner] if d == 3 else wash
            image.putpixel((x, y), c)
    rng = random.Random(seed)
    if shape.startswith('full'):
        x, y = rng.randrange(1, 3), rng.randrange(2, 6)
        marks = {'wave': [(0, 0), (1, -1), (2, -1), (3, 0), (4, 0)], 'crack': [(0, 0), (1, 1), (2, 1), (3, 2)], 'star': [(2, 0)]}[kind]
        if shape == 'full1' or kind == 'star':
            for dx, dy in marks:
                image.putpixel((x + dx, y + dy), INK[mark])
    if right:
        image = image.transpose(Image.FLIP_LEFT_RIGHT)
    if bottom:
        image = image.transpose(Image.FLIP_TOP_BOTTOM)
    return image


sheet = Image.new('RGBA', (SHEET, SHEET))
for i, (_, pictures) in enumerate(LOOKS):
    for j, stamps in enumerate(pictures):
        sheet.paste(picture(stamps), (i % 4 * 64 + j * CELL, i // 4 * CELL))
for i, area in enumerate(AREAS):
    for s, shape in enumerate(('full0', 'full1', 'horizontal', 'vertical', 'outer', 'inner')):
        for corner in range(4):
            sheet.paste(quarter(area, shape, corner & 1, corner >> 1, i * 100 + s * 10 + corner), (i * 48 + s * 8, 128 + corner * 8))
sheet.save(OUT)
print(len(LOOKS), 'looks', ' '.join(l[0] for l in LOOKS))
