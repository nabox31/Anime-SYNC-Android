# Anime-SYNC · Atelier

Une bibliothèque Android pour découvrir des animés, regarder et suivre ses épisodes et organiser sa semaine. Toute la collection locale fonctionne sans compte.

**[Télécharger l’APK 2.2.1](https://github.com/nabox31/Anime-SYNC-Android/releases/download/partage-v2.2.1/Anime-SYNC-Partage-2.2.1.apk)** · [Notes de version](https://github.com/nabox31/Anime-SYNC-Android/releases/tag/partage-v2.2.1) · [Archives](https://github.com/nabox31/Anime-SYNC-Android/releases)

<p>
  <img src="docs/atelier-catalogue.png" alt="Accueil de nuit avec reprise de Frieren et affiches du catalogue" width="31%">
  <img src="docs/atelier-partage-22.png" alt="Ouverture d’une page de saison dans le menu Partager" width="31%">
  <img src="docs/atelier-lecteurs-221.png" alt="Choix entre sept lecteurs pour le premier épisode de Firefly Wedding en VOSTFR" width="31%">
</p>

*Captures sur émulateur Android 8 avec une collection de démonstration. Accueil en 2.1.0, partage en 2.2.0 et lecteurs en 2.2.1 avec une copie de la page d’épisode de Firefly Wedding.*

## Détection automatique sur Voiranime

1. Depuis une page d’épisode de `voiranime.rip`, touche **Partager → Anime-SYNC Atelier**. Le lecteur s’ouvre directement avec le titre, la saison, le numéro et la langue. Pour corriger le titre ou choisir une autre saison, reviens au formulaire avec la flèche de retour.
2. Choisis l’un des lecteurs détectés. Chaque ligne affiche son numéro, son nom et son hébergeur. Deux lecteurs peuvent utiliser la même adresse avec des modes de lecture différents.
3. Le site peut demander un appui sur **Lecture**. Si un lecteur ne fonctionne pas, reviens à la liste et choisis-en un autre. **Actualiser** relit la page. Les lecteurs désactivés ou marqués comme restreints sont ignorés.
4. Si la page propose une autre langue, utilise **Passer en VF** ou **Passer en VOSTFR**. **Suiv.** et **Préc.** utilisent les liens du menu de la saison. Le changement d’épisode relance la détection.

Le partage de ce type de lien déclenche une requête vers la page d’épisode. L’application n’ouvre pas tous les hébergeurs en arrière-plan. Un lecteur intégré s’ouvre sur le site au moment de la sélection. Un lien vidéo direct reconnu peut se lire dans le lecteur natif. La disponibilité des vidéos dépend du site.

## Autres modes de lecture

**Depuis le navigateur**, partage une page d’épisode vers **Anime-SYNC Atelier**. Vérifie le titre et le numéro, puis touche **Regarder**. Depuis une fiche du catalogue ou une saison de la collection, touche **Regarder l’épisode**. La lecture libre est aussi accessible via **+ → Lire un lien ou une vidéo**.

- **Anime-Sama** · Partage une page de saison et indique le numéro. Touche le bouton de la saison pour afficher le lecteur du site. Tu peux choisir un lecteur, tenter la VF ou la VOSTFR et épingler la page pour les autres épisodes de cette saison. Vérifie la langue et le numéro affichés sur le site.
- **Voiranime** · Partage la page de l’épisode. Si le lien contient un numéro reconnu, Atelier le préremplit. Les lecteurs intégrés que la page expose apparaissent dans la liste. Selon le domaine, la page peut être inaccessible.
- **Plusieurs sources** · Colle jusqu’à 12 liens HTTPS à la fois, un par ligne. Touche **Rechercher les vidéos**, puis **Lire** pour un flux direct ou **Analyser** pour un lecteur intégré. Dans la page interactive, **Extraire** propose les vidéos et lecteurs visibles. **Ajouter cette page** la renvoie vers l’analyse.
- **Lecteur natif** · MP4, WebM, MKV, HLS et DASH selon les codecs de l’appareil. Les commandes du lecteur donnent accès au plein écran, à la vitesse et aux pistes disponibles. **Fichier** ouvre le sélecteur vidéo Android. La position de lecture est conservée localement par saison et épisode lorsque le titre et le numéro sont renseignés. Changer de source reprend à cette position. **Depuis le début** la réinitialise.
- **Plateformes** · Les liens d’AniList distinguent l’épisode exact de la fiche de la série. L’offre varie selon le pays et l’abonnement.

L’ouverture d’une vidéo ne modifie pas le journal. Utilise **Marquer comme vu** et confirme. Les lecteurs web gèrent eux-mêmes leur position et leurs pistes. Certains sites nécessitent leur propre lecteur, un compte ou une licence. Les liens temporaires peuvent expirer. Dans ce cas, rouvre la page d’origine ou utilise **Site ↗**. L’application ne fournit aucun flux et ne contourne aucune protection. Utilise des sources auxquelles tu as accès.

Les liens collés sont traités à la demande. L’analyse statique lit les balises vidéo, les métadonnées et les listes publiques, sans exécuter les scripts. Les pages interactives d’Anime-Sama et de Voiranime utilisent Android WebView avec JavaScript et peuvent charger les services tiers du site. La position et les pages de saison épinglées restent dans l’application, hors des sauvegardes JSON. Les liens vidéo extraits ne sont pas enregistrés dans la collection.

## Installation et transfert

Android 8 ou plus récent. L’application utilise Internet et l’état de la connexion réseau. Aucun accès général aux fichiers ni service d’accessibilité n’est requis.

**Depuis Atelier 2.1.0 ou 2.2.0**, installe la 2.2.1 par-dessus la version existante. Ces versions ont le même identifiant et la même signature.

**Depuis la 2.0.0**, garde l’ancienne application pendant le transfert. La signature ayant changé avec la 2.1.0, les versions Atelier utilisent une installation séparée sous l’identifiant `fr.animesync.atelier`.

1. Dans la 2.0.0, ouvre **Mon espace → Exporter ma collection en JSON**. Enregistre le fichier dans tes documents.
2. Installe l’APK 2.2.1, puis ouvre **Espace → Bilan → Importer une sauvegarde JSON**.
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

- **Voiranime** ouvre directement la sélection des lecteurs pour les liens reconnus de `voiranime.rip`. Sur les anciens domaines, le titre et le numéro sont préremplis quand le lien les indique.
- **Anime-Sama** préremplit la saison. Si elle est déjà suivie, l’application propose le prochain numéro. Vérifie-le avant de valider.
- **AniList et MyAnimeList** ouvrent directement la fiche de l’animé via son identifiant. Une connexion Internet est nécessaire.
- Si le lien est inconnu, sélectionne une saison dans ta collection ou complète les champs manuellement.

## MyAnimeList

La connexion est facultative. Pour reprendre la synchronisation, configure l’adresse de retour `fr.animesync.atelier://oauth/callback` dans ton application OAuth MyAnimeList, puis renseigne son identifiant client public dans **Espace → Réglages** et reconnecte-toi. La liste distante est disponible dans **Collection → MyAnimeList**. Le journal propose l’envoi individuel d’un épisode. Les modifications locales ne sont pas publiées automatiquement.

## Compiler et tester

Utilise le JDK 17 et le SDK Android 35. Depuis la racine du dépôt, lance `./gradlew testDebugUnitTest assembleDebug` ou `gradlew.bat testDebugUnitTest assembleDebug` sous Windows. Les clés de signature ne sont pas incluses. Une compilation locale utilise sa propre signature.

Les éditions **Automatique 0.x** et **Partage 1.x / 2.0** restent disponibles dans les [anciennes versions](https://github.com/nabox31/Anime-SYNC-Android/releases).
