"""Draw docs/img/readme/hero.svg: a dark CRT screen, glowing pixel eyes and a big cyan CHIP.

Every letter is a set of rectangles, so the banner has no <text> element and no font
dependency: it looks the same on a machine with no pixel font installed.

Run: python3 docs/img/readme/make-hero.py
"""

W, H = 1200, 400
BLOCK = 20          # one pixel of the wordmark
LETTER_GAP = 24

FONT = {
    "C": ["01110", "10001", "10000", "10000", "10000", "10001", "01110"],
    "H": ["10001", "10001", "10001", "11111", "10001", "10001", "10001"],
    "I": ["11111", "00100", "00100", "00100", "00100", "00100", "11111"],
    "P": ["11110", "10001", "10001", "11110", "10000", "10000", "10000"],
}


def runs(row):
    """Turn a row like '01110' into (start, length) runs of set pixels."""
    out, start = [], None
    for i, ch in enumerate(row + "0"):
        if ch == "1" and start is None:
            start = i
        elif ch == "0" and start is not None:
            out.append((start, i - start))
            start = None
    return out


def word_rects(word, x, y, block, gap):
    """Every pixel run of the wordmark, merged into horizontal rectangles."""
    rects, cursor = [], x
    for letter in word:
        for r, row in enumerate(FONT[letter]):
            for start, length in runs(row):
                rects.append(
                    (cursor + start * block, y + r * block, length * block, block)
                )
        cursor += len(FONT[letter][0]) * block + gap
    return rects


def word_width(word, block, gap):
    letters = len(word)
    return letters * len(FONT[word[0]][0]) * block + (letters - 1) * gap


def eye(cx, cy, anim_begin):
    """One eye: a dark frame, a glowing cyan lens, a pupil with a glint."""
    fw, fh = 128, 96
    fx, fy = cx - fw / 2, cy - fh / 2
    lw, lh = 88, 60
    lx, ly = cx - lw / 2, cy - lh / 2
    return f"""    <g>
      <rect x="{fx}" y="{fy}" width="{fw}" height="{fh}" rx="14" fill="#0a1519" stroke="#245762" stroke-width="2"/>
      <rect x="{lx - 6}" y="{ly - 6}" width="{lw + 12}" height="{lh + 12}" rx="10" fill="#2ee6f2" opacity="0.75" filter="url(#blur)"/>
      <rect x="{lx}" y="{ly}" width="{lw}" height="{lh}" rx="6" fill="#a9fbff"/>
      <rect x="{lx}" y="{ly}" width="{lw}" height="6" fill="#d9feff" opacity="0.8"/>
      <rect x="{cx - 15}" y="{cy - 15}" width="30" height="30" rx="4" fill="#06222a"/>
      <rect x="{cx - 15}" y="{cy - 15}" width="9" height="9" rx="2" fill="#eafeff"/>
      <rect x="{lx}" y="{ly}" width="{lw}" height="0" fill="#0a1519">
        <animate attributeName="height" values="0;0;{lh};0;0" keyTimes="0;0.9;0.925;0.95;1" dur="6.4s" begin="{anim_begin}s" repeatCount="indefinite"/>
      </rect>
      <rect x="{lx}" y="{ly}" width="{lw}" height="3" fill="#06222a" opacity="0.35"/>
    </g>"""


