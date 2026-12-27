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
- Exclus : pas de widget, pas d'export PDF.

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
4. **Phase 4 — Confort** : courbes heure par heure, mode « meilleure fenêtre de lumière ».
5. **Phase 5 — Validation** : comparaison MeteoSwiss / PVGIS, tests unitaires des éphémérides.

## Build

Ouvrir le projet dans Android Studio (Ladybug ou plus récent, JDK 17) et lancer la
configuration `app`.

## Tests

Tests unitaires JVM du moteur de calcul (éphémérides, profil d'horizon, intégration
journalière), adossés à des valeurs de référence issues du prototype validé :

```bash
./gradlew testDebugUnitTest
```

L'écran MVP accepte une latitude/longitude et une date (sélecteur de date), et calcule
les durées sur des terrains de démonstration (plat, montagne à l'est/nord) en attendant
les dalles MNT réelles de la phase 3.
