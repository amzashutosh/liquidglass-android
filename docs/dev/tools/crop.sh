#!/bin/zsh
# crop.sh in out x y w h [scale]
in=$1; out=$2; x=$3; y=$4; w=$5; h=$6
sips -s format png --cropToHeightWidth $h $w --cropOffset $y $x "$in" --out "$out" >/dev/null 2>&1
if [ -n "$7" ]; then sips -Z $7 "$out" >/dev/null 2>&1; fi
echo "$out"
