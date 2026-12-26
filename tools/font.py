"""Cuts Inter down to the letters the screen needs. It needs fonttools and brotli.

font.py <Inter, Latin, variable weight>.woff2 assets/inter.ttf

Google Fonts and Fontsource serve that file. The one used here says "Version 4.001;git-66647c0bb".
"""

import sys
from fontTools import subset

options = subset.Options(layout_features=["kern", "mark", "ccmp"])
font = subset.load_font(sys.argv[1], options)
cut = subset.Subsetter(options)
cut.populate(
    unicodes=[*range(0x20, 0x7F), *range(0xA0, 0x100), 0x2013, 0x2014, 0x2019, 0x2026]
)
cut.subset(font)
font.flavor = None
font.save(sys.argv[2])
