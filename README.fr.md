# Play Everythings

Lecteur vidéo Android moderne et polyvalent écrit en **Kotlin** et **Jetpack Compose (Material 3)**, propulsé par **LibVLC**.  
Il prend en charge la lecture de votre médiathèque vidéo locale, les fichiers externes et les flux réseau (**HTTP/HTTPS, HLS, DASH, RTSP, RTMP**), avec gestes tactiles, zoom panoramique et gestion complète des sous-titres locaux et en ligne (**OpenSubtitles**).

---

## Téléchargement (Release)

Les versions compilées prêtes à installer sont disponibles dans l'onglet **Releases** :

- **Version :** `v2.5.0` (`versionCode = 7`)
- **64 bits (appareils récents) :** `Play-Everythings-2.5-ARM64.apk` (`arm64-v8a`)
- **32 bits (appareils anciens / entrée de gamme) :** `Play-Everythings-2.5-ARM32.apk` (`armeabi-v7a`)
- **Compatibilité :** Android 7.0+ (API 24 à 35)

---

## Fonctionnalités

### Médiathèque locale
- Détection automatique des vidéos via `MediaStore` (avec prise en charge de l'accès complet et partiel sous Android 13/14+).
- Affichage par **dossiers** ou en **liste globale** avec miniatures mises en cache mémoire (`LruCache`).
- **Recherche instantanée** par titre ou nom de dossier.
- **Tri dynamique** : ajout récent, nom, durée ou taille.
- Gestion des **favoris** persistants.
- Ouverture directe de vidéos depuis d'autres applications (`ACTION_VIEW`) ou via le sélecteur de fichiers système.

### Streaming réseau
- Lecture de flux vidéo **HTTP / HTTPS**, **HLS (`.m3u8`)**, **DASH (`.mpd`)**, **RTSP** et **RTMP**.
- Mémoire tampon réseau configurable anti-coupure : **Rapide (1 s)**, **Normal (1,5 s)**, **Élevé (3 s)**.
- Historique des **10 derniers liens récents** pour relancer un flux en un clic.

### Lecteur vidéo LibVLC avancé
- **Décodeur matériel (HW) ou logiciel (SW)** commutable à chaud sans perdre la position de lecture.
- **Formats d'image** : *Ajuster*, *Remplir*, *16:9*, *4:3* et *Zoom*.
- **Zoom interactif (1× à 4×)** par pincement à deux doigts avec déplacement panoramique à un doigt et bouton de réinitialisation rapide.
- **Orientation intelligente** : *Selon la vidéo* (détection automatique paysage/portrait via métadonnées et flux VLC), *Paysage*, *Portrait* ou *Selon le téléphone*.
- **Vitesse de lecture** : `0.5×`, `0.75×`, `1.0×`, `1.25×`, `1.5×`, `2.0×`, `3.0×`.
- **Outils de lecture** :
  - **Reprise automatique** de la position pour chaque vidéo (avec option de réinitialisation).
  - **Lecture automatique suivante** dans la liste ou le dossier.
  - **Aller à un instant précis** (`MM:SS` ou `HH:MM:SS`).
  - **Répétition A–B** (boucle entre deux repères).
  - **Minuterie d'arrêt automatique** (`15`, `30`, `45`, `60`, `90 min`).
  - **Verrouillage de l'écran** contre les appuis accidentels.
  - **Informations détaillées sur le média** (durée, résolution, codec vidéo, images/s).

### Gestes tactiles
- **Appui simple** : afficher ou masquer les contrôles.
- **Double-tap (gauche / droite)** : reculer ou avancer rapidement (`5 s`, `10 s`, `15 s` ou `30 s`), ou réinitialiser le zoom actif.
- **Glissement vertical gauche** : réglage de la luminosité de l'écran.
- **Glissement vertical droit** : réglage du volume multimédia.
- **Glissement horizontal** : recherche rapide sur la ligne de temps.
- **Pincement** : zoom de `1×` à `4×`.

### Audio & Sous-titres
- Sélection des **pistes audio** et **sous-titres intégrés** dans un panneau dédié.
- Import de **fichiers de sous-titres locaux** (`.srt`, `.ass`, `.ssa`, `.vtt`, `.sub`) avec mémorisation par vidéo et gestion automatique du cache (max 32 Mo).
- **Recherche et téléchargement en ligne** via l'API **OpenSubtitles v1** :
  - Calcul automatique du *moviehash* (64 Ko début + fin) pour privilégier les correspondances exactes.
  - Filtres de langue : Français, Anglais, Espagnol, Arabe, Allemand, Italien.
  - Configuration directe de votre clé API OpenSubtitles depuis l'interface.
- **Synchronisation audio et sous-titres** par pas de `±0,25 s` (plage de `−10 s` à `+10 s`).

### Personnalisation
- **6 thèmes sombres à accent coloré** : *Cyan*, *Violet Pro*, *Magenta Pulse*, *Émeraude*, *Or Cinéma* et *Rouge Studio*.

---

## Structure du projet

```text
app/src/main/
├── AndroidManifest.xml
├── java/com/playeverythings/app/
│   ├── MainActivity.kt              # Point d'entrée, intents, permissions et navigation racine
│   ├── data/
│   │   ├── Models.kt                # Modèles (MediaItem, MediaFolder, AppSettings, enums)
│   │   ├── MediaRepository.kt       # Chargement MediaStore, URIs externes, regroupement & formatage
│   │   ├── SettingsRepository.kt    # Persistance SharedPreferences & positions de reprise
│   │   └── SubtitleRepository.kt    # Import local, API OpenSubtitles v1, moviehash & cache
│   ├── player/
│   │   └── VideoPlayerScreen.kt     # Lecteur LibVLC, gestes, zoom, pistes, synchro & dialogues
│   └── ui/
│       ├── HomeScreen.kt            # Médiathèque, dossiers, recherche, tri, favoris & onglet Réseau
│       ├── SettingsSheet.kt         # Panneau de paramètres (thèmes, décodeur, gestes, tampon)
│       ├── OnlineSubtitleDialog.kt  # Dialogue de recherche et téléchargement OpenSubtitles
│       └── theme/
│           └── Theme.kt             # Palettes d'accentuation et thème sombre Material 3
└── res/
    ├── drawable/                    # Icône vectorielle adaptative (fond + triangle dégradé)
    ├── mipmap-anydpi-v26/           # Déclarations d'icônes adaptatives
    └── values/                      # Chaînes et thème Android de démarrage
```

---

## Stack technique

| Composant | Version / Technologie |
| --- | --- |
| Langage | Kotlin `2.1.0` |
| Interface | Jetpack Compose (BOM `2025.02.00`), Material 3 |
| Moteur de lecture | LibVLC Android (`org.videolan.android:libvlc-all:3.6.5`) |
| Android Gradle Plugin | `8.7.3` |
| Gradle | `8.11.1` (wrapper inclus) |
| SDK | `compileSdk = 35`, `targetSdk = 35`, `minSdk = 24` |
| JVM Target | Java `17` |
| ABIs cibles | `arm64-v8a` (64 bits), `armeabi-v7a` (32 bits) |

---

## Compilation depuis les sources

### Prérequis
- **JDK 17** ou supérieur (testé avec OpenJDK 21)
- **Android SDK** avec `platforms;android-35` et `build-tools;35.0.0`

### Commandes

```bash
# Cloner le dépôt
git clone https://github.com/Karonxcx/Play-Everythings.git
cd Play-Everythings

# Compiler les APK Debug (ARM64 et ARM32)
./gradlew assembleDebug

# Compiler les APK Release (minifiés avec R8 — génère ARM64 et ARM32)
./gradlew assembleRelease
```

La commande `assembleRelease` génère automatiquement les deux variantes dans `app/build/outputs/apk/release/` :
- `Play-Everythings-2.5-ARM64.apk` (**64 bits** — `arm64-v8a`)
- `Play-Everythings-2.5-ARM32.apk` (**32 bits** — `armeabi-v7a`)

Les variantes Debug correspondantes (`*-debug.apk`) sont générées dans `app/build/outputs/apk/debug/`.

---

## Permissions Android

| Permission | Rôle |
| --- | --- |
| `INTERNET` | Lecture de flux vidéo réseau et recherche de sous-titres OpenSubtitles. |
| `MODIFY_AUDIO_SETTINGS` | Contrôle du volume multimédia par geste dans le lecteur. |
| `READ_MEDIA_VIDEO` | Accès à la médiathèque vidéo sur Android 13+ (API 33+). |
| `READ_MEDIA_VISUAL_USER_SELECTED` | Prise en charge de l'accès partiel aux médias sélectionnés sur Android 14+ (API 34+). |
| `READ_EXTERNAL_STORAGE` *(maxSdkVersion 32)* | Accès aux vidéos locales sur Android 7 à 12. |
