"""Generate BikeNav's local PNG icons with no network assets or dependencies beyond Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw

OUTPUT = Path(__file__).resolve().parents[1] / "public"
BACKGROUND = "#0b0e10"
ACCENT = "#caf67a"
INK = "#17210c"


def icon(size: int) -> Image.Image:
    image = Image.new("RGB", (size, size), BACKGROUND)
    draw = ImageDraw.Draw(image)
    margin = round(size * 0.08)
    draw.rounded_rectangle(
        (margin, margin, size - margin, size - margin),
        radius=round(size * 0.19),
        fill=ACCENT,
    )
    points = [
        (size * 0.67, size * 0.23),
        (size * 0.31, size * 0.76),
        (size * 0.46, size * 0.55),
        (size * 0.51, size * 0.72),
        (size * 0.56, size * 0.52),
        (size * 0.75, size * 0.47),
    ]
    draw.polygon(points, fill=INK)
    return image


def main() -> None:
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, size in (("icon-192.png", 192), ("icon-512.png", 512), ("apple-touch-icon.png", 180)):
        icon(size).save(OUTPUT / name, format="PNG", optimize=True)


if __name__ == "__main__":
    main()
