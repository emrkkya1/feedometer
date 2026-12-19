#!/usr/bin/env python3
"""Regenerate the README SVG from the bundled Syne font (requires fontTools)."""
from pathlib import Path
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen

root = Path(__file__).resolve().parents[2]
font = TTFont(root / 'app/src/main/res/font/syne_extra_bold.ttf')
glyphs = font.getGlyphSet()
cmap = font.getBestCmap()
scale = 50 / font['head'].unitsPerEm
paths = []
advance = 0
for char in 'feedometer':
    name = cmap[ord(char)]
    pen = SVGPathPen(glyphs)
    glyphs[name].draw(pen)
    paths.append(f'<path transform="translate({advance})" d="{pen.getCommands()}"/>')
    advance += glyphs[name].width
width = round(advance * scale + 128)
svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="104" viewBox="0 0 {width} 104" role="img" aria-labelledby="title desc">
<title id="title">feedometer</title>
<desc id="desc">Ice-cyan feed dial and outlined Syne ExtraBold wordmark on charcoal.</desc>
<rect width="{width}" height="104" rx="20" fill="#1A1C1F"/>
<g transform="translate(10 8) scale(.81)" fill="none" stroke="#68E5F5" stroke-width="7" stroke-linecap="round">
<path d="M29 79 A35 35 0 1 1 79 79 M43 42 H65 M43 54 H56 M54 70 L71 53"/>
<circle cx="54" cy="70" r="5" fill="#68E5F5" stroke="none"/>
</g>
<g transform="translate(110 68) scale({scale} {-scale})" fill="#68E5F5">{''.join(paths)}</g>
</svg>
'''
out = root / 'docs/assets/feedometer-logo.svg'
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(svg)
print(out)
