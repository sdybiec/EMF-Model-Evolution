#!/usr/bin/env bash
# Generate PNG fallbacks for the Cambium plug-in icons + wizard banners.
#
# The plug-in ships SVG icons (rendered natively by recent Eclipse). If you target an older Eclipse
# that lacks SVG image support, run this first — it writes a PNG next to each SVG — then point the
# plugin.xml icon= attributes (and EModelImages) at the .png files.
#
# Uses whichever rasteriser is on PATH: rsvg-convert, inkscape, ImageMagick (magick/convert), or
# Python cairosvg. Idempotent; safe to run in CI before the Tycho p2 build.
#
# Usage:  releng/rasterize-icons.sh            # from the repo root
set -euo pipefail

ICONS_DIR="com.humanfactor.emf.emodel.ui/src/main/resources/icons"
[ -d "$ICONS_DIR" ] || { echo "run from the repo root (missing $ICONS_DIR)"; exit 2; }

render() {   # render <src.svg> <out.png> <px>
  local src="$1" out="$2" px="$3"
  if   command -v rsvg-convert >/dev/null 2>&1; then rsvg-convert -w "$px" -h "$px" "$src" -o "$out"
  elif command -v inkscape     >/dev/null 2>&1; then inkscape "$src" --export-type=png --export-filename="$out" -w "$px" -h "$px" >/dev/null 2>&1
  elif command -v magick       >/dev/null 2>&1; then magick -background none -density 300 "$src" -resize "${px}x${px}" "$out"
  elif command -v convert      >/dev/null 2>&1; then convert -background none -density 300 "$src" -resize "${px}x${px}" "$out"
  elif command -v python3       >/dev/null 2>&1 && python3 -c "import cairosvg" 2>/dev/null; then
       python3 -c "import cairosvg,sys; cairosvg.svg2png(url=sys.argv[1], write_to=sys.argv[2], output_width=int(sys.argv[3]), output_height=int(sys.argv[3]))" "$src" "$out" "$px"
  else echo "no rasteriser found (install one of: rsvg-convert, inkscape, imagemagick, python-cairosvg)"; exit 3
  fi
  echo "  $out (${px}px)"
}

echo "Rasterising plug-in icons -> PNG:"
# Toolbar/list icons at the sizes Eclipse asks for.
for px in 16 32 64; do
  render "$ICONS_DIR/cambium16.svg"       "$ICONS_DIR/cambium16-${px}.png"       "$px"
  render "$ICONS_DIR/cambium.svg"         "$ICONS_DIR/cambium-${px}.png"         "$px"
  render "$ICONS_DIR/cambium-lineage.svg" "$ICONS_DIR/cambium-lineage-${px}.png" "$px"
done

echo "Rasterising wizard banners -> PNG:"
for svg in "$ICONS_DIR"/wizards/*.svg; do
  render "$svg" "${svg%.svg}.png" 144
done

echo "Done. To use the PNGs, repoint the icon= attributes in plugin.xml and the file names in"
echo "EModelImages to the generated .png files (e.g. icons/cambium16-16.png)."
