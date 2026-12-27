# Anime-SYNC · Android

Une bibliothèque d’animés pour découvrir les tendances, préparer ses prochaines diffusions et garder la trace de chaque épisode.

**[Télécharger Anime-SYNC Partage 2.0.0](https://github.com/nabox31/Anime-SYNC-Android/releases/download/partage-v2.0.0/Anime-SYNC-Partage-2.0.0.apk)** · [Notes de version](https://github.com/nabox31/Anime-SYNC-Android/releases/tag/partage-v2.0.0) · [Toutes les versions](https://github.com/nabox31/Anime-SYNC-Android/releases)

La 2.0.0 inaugure une interface inspirée des estampes japonaises. Le catalogue, les fiches, la saisie des épisodes, le journal et le compte partagent désormais une palette de papier ivoire, d’encre et de vermillon. Une illustration originale accompagne la navigation.

<img src="docs/accueil.png" alt="Accueil de la version 2.0.0 sur Android" width="270">

## Installation

Android 8 ou plus récent. La version Partage utilise le menu **Partager** de ton navigateur et demande uniquement l’accès Internet. Pour une première installation, ouvre l’APK de la release.

**Si la 1.2.0 est déjà installée**, conserve-la pour garder tes données. Le certificat du build 2.0.0 diffère de celui de l’APK 1.2.0 publié et Android refuse sa mise à jour directe. Une mise à jour sur place nécessitera un build signé avec la clé d’origine.

## Archives

Chaque release contient son APK, ses sources et la liste des nouveautés. Les versions **Automatique 0.x** utilisent une bulle d’accessibilité. Les versions **Partage 1.x et 2.x** utilisent le partage explicite depuis le navigateur.

## Compiler

Avec JDK 17 et le SDK Android 35, lancer `./gradlew testDebugUnitTest assembleDebug` (Windows : `gradlew.bat testDebugUnitTest assembleDebug`).
