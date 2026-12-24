# Design

Les maquettes vivent dans Claude Design : https://claude.ai/artifact/3RS75MZBi9mgZfzU8kpTYs

## Icône

Variante B7, retenue le 24 décembre 2026 : monogramme MO couleur menthe sur fond sombre, avec un point ambre.

| Fichier | Usage |
| --- | --- |
| `icon/icon.svg` | Icône complète, carré de 108 |
| `icon/play-store-512.png` | Icône de la fiche Google Play, 512 × 512 |
| `icon/adaptive-background.svg` | Couche de fond de l'icône adaptative |
| `icon/adaptive-foreground.svg` | Couche de premier plan : le dessin est réduit aux deux tiers pour tenir dans la zone toujours visible |
| `icon/adaptive-monochrome.svg` | Couche monochrome pour les icônes à thème d'Android 13 et suivants |

Au lot 1, ces SVG deviennent des vector drawables dans `app/src/main/res/`.

## Couleurs

| Rôle | Clair | Sombre |
| --- | --- | --- |
| Fond | `#F4F6F3` | `#0F1716` |
| Surface | `#FFFFFF` | `#18221F` |
| Texte | `#13211E` | `#E6EDEA` |
| Texte secondaire | `#44524F` | `#A9B8B3` |
| Primaire | `#0E6655` | `#7FD4BF` |
| Conteneur primaire | `#D3ECE4` | `#0B4F42` |
| Accent | `#F2B53A` | `#F2B53A` |
| Erreur | `#B3261E` | |

Typographie : IBM Plex Sans et IBM Plex Sans Arabic.
