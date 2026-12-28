# Anime-SYNC · Atelier

Une bibliothèque Android pour découvrir des animés, suivre ses épisodes et organiser sa semaine. Toute la collection locale fonctionne sans compte.

**[Télécharger l’APK 2.1.0](https://github.com/nabox31/Anime-SYNC-Android/releases/download/partage-v2.1.0/Anime-SYNC-Partage-2.1.0.apk)** · [Notes de version](https://github.com/nabox31/Anime-SYNC-Android/releases/tag/partage-v2.1.0) · [Archives](https://github.com/nabox31/Anime-SYNC-Android/releases)

<p>
  <img src="docs/atelier-catalogue.png" alt="Accueil de nuit avec reprise de Frieren et affiches du catalogue" width="31%">
  <img src="docs/atelier-partage.png" alt="Formulaire de partage avec épisode prérempli" width="31%">
  <img src="docs/atelier-bilan.png" alt="Objectif de la semaine et statistiques" width="31%">
</p>

*Captures de la 2.1.0 sur émulateur Android 8 avec une collection de démonstration et les affiches AniList en cache.*

## Installation et transfert

Android 8 ou plus récent. La seule permission déclarée est l’accès à Internet. L’édition Partage utilise le bouton **Partager** de ton navigateur. L’installation ne nécessite aucun service d’accessibilité.

**Garde l’ancienne application pendant le transfert.** Le certificat de signature a changé. La version 2.1.0 est donc installée séparément sous le nom **Anime-SYNC Atelier** et l’identifiant `fr.animesync.atelier`.

1. Dans la 2.0.0, ouvre **Mon espace → Exporter ma collection en JSON**. Enregistre le fichier dans tes documents.
2. Installe l’APK 2.1.0, puis ouvre **Espace → Bilan → Importer une sauvegarde JSON**.
3. Vérifie le nombre de saisons et valide la fusion. Contrôle les favoris, la progression et le carnet avant de retirer une ancienne version.

Le fichier contient tes saisons, ton journal et ton carnet. Il ne contient aucun jeton de connexion. Lors d’une fusion, l’application garde la progression la plus avancée de chaque saison, réunit les favoris et conserve les notes locales en cas de conflit. Elle accepte les exports JSON de version 1 jusqu’à 16 Mo. Le journal conserve les 1 000 derniers épisodes distincts.

## Les quinze nouveautés de la 2.1

| Écran | Fonction | Utilisation |
| --- | --- | --- |
| Découvrir | 01 · Reprendre | Valide le prochain épisode directement depuis la rangée des saisons en cours. |
| Découvrir | 02 · Saisons | Choisis une saison et une année dans les filtres. |
| Découvrir | 03 · Recherche avancée | Combine titre, genre, format, période, diffusion et note minimum. |
| Découvrir | 04 · Historique | Relance une des cinq dernières recherches ou efface la liste. |
| Agenda | 05 · Calendrier personnel | Affiche une journée ou les sept prochains jours, avec uniquement tes séries si tu le souhaites. |
| Collection | 06 · Dossiers | Classe une saison dans un dossier de ton choix, puis filtre par dossier. |
| Collection | 07 · Tri et recherche | Trie par activité, titre, note ou épisodes restants. Cherche aussi par titre alternatif. |
| Collection | 08 · Correction | Modifie le compteur sans créer d’entrée dans le journal. |
| Collection | 09 · Association | Relie une saison saisie à la main à sa fiche AniList pour récupérer sa couverture et suivre sa diffusion. |
| Fiche | 10 · Planification | Consulte le temps restant et les épisodes qui tiennent dans un créneau de 25 minutes à 4 heures. |
| Fiche | 11 · Séries liées | Ouvre les suites, épisodes antérieurs et séries dérivées. |
| Fiche | 12 · Suggestions | Parcours les recommandations AniList et ouvre la bande-annonce YouTube lorsqu’elle existe. |
| Espace | 13 · Bilan | Choisis un objectif hebdomadaire et suis ton activité jour par jour. |
| Espace | 14 · Personnalisation | Passe en mode nuit avec la lune. Dans Réglages, modifie la grille, la langue des titres et la visibilité des synopsis. |
| Espace | 15 · Restauration | Importe et fusionne une sauvegarde, y compris celle de la version 2.0.0. |

Les horaires correspondent aux diffusions AniList dans le fuseau du téléphone. La disponibilité en France ou en VF peut différer. Les estimations de durée utilisent uniquement les données connues. Le bilan se base sur la dernière validation de chaque épisode distinct. Un petit catalogue de départ, les dernières listes enregistrées et les affiches en cache restent disponibles hors connexion.

## Partager depuis le navigateur

- **Voiranime** préremplit le titre et l’épisode quand le lien les indique.
- **Anime-Sama** préremplit la saison. Si elle est déjà suivie, l’application propose le prochain numéro. Vérifie-le avant de valider.
- **AniList et MyAnimeList** ouvrent directement la fiche de l’animé via son identifiant. Une connexion Internet est nécessaire.
- Si le lien est inconnu, sélectionne une saison dans ta collection ou complète les champs manuellement.

## MyAnimeList

La connexion est facultative. Pour reprendre la synchronisation, configure l’adresse de retour `fr.animesync.atelier://oauth/callback` dans ton application OAuth MyAnimeList, puis renseigne son identifiant client public dans **Espace → Réglages** et reconnecte-toi. La liste distante est disponible dans **Collection → MyAnimeList**. Le journal propose l’envoi individuel d’un épisode. Les modifications locales ne sont pas publiées automatiquement.

## Compiler et tester

Utilise le JDK 17 et le SDK Android 35. Depuis la racine du dépôt, lance `./gradlew testDebugUnitTest assembleDebug` ou `gradlew.bat testDebugUnitTest assembleDebug` sous Windows. Les clés de signature ne sont pas incluses. Une compilation locale utilise sa propre signature.

Les éditions **Automatique 0.x** et **Partage 1.x / 2.0** restent disponibles dans les [anciennes versions](https://github.com/nabox31/Anime-SYNC-Android/releases).
