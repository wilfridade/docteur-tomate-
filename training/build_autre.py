"""Construit la classe « Autre » : tout ce qui n'est pas une feuille de tomate.

Usage : python training/build_autre.py DEST  SOURCE:NB_PAR_DOSSIER [SOURCE:NB ...]
Chaque SOURCE est un dossier qui contient des sous-dossiers d'images (une catégorie par sous-dossier) ;
on prend au hasard NB images dans chaque sous-dossier.
"""
import os
import random
import shutil
import sys

EXT = (".jpg", ".jpeg", ".png", ".JPG", ".JPEG", ".PNG")


def main():
    dest = sys.argv[1]
    os.makedirs(dest, exist_ok=True)
    rng = random.Random(7)
    total = 0
    for arg in sys.argv[2:]:
        src, nb = arg.rsplit(":", 1)
        nb = int(nb)
        if not os.path.isdir(src):
            print(f"absent : {src}")
            continue
        for sub in sorted(os.listdir(src)):
            d = os.path.join(src, sub)
            if not os.path.isdir(d):
                continue
            files = sorted(f for f in os.listdir(d) if f.endswith(EXT))
            rng.shuffle(files)
            for i, f in enumerate(files[:nb]):
                safe = "".join(c if c.isalnum() else "_" for c in sub)
                shutil.copy(os.path.join(d, f), os.path.join(dest, f"{safe}_{i}{os.path.splitext(f)[1]}"))
                total += 1
            print(f"{src}/{sub}: {min(nb, len(files))}")
    print(f"Total « Autre » : {total} images")


if __name__ == "__main__":
    main()
