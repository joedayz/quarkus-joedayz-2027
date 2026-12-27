#!/usr/bin/env bash
# Genera el libro en PDF y EPUB. Requiere pandoc y tectonic (brew install pandoc tectonic).
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p dist
capitulos=([0-9][0-9]*.md)
opciones=(--metadata-file=metadata.yaml --top-level-division=chapter --resource-path=. --lua-filter=enlaces.lua --lua-filter=codigo.lua)
pandoc "${opciones[@]}" "${capitulos[@]}" -o dist/quarkus-joedayz-2027.epub
pandoc "${opciones[@]}" --pdf-engine=tectonic "${capitulos[@]}" -o dist/quarkus-joedayz-2027.pdf
ls -lh dist