def hero():
    word = "CHIP"
    ww = word_width(word, BLOCK, LETTER_GAP)
    wx = (W - ww) / 2
    wy = 214
    rects = word_rects(word, wx, wy, BLOCK, LETTER_GAP)

    word_path = "".join(
        f'        <rect x="{x}" y="{y}" width="{w}" height="{h}"/>\n'
        for x, y, w, h in rects
    )

    eye_y = 96
    eyes = "\n".join(
        [
            eye(W / 2 - 168, eye_y, "0"),
            eye(W / 2 + 168, eye_y, "0.12"),
        ]
    )

    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}" role="img" aria-label="Chip: glowing pixel eyes and a big cyan CHIP wordmark on a dark CRT-style screen">
  <title>Chip: glowing pixel eyes and a big cyan CHIP wordmark on a dark CRT-style screen</title>
  <desc>No text and no font: every letter and every eye is drawn with shapes.</desc>
  <defs>
    <linearGradient id="bg" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#0a1218"/>
      <stop offset="0.55" stop-color="#060b0f"/>
      <stop offset="1" stop-color="#03060a"/>
    </linearGradient>
    <radialGradient id="halo" cx="50%" cy="30%" r="46%">
      <stop offset="0" stop-color="#2ee6f2" stop-opacity="0.26"/>
      <stop offset="0.5" stop-color="#2ee6f2" stop-opacity="0.07"/>
      <stop offset="1" stop-color="#2ee6f2" stop-opacity="0"/>
    </radialGradient>
    <radialGradient id="vignette" cx="50%" cy="50%" r="72%">
      <stop offset="0.55" stop-color="#000000" stop-opacity="0"/>
      <stop offset="1" stop-color="#000000" stop-opacity="0.55"/>
    </radialGradient>
    <linearGradient id="ink" gradientUnits="userSpaceOnUse" x1="0" y1="{wy}" x2="0" y2="{wy + 7 * BLOCK}">
      <stop offset="0" stop-color="#cdfbff"/>
      <stop offset="0.5" stop-color="#6ceffa"/>
      <stop offset="1" stop-color="#2ee6f2"/>
    </linearGradient>
    <linearGradient id="sweep" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#2ee6f2" stop-opacity="0"/>
      <stop offset="0.5" stop-color="#2ee6f2" stop-opacity="0.08"/>
      <stop offset="1" stop-color="#2ee6f2" stop-opacity="0"/>
    </linearGradient>
    <filter id="blur" x="-80%" y="-80%" width="260%" height="260%">
      <feGaussianBlur stdDeviation="10"/>
    </filter>
    <filter id="blur-big" x="-40%" y="-40%" width="180%" height="180%">
      <feGaussianBlur stdDeviation="16"/>
    </filter>
    <pattern id="dots" width="28" height="28" patternUnits="userSpaceOnUse">
      <rect width="2" height="2" fill="#14343d"/>
    </pattern>
    <pattern id="scan" width="4" height="4" patternUnits="userSpaceOnUse">
      <rect width="4" height="1" fill="#000000" opacity="0.5"/>
    </pattern>
    <clipPath id="frame">
      <rect x="1" y="1" width="{W - 2}" height="{H - 2}" rx="20"/>
    </clipPath>
  </defs>

  <g clip-path="url(#frame)">
    <rect width="{W}" height="{H}" fill="url(#bg)"/>
    <rect width="{W}" height="{H}" fill="url(#dots)" opacity="0.5"/>
    <rect width="{W}" height="{H}" fill="url(#scan)" opacity="0.55"/>
    <rect width="{W}" height="{H}" fill="url(#halo)">
      <animate attributeName="opacity" values="0.8;1;0.8" dur="7s" repeatCount="indefinite"/>
    </rect>

    <!-- CRT corner brackets -->
    <g stroke="#2ee6f2" stroke-width="2" fill="none" opacity="0.3">
      <polyline points="42,56 42,34 64,34"/>
      <polyline points="{W - 42},56 {W - 42},34 {W - 64},34"/>
      <polyline points="42,{H - 56} 42,{H - 34} 64,{H - 34}"/>
      <polyline points="{W - 42},{H - 56} {W - 42},{H - 34} {W - 64},{H - 34}"/>
    </g>

{eyes}

    <!-- a small pixel smile -->
    <g fill="#2ee6f2" opacity="0.75">
      <rect x="{W / 2 - 28}" y="176" width="8" height="8" rx="1"/>
      <rect x="{W / 2 - 20}" y="184" width="8" height="8" rx="1"/>
      <rect x="{W / 2 - 12}" y="188" width="24" height="8" rx="1"/>
      <rect x="{W / 2 + 12}" y="184" width="8" height="8" rx="1"/>
      <rect x="{W / 2 + 20}" y="176" width="8" height="8" rx="1"/>
    </g>

    <!-- the wordmark: rectangles only, so no font is needed -->
    <g fill="#2ee6f2" opacity="0.5" filter="url(#blur-big)">
      <g>
        <animate attributeName="opacity" values="0.35;0.65;0.35" dur="5.5s" repeatCount="indefinite"/>
{word_path}      </g>
    </g>
    <g fill="url(#ink)">
{word_path}    </g>

    <!-- one slow sweep, like an old screen -->
    <rect x="0" y="-60" width="{W}" height="60" fill="url(#sweep)">
      <animate attributeName="y" values="-60;{H}" dur="8s" repeatCount="indefinite"/>
    </rect>

    <rect width="{W}" height="{H}" fill="url(#vignette)"/>
  </g>

  <rect x="1" y="1" width="{W - 2}" height="{H - 2}" rx="20" fill="none" stroke="#1b3d47"/>
</svg>
"""


if __name__ == "__main__":
    import pathlib

    out = pathlib.Path(__file__).with_name("hero.svg")
    out.write_text(hero(), encoding="utf-8", newline="\n")
    print(f"wrote {out} ({out.stat().st_size} bytes)")
