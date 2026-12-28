# HelioLune

Application mobile Android qui prédit, pour une position géographique et une date
données, la **durée d'ensoleillement** et la **durée d'éclairage lunaire** en tenant
compte du relief. Tous les calculs sont effectués **hors ligne, sur l'appareil**,
à partir du **MNT swisstopo (maille 25 m)**.

## Concept

Pour une position et une date :

1. L'application extrait du MNT un **profil d'horizon** : pour chaque azimut, l'angle
   d'élévation maximal du terrain (ligne de visée sur le MNT, avec corrections de
   courbure terrestre et de réfraction atmosphérique).
2. Elle calcule les **éphémérides du soleil** (algorithme NOAA) et **de la lune**
   (algorithmes de Meeus, fraction illuminée incluse) pour chaque pas de temps de la journée.
3. Un astre est visible lorsque son élévation dépasse l'angle d'horizon de son azimut :
   - **ensoleillement** = durée où le soleil est visible ;
   - **éclairage lunaire** = durée où la lune est visible, pondérée par sa fraction illuminée.

Le profil d'horizon est calculé une fois par position puis mis en cache : l'intégration
journalière est ensuite quasi instantanée.

## Périmètre validé

- Cible : Android (Galaxy S25), Kotlin + Jetpack Compose, calculs lourds en C++ (NDK).
- Fonctionne hors ligne : téléchargement des dalles MNT à la demande, carte offline.
- MNT swisstopo 25 m pour la Suisse, repli sur un MNT mondial (Copernicus DEM 30 m) ailleurs.
- Le MNT décrit le terrain nu : arbres et bâtiments ne sont pas pris en compte (choix assumé,
  mentionné dans l'application).
- Exclus : pas de widget.

## Structure du dépôt

```
app/                  Application Android (Kotlin, Jetpack Compose)
proto/                Prototype de validation des algorithmes (Python, phase 1)
```

## Roadmap

1. **Phase 1 — Faisabilité** : prototype des éphémérides et du profil d'horizon,
   validation sur des références astronomiques et des MNT synthétiques. (`proto/`)
2. **Phase 2 — MVP Android** : position + date → durées d'ensoleillement et d'éclairage lunaire.
3. **Phase 3 — Hors ligne** : dalles MNT, carte offline, cache des profils d'horizon.
4. **Phase 4 — Export** : tableau PDF « Année solaire » avec lever et coucher du soleil
   pour chaque jour de l’année de la date sélectionnée.
5. **Phase 5 — Validation** : comparaison MeteoSwiss / PVGIS, tests unitaires des éphémérides.

## Coordonnées et GPS

- Trois formats de saisie au choix : **WGS84** (latitude/longitude), **LV95** et **LV03**
  (E/N suisses, avec ou sans apostrophes : `2'650'750.2` ou `2650750.2`).
- Le bouton **« Ma position (GPS) »** utilise le dernier fix connu ou demande une
  position unique (permissions de localisation demandées à l'exécution).
- Les conversions WGS84 ↔ LV95/LV03 utilisent les formules approchées de swisstopo
  (directe) et une inversion numérique de ces formules (précision < 1 m).

## Données : MNT25 (DHM25) swisstopo

L'application utilise le **MNT25** de swisstopo (maille 25 m, terrain nu) :
[page produit](https://www.swisstopo.admin.ch/fr/modele-altimetrique-mnt25),
jeu « MNT25 - Modèle matriciel ESRI ASCII GRID » (ZIP d'environ 269 Mo).

- Dans l'app : bouton **« Importer le MNT25 (ZIP swisstopo) »**, puis choisir le ZIP.
- L'import extrait une région de 20 × 20 km autour de la position saisie et la stocke
  dans un format binaire compact (quelques Mo) : les calculs suivants sont 100 % hors ligne.
- La grille source est en **LV03** (CH1903) et les altitudes en **LN02** ; la position
  WGS84 est convertie avec les formules approchées de swisstopo (précision ~1 m).
- L'horizon est calculé dans la région importée ; au-delà, le terrain est considéré ouvert.
- Source des données : swisstopo, open data, avec mention de la source.

## Export — Année solaire

Le bouton **« Export »** ouvre le sélecteur de destination Android, puis génère un PDF
intitulé **« Année solaire »** contenant, pour **tous les jours de l’année civile de la
date sélectionnée**, la date, l’heure de lever et l’heure de coucher du soleil.

- La position est celle actuellement sélectionnée : GPS, saisie WGS84, LV95 ou LV03.
- Le calcul utilise le profil d’horizon du **MNT25 importé** ; l’export est désactivé sans
  MNT ou si la position est hors de la région importée.
- Les heures sont en **UTC**, comme dans le reste de l’application, et la mention est
  imprimée dans le tableau. Les événements de la veille ou du lendemain sont suffixés.
- Le PDF A4 est paginé avec en-tête répété, position, source du relief et numéros de page.
- Le fichier proposé est `annee-solaire-<année>.pdf` ; l’utilisateur choisit son emplacement
  via le sélecteur de documents Android, sans permission de stockage supplémentaire.

## Carte hors ligne

L'écran affiche une carte au-dessus des résultats, dans le repère **LV03** comme le
MNT25 : tuiles WMTS `ch.swisstopo.pixelkarte-farbe` (wmts.geo.admin.ch), dessinées par
un moteur cartographique maison (`map/SwissMapMath.kt`, niveaux de zoom extraits du
GetCapabilities). Les tuiles sont mises en cache sur l'appareil : le bouton
**« Hors ligne »** précharge les zooms 18 à 20 (50 à 10 m/px) sur 20 × 20 km autour de
la position ; ensuite la carte reste consultable sans réseau. Gestes : glisser pour
déplacer, pincer pour zoomer.

## Build

Ouvrir le projet dans Android Studio (Ladybug ou plus récent, JDK 17) et lancer la
configuration `app`.

## Tests

Tests unitaires JVM du moteur de calcul (éphémérides, profil d'horizon, intégration
journalière), adossés à des valeurs de référence issues du prototype validé :

```bash
./gradlew testDebugUnitTest
```

L'écran accepte une position (WGS84, LV95 ou LV03, ou GPS) et une date (sélecteur de
date). Le calcul nécessite l'import préalable du MNT25. Les résultats affichés :
ensoleillement, premier/dernier soleil direct, **lever et coucher de lune par rapport
au relief**, durée de lune visible et éclairage lunaire pondéré par la phase. Les heures
d’événements sont de vraies transitions (pas les bornes de la journée) : si l’astre est
déjà levé à minuit ou encore levé à 23:59, l’heure réelle est affichée avec la mention
« veille » ou « lendemain ».
