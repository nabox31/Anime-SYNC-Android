# Anime-SYNC pour Android

Prototype de suivi MyAnimeList sur les pages de saison d’Anime-Sama. Lorsque le navigateur affiche une adresse reconnue et un numéro d’épisode lisible, une bulle propose de marquer cet épisode comme vu. La progression est envoyée après un appui.

## Essayer

1. Installer l’APK de test sur Android 8 ou plus récent.
2. Connecter un compte MyAnimeList avec un client OAuth public autorisant `fr.animesync.mobile://oauth/callback`.
3. Dans Anime-SYNC, ouvrir les réglages d’accessibilité et activer le service après avoir lu sa description.
4. Dans votre navigateur, ouvrir [Firefly Wedding, saison 1](https://anime-sama.tv/catalogue/firefly-wedding/saison1/vostfr/) et afficher le sélecteur. Changer d’épisode et vérifier le numéro indiqué avant de toucher la bulle.

Le service examine localement l’interface accessible du navigateur. Les adresses de navigation ne sont pas enregistrées. La détection nécessite une barre d’adresse reconnue et un sélecteur visible. En plein écran, la bulle peut disparaître. Elle indique l’épisode sélectionné, pas le pourcentage visionné.

## Vérification

Sur la page réelle, Chromium en émulation mobile expose un bouton « Episode 1 » puis « Episode 2 » lorsque la sélection change. L’adresse et le titre de la page restent identiques. La compatibilité de chaque navigateur Android, du plein écran et la connexion avec un compte MyAnimeList réel restent à vérifier.

## Compiler

Avec JDK 17 et le SDK Android 35, lancer `./gradlew assembleDebug` (Windows : `gradlew.bat assembleDebug`). L’APK se trouve dans `build/outputs/apk/debug/`.

