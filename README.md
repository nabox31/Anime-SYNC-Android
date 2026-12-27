# Anime-SYNC pour Android

| Édition | Utilisation | Installation |
| --- | --- | --- |
| **Partage 1.2.0** | Découverte AniList, agenda, carnet, collection et suivi MyAnimeList. | [Télécharger l’APK Partage](./Anime-SYNC-Partage-1.2.0.apk?raw=true) · [Guide et sources](./Anime-SYNC-Partage-1.2.0-sources.zip) |
| **Automatique 0.3.0** | Une bulle reconnaît l’épisode via le service d’accessibilité. | [Télécharger l’APK automatique](./Anime-SYNC-Android-0.3.0.apk?raw=true) · [Sources](./Anime-SYNC-Android-0.3.0-sources.zip) |

Les deux éditions peuvent être installées ensemble. Chacune possède son propre journal.

## Édition Partage

Installe la 1.2.0 par-dessus la 1.0.0 ou la 1.1.0 pour retrouver ton journal et ton compte. Dans ton navigateur, **Partager → Anime-SYNC Partage** ouvre la fiche à confirmer. Depuis l’accueil, **Collection** permet de rechercher une série, gérer les favoris et suivre la progression par saison. Le sélecteur du catalogue donne accès à ta liste MyAnimeList après connexion.

### Découvrir et organiser

Explore les tendances, le classement, les genres ou une recherche par titre. Touche une affiche pour lire le synopsis, noter l’animé ou l’ajouter à ta liste à voir. L’agenda permet de préparer un événement dans ton calendrier. **Mon espace** regroupe le journal, le compte, les statistiques et l’export JSON. La découverte utilise l’API publique AniList. La consultation de ta liste MyAnimeList demande une connexion au compte.

# Édition automatique 0.3.0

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


