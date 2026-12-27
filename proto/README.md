# HelioLune — prototype de phase 1 (faisabilité)

Prototype Python qui valide les algorithmes centraux de HelioLune avant leur
portage en Kotlin/C++ (NDK) dans l'application Android :

- position du **soleil** (algorithme NOAA) ;
- position de la **lune** (modèle basse précision de Paul Schlyter, parallaxe
  topocentrique et fraction illuminée) ;
- **profil d'horizon** extrait d'un MNT par lancer de rayons (courbure
  terrestre + réfraction standard, coefficient 0,13) ;
- **intégration journalière** : durée d'ensoleillement et durée d'éclairage
  lunaire (temps de visibilité pondéré par la fraction illuminée, de nuit).

Un astre est visible lorsque son élévation apparente (réfraction de Sæmundsson +
demi-diamètre) dépasse l'angle d'horizon à son azimut.

## Utilisation

```bash
cd proto
pip install -r requirements.txt
python -m pytest -v                      # validation
python -m heliolune.demo --lat 46.52 --lon 8.10 --date 2025-06-21 --dem flat
python -m heliolune.demo --lat 46.52 --lon 8.10 --date 2025-06-21 --dem mountain-east
python -m heliolune.demo --lat 46.52 --lon 8.10 --date 2025-06-21 --ascii-grid dalle.asc
```

Les MNT synthétiques (`flat`, `mountain-east`, `mountain-north`) servent aux
tests ; `--ascii-grid` charge une grille ESRI ASCII (ncols/nrows/xllcorner/
yllcorner/cellsize/NODATA_value). Le repère est un plan local est/nord en mètres.

## Précision mesurée (tests du dépôt)

Comparaison sur plusieurs positions et dates (Suisse, équateur, Sydney, Fairbanks) :

| Grandeur | Référence | Erreur max constatée |
|---|---|---|
| Élévation apparente du soleil | astral | 0,002° |
| Azimut du soleil | astral | < 0,001° |
| Position géocentrique de la lune | PyEphem | 0,036° |
| Élévation/azimut topocentriques de la lune | PyEphem | 0,028° / 0,035° |
| Fraction illuminée de la lune | PyEphem | 0,0003 |
| Durée du jour sur MNT plat | astral (lever/coucher) | 2,9 min |

Résultats de démonstration (46,52 N / 8,10 E) :

- MNT plat, 21 juin 2025 : ensoleillement **15 h 52** (référence astral 15 h 49).
- Montagne gaussienne de 2000 m à 5 km à l'est, même jour : ensoleillement
  **13 h 42**, premier soleil direct retardé de 03:34 à 05:46 UTC.
- Nuit de pleine lune (13 janvier 2025), MNT plat : éclairage lunaire pondéré
  **15 h 03** ; autour de la nouvelle lune (29 janvier), quasi nul.

## Limites assumées du prototype

- Intégration sur la journée **UTC** (00:00–24:00) ; l'application utilisera le
  jour local.
- Repère plan local approximatif ; l'application utilisera une projection
  métrique (LV95 en Suisse).
- Pas encore de lecture des dalles swisstopo (GeoTIFF) : l'ingestion des
  dalles réelles est traitée en phase 3.
- Réfraction atmosphérique standard, sans variations météorologiques.

## Prochaines étapes

1. Porter les modules en Kotlin, avec le lancer de rayons du MNT en C++ (NDK).
2. Brancher les dalles MNT swisstopo 25 m réelles et comparer sur des sites
   documentés (phase 3 puis validation MeteoSwiss/PVGIS en phase 5).
