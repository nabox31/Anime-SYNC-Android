# Anime-SYNC pour Android

[Télécharger le prototype Android 0.3.0](./Anime-SYNC-Android-0.3.0.apk) · [Code source de la version 0.3.0](./Anime-SYNC-Android-0.3.0-sources.zip)

## Interface Android

Accueil affiche le dernier épisode détecté et les états de la détection et du compte. Journal conserve les 30 derniers épisodes distincts sur cet appareil. Compte permet de gérer la connexion MyAnimeList.

![Accueil Android](./Anime-SYNC-Accueil.png)

## Essayer la détection sans compte

Installez l’APK sur Android 8 ou plus récent. Ouvrez Anime-SYNC et activez son service dans les réglages d’accessibilité. Ouvrez ensuite [Firefly Wedding sur Anime-Sama](https://anime-sama.tv/catalogue/firefly-wedding/saison1/vostfr/) dans votre navigateur et affichez le sélecteur. La bulle doit suivre le numéro sélectionné. Un appui long la masque.

Sur Anime-Sama, la détection utilise l’adresse affichée et le sélecteur d’épisode visible. Sur Voiranime, elle reconnaît les liens d’épisodes entiers dont le chemin contient le nom de la série et le numéro. Une adresse abrégée, le plein écran ou une interface inaccessible peuvent empêcher la détection.

## Envoyer la progression à MyAnimeList

Connectez votre compte depuis l’application avec un identifiant client public MyAnimeList autorisant `fr.animesync.mobile://oauth/callback`. Touchez ensuite **Marquer comme vu**. L’application relit l’épisode avant l’envoi et ignore les correspondances ambiguës. La bulle indique l’épisode sélectionné. Elle ne mesure pas le temps visionné.

## Vérification de la version

Sept tests automatisés couvrent le changement d’épisode, l’adresse abrégée, les sélections ambiguës, les domaines trompeurs, les liens Voiranime et les demi-épisodes. L’APK a été installé sur un émulateur Android 16. Le fonctionnement pendant une lecture réelle et l’envoi à un compte MyAnimeList restent à valider sur téléphone.

## Compiler

Avec JDK 17 et le SDK Android 35, exécutez `./gradlew testDebugUnitTest assembleDebug` (Windows : `gradlew.bat testDebugUnitTest assembleDebug`). L’APK se trouve dans `build/outputs/apk/debug/`.


