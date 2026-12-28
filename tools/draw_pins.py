"""Draws the icons for marked places. Run from the project folder; needs Pillow. The order is saved in worlds: only add at the end."""
from PIL import Image

INK = {'#': (74, 40, 24, 255), '+': (150, 104, 66, 255), 'o': (226, 205, 160, 255), 'w': (248, 240, 218, 255), 'r': (178, 50, 36, 255),
       'd': (112, 28, 24, 255), 'y': (232, 178, 60, 255), 'b': (86, 150, 178, 255), 'c': (170, 216, 224, 255), 'p': (132, 72, 160, 255), 's': (140, 140, 140, 255)}
OUT = 'src/main/resources/assets/boundless_atlas/textures/gui/pins.png'

# The outline is added around these.
ICONS = {
    'house': ["     rr     ", "    rrrr    ", "   rrrrrr   ", "  rrrrrrrr  ", " rrrrrrrrrr ", "dddddddddddd", " oooooooooo ", " oobboo##oo ", " oobboo##oo ", " ++++++##++ "],
    'bed': ["ww          ", "wwwwrrrrrrrr", "wwwwrrrrrrrr", "wwwwrrrrrrrr", "ddddddddddddd"[:12], "++++++++++++", "++        ++"],
    'anchor': ["    ww    ", "   w  w   ", "    ww    ", "  wwwwww  ", "    ss    ", "    ss    ", "s   ss   s", "ss  ss  ss", " ss ss ss ", "  ssssss  ", "    ss    "],
    'camera': ["   ++++     ", "++++++++++yy", "oooowwwwoooo", "ooowbbbbwooo", "ooowbcbbwooo", "ooowbbbbwooo", "oooowwwwoooo", "++++++++++++"],
    'star': ["     yy     ", "     yy     ", "    ywyy    ", "yyyywyyyyyyy", " yywyyyyyyy ", "  yyyyyyyy  ", "  yyyyyyyy  ", " yyyy  yyyy ", " yy      yy "],
    'gem': ["  wcccccb  ", " wccccccbb ", "wccbbbbbbbb", " cccbbbbbb ", "  ccbbbbb  ", "   cbbbb   ", "    bbb    ", "     b     "],
    'pickaxe': ["   sssss   ", "  sssssssw ", "       +sss", "      ++ ss", "     ++  ss", "    ++   ss", "   ++    s ", "  ++       ", " ++        ", "++         "],
    'sword': ["         ww", "        wws", "       wws ", "      wws  ", "     wws   ", " y  wws    ", " yywws     ", "  yys      ", "  +yy      ", " ++ yy     ", "++         "],
    'skull': ["  wwwwww  ", " wwwwwwww ", "wwwwwwwwww", "w##wwww##w", "w##wwww##w", "wwww##wwww", " wwwwwwww ", "  w#ww#w  ", "  w#ww#w  "],
    'tower': ["oo oooo oo", "oo oooo oo", "oooooooooo", " o++oooo+ ", " oooo##oo ", " oooo##oo ", " o++oooo+ ", " oooooooo ", " oo+##+oo ", " ooo##ooo ", " ooo##ooo "],
    'portal': ["########", "########", "##pppp##", "##pwpp##", "##pppp##", "##ppwp##", "##pppp##", "##pwpp##", "##pppp##", "########", "########"],
    'tomb': ["  ssssss  ", " ssssssss ", " ss####ss ", " ssssssss ", " ss####ss ", " ssssssss ", " sss##sss ", " ssssssss ", " ssssssss ", "++++++++++"],
    'scroll': [" ooooooooo ", "wwwwwwwww++", "ww#####ww++", "wwwwwwwww  ", "ww#####ww  ", "wwwwwwwww  ", "ww###wwww  ", "wwwwwwwww  ", "  ooooooooo", "  +++++++++"],
    'heart': [" rrr   rrr ", "rwwrr rrrrr", "rwrrrrrrrrr", "rrrrrrrrrrr", " rrrrrrrrr ", "  rrrrrrr  ", "   rrrrr   ", "    rrr    ", "     r     "],
}

sheet = Image.new('RGBA', (256, 16))
# Not for choosing, so it sits at the far end of the sheet, out of the way of new icons.
LAST = {'waystone': ["   ssss   ", "  ssssss  ", " ssccccss ", " sscwwcss ", " sscwwcss ", " ssccccss ", "  ssssss  ", "  ssssss  ", "  ssssss  ", " ssssssss ", "ssssssssss", "++++++++++"]}
for i, (name, rows) in [*enumerate(ICONS.items()), (15, *LAST.items())]:
    w, h = max(map(len, rows)), len(rows)
    assert w <= 14 and h <= 14, name
    ox, oy = (16 - w) // 2, (16 - h) // 2
    filled = {(x + ox, y + oy): INK[c] for y, row in enumerate(rows) for x, c in enumerate(row) if c != ' '}
    for (x, y) in filled:
        for at in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
            if at not in filled:
                sheet.putpixel((i * 16 + at[0], at[1]), INK['#'])
    for (x, y), colour in filled.items():
        sheet.putpixel((i * 16 + x, y), colour)
sheet.save(OUT)
