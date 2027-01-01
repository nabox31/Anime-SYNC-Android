# Anime-SYNC

Une bibliothèque Android pour découvrir des animés, regarder et suivre ses épisodes et organiser sa semaine. Toute la collection locale fonctionne sans compte.

**[Télécharger Anime-SYNC 4.1.2 pour Android](https://github.com/nabox31/Anime-SYNC-Android/releases/download/partage-v4.1.2/Anime-SYNC-Partage-4.1.2.apk)** · [Notes de version et sources](https://github.com/nabox31/Anime-SYNC-Android/releases/tag/partage-v4.1.2) · [Archives](https://github.com/nabox31/Anime-SYNC-Android/releases)

En 4.1.2, touche **Regarder avec FRAnime** sur une fiche ou **FRAnime** dans le catalogue. Le site et ses lecteurs s’ouvrent dans l’application. Pour *A Silent Voice*, la fiche du film s’ouvre directement. Pour les autres titres, choisis le résultat, la langue et le lecteur sur FRAnime. La disponibilité dépend du site et de ses hébergeurs.

En 4.1.1, le catalogue retrouve aussi les films sous leurs titres alternatifs. Cherche **A Silent Voice**, **Silent Voice** ou **Koe no Katachi** pour ouvrir sa fiche. Les fiches AniList restent consultables quand Voiranime ne renvoie aucun résultat, selon les données disponibles en ligne ou sur le téléphone. Depuis la 4.1.0, l’APK met directement Anime-SYNC à jour.

La 4.1.0 réunit animés et manhwas dans le même catalogue et ajoute quatre décors illustrés. Elle s’affiche sous le nom **Anime-SYNC**.

- **Depuis Anime-SYNC Aperçu Catalogue**, ouvre l’APK 4.1.0 sur ton téléphone. Android met l’aperçu à jour et conserve ses données.
- **Depuis Anime-SYNC 4.0.0, les bêtas Lectures ou Atelier**, télécharge l’APK depuis cette page. La 4.1 s’installe à côté de l’ancienne édition. Pour transférer ta collection, ouvre **Espace → Bilan → Exporter ma collection en JSON** dans l’ancienne application, puis **Importer une sauvegarde JSON** dans la nouvelle. L’export comprend la collection, le journal et le carnet. Les comptes sont à reconnecter et la progression du lecteur de manhwas reste dans l’ancienne édition.
- **Première installation**, ouvre l’APK puis confirme l’installation dans Android.

<p>
  <img src="docs/atelier-accueil-300.png" alt="Accueil, titre à la une et tendances" width="24%">
  <img src="docs/atelier-fiche-300.png" alt="Fiche avec lecture directe, infos et carnet" width="24%">
  <img src="docs/atelier-episodes-300.png" alt="Choix de la langue et de l’épisode dans la saison" width="24%">
  <img src="docs/atelier-liste-300.png" alt="Ma liste en thème clair avec les favoris et les progressions" width="24%">
</p>

*Atelier 3.0.0 sur émulateur Android 8. Le dernier écran montre une collection de démonstration en thème clair. Les images du catalogue sont mises en cache. La fiche des épisodes utilise une page de test enregistrée. Les titres, les langues et les épisodes disponibles évoluent.*

## Catalogue de la 4.1

Depuis **Accueil** ou **Catalogue**, une recherche par titre retrouve les animés et les manhwas. Les filtres **Tout**, **Animés** et **Manhwas** sont disponibles dans **Catalogue**. Une affiche de manhwa ouvre sa fiche de chapitres. Sur une fiche d’animé, **Lire le manhwa** apparaît lorsqu’un seul titre du catalogue correspond exactement à un de ses noms. Les favoris de lecture, les reprises et les light novels sont accessibles depuis le filtre **Manhwas**.

Dans **Espace → Réglages → Thème**, chaque aperçu montre l’illustration utilisée dans le catalogue et les lectures. Atelier représente une table de dessin, Sakura un pont sous les cerisiers, Océan une vague gravée et Ambre un observatoire.

## Bien démarrer

| Onglet | Actions |
| --- | --- |
| **Accueil** | Reprends une vidéo, ouvre la suite d’une série ou fais glisser la sélection à la une. Saisis un titre dans la barre de recherche pour ouvrir sa fiche et **+** pour ajouter un épisode. |
| **Catalogue** | Parcours les animés et les manhwas. Choisis la saison, la langue et le numéro de l’épisode. |
| **Agenda** | Consulte les prochaines diffusions sur sept jours ou choisis un jour. **Ma liste** limite le calendrier aux séries associées à une fiche. |
| **Ma liste** | Retrouve tes saisons, combine les filtres et prépare une séance avec **Ce soir**. |
| **Espace** | Suis ton objectif hebdomadaire, consulte le journal, ouvre les réglages ou change de thème avec le soleil ou la lune. |

### Trouver un animé

Dans **Accueil**, écris directement dans **Rechercher un animé…**. Dès la deuxième lettre, Atelier cherche pendant la saisie. Pour un titre d’un seul caractère, valide avec la loupe du clavier. Touche un résultat pour ouvrir sa fiche. Le format, l’année et le titre alternatif s’affichent quand ils sont connus.

**SNK**, **JJK**, **MHA** et **HxH** fonctionnent aussi dans **Regarder**. Depuis l’accueil, **Chercher aussi dans Regarder** reprend la saisie pour trouver les épisodes. Les fiches de ta collection et celles en mémoire peuvent ressortir avec un accent manquant, des mots dans un autre ordre ou une petite faute. Une recherche validée ou suivie de l’ouverture d’une fiche se retrouve dans la barre vide.

Dans **Espace → Réglages → Apparence**, touche **Thème** pour prévisualiser et choisir Atelier, Sakura, Océan ou Ambre. Le soleil ou la lune dans Espace bascule chaque palette entre jour et nuit. Ton choix est mémorisé sur cet appareil.

Le thème sombre est activé si tu n’as encore jamais choisi de thème. Les préférences enregistrées sont conservées.

**Pour toi** compare les genres de tes favoris, de tes séries terminées et des titres notés au moins 4 sur 5 avec les tendances chargées. Les séries abandonnées et celles notées sous 3 sur 5 ne contribuent pas au profil. Jusqu’à six suggestions apparaissent si des titres correspondent. Ce classement est calculé localement. Pour le désactiver, ouvre **Espace → Réglages → Sélection « Pour toi »**.

Chaque fiche regroupe **Infos**, **À découvrir** et **Carnet**. Tu peux passer de l’un à l’autre sans perdre ton texte. Touche **Enregistrer ma note** avant de quitter la fiche.

## Regarder dans l’application

1. Touche **Regarder** dans la barre du bas. Parcours le catalogue Voiranime ou saisis un titre. La recherche démarre après deux caractères. Depuis les résultats de recherche sur l’accueil, **Chercher aussi dans Regarder** reprend la même requête dans le catalogue vidéo.
2. Ouvre la série et choisis la saison, la saga ou le film. Sélectionne **VOSTFR** ou **VF**. Les épisodes disponibles peuvent différer selon la langue. Pour les longues séries, les numéros sont regroupés par tranches de 60.
3. Touche un numéro ou **Lire l’épisode**. Les lecteurs sont recherchés automatiquement. La vidéo démarre dans Atelier dès qu’un flux compatible répond. Tu peux reprendre la lecture, changer de source ou passer à la suite dans le même écran.
4. **＋ Ma liste** ajoute la saison à ta collection locale. Si ses épisodes sont chargés, leurs pages sont mémorisées pour la langue affichée. Utilise **Actualiser** sur la fiche pour vérifier les nouveautés.

Sur une fiche AniList, **Épisodes** ouvre le choix de la saison. **Regarder l’épisode** tente une lecture directe si le titre correspond sans ambiguïté et que le numéro et la langue sont disponibles. Dans le cas contraire, choisis parmi les résultats ou ajuste ta recherche. Une saison déjà épinglée et les reprises conservent leur source.

Le catalogue est chargé à la demande. Les termes saisis dans **Regarder** et les variantes du titre nécessaires pour retrouver une fiche sont envoyés à Voiranime. Les images proviennent des domaines de couvertures reconnus. Les vidéos restent chez leurs hébergeurs. Leur disponibilité peut changer et certains lecteurs demandent une action dans la vidéo intégrée.

## Organiser sa collection

- Bascule entre **Liste** et **Grille**. La vue choisie reste en mémoire. Touche l’affiche pour gérer la saison, ou **▶** pour reprendre un épisode ou ouvrir le suivant. Si sa page Voiranime est déjà connue, le lecteur peut la recharger et lancer la recherche de sources.
- Cherche par titre, titre alternatif ou dossier. **Filtres → Progression** propose les reprises, les saisons à finir en trois épisodes ou moins, les saisons épinglées et celles sans dossier ou sans fiche. Tu peux aussi combiner statut, dossier, favoris et tri.
- Maintiens le doigt sur une saison, puis touche les autres. **Classer** change leur dossier en une fois. **Favoris** ajoute ou retire toute la sélection. **Tout choisir** respecte les filtres en cours.
- Ces actions modifient uniquement la collection du téléphone. Pour consulter la liste distante, touche l’onglet **MyAnimeList** en haut de **Ma liste**, même avec des filtres actifs.

## Préparer une séance

Dans **Ma liste → Ce soir**, choisis 25, 50, 90, 120 ou 180 minutes. Les propositions tiennent compte de tes filtres, du temps restant sur un épisode commencé et des durées des fiches. Les reprises et les saisons épinglées sont prioritaires. Si le nombre total d’épisodes est inconnu, une seule vidéo est proposée. Les durées sont estimées, la disponibilité dépend du site.

**Lancer la séance** ouvre le lecteur et programme l’arrêt au premier seuil atteint, soit le nombre d’épisodes proposé, soit la durée choisie. Le temps de recherche et les pauses sont inclus. Sans source enregistrée, Atelier cherche la série sur Voiranime. Vérifie le titre et la saison si une sélection apparaît. L’enchaînement demande des épisodes proposés par la page et la lecture automatique dans le lecteur Android. Les lecteurs web ne signalent pas les fins d’épisode.

Dans **Espace → Réglages → Lecture et suivi**, tu peux activer **Valider les épisodes automatiquement**. Cette option est désactivée par défaut. Lorsque la vidéo se termine dans le lecteur Android, la validation locale exige au moins 80 % de passages distincts vus pendant cette séance, et uniquement le prochain épisode d’une saison à voir ou en cours de la collection. Les passages sautés ne comptent pas. Une relecture du même passage compte une seule fois. La synchronisation MyAnimeList reste manuelle.

## Reprendre un épisode et programmer l’arrêt

- **Accueil** affiche la dernière lecture inachevée d’un épisode de `voiranime.rip` lu dans le lecteur Android. Touche **Reprendre** pour recharger la page et retrouver ta position. Pas besoin d’épingler la saison.
- **Gérer** ou **Tout voir** permet de retirer une reprise ou d’en choisir une autre. L’accueil garde au maximum huit saisons. Dans **Espace → Réglages → Reprises**, tu peux masquer la liste et suspendre les ajouts, ou la vider sans effacer les positions.
- **Minuteur** dans le lecteur propose 15, 30, 45, 60 ou 90 minutes. Dans le lecteur Android, tu peux aussi choisir l’arrêt après un, deux ou trois épisodes, épisode en cours inclus. Pour lancer la suite automatiquement, active **Enchaîner**. Le minuteur reste lié à cet écran de lecture.
- Quand la suite est disponible, un décompte de six secondes te laisse choisir **Lire maintenant** ou **Annuler**. Quitter l’écran interrompt le décompte.
- **Qualité** mémorise une préférence automatique, 480p, 720p ou 1080p selon les pistes proposées. **+ 90 s** avance dans les vidéos qui permettent le déplacement.

## Piloter le lecteur

- Pendant la lecture automatique, **Changer de lecteur** déplie la liste des hébergeurs.
- **Autre source** essaie le lecteur suivant en conservant la position sur l’épisode. **Arrêter** interrompt la recherche ou la lecture. **Actualiser** recharge les choix de l’épisode.
- Si un hébergeur exige son propre lecteur, touche **Web** sur sa ligne, puis le bouton de lecture dans la vidéo. Android System WebView doit être disponible. Après un échec, **Lire ici** permet d’essayer un lecteur intégré quand il existe.
- Pour changer de langue, utilise **Passer en VF** ou **Passer en VOSTFR**. Touche le numéro de l’épisode pour choisir dans la liste de la saison. Active **Enchaîner après la lecture auto** pour ouvrir automatiquement l’épisode suivant quand le site le propose.
- **Épingler la saison** associe les pages au titre, à la saison et à la langue affichés. **Détacher la saison** supprime cette association. **Autres sources** donne accès aux liens manuels.

### Comment Atelier choisit une source

Le catalogue charge la page d’épisode quand tu le sélectionnes. Pour un lien partagé depuis le navigateur, touche **Lecture auto** ou sélectionne un lecteur. Par défaut, le mode auto commence par les liens vidéo directs, puis privilégie le dernier hébergeur qui a affiché une image. Il essaie les autres dans l’ordre du site. Deux modes qui partagent une même adresse restent visibles dans la liste manuelle, mais le mode auto analyse cette adresse une seule fois.

Dans **Ordre**, disponible avant de lancer la lecture automatique ou après l’avoir arrêtée, choisis un hébergeur à essayer en premier pour toutes les séries. **Manuel uniquement** écarte cet hébergeur des prochains essais automatiques. Tu peux toujours toucher sa ligne pour le lancer. Un appui long sur une ligne ouvre les mêmes réglages. **Réinitialiser** rétablit les préférences par défaut.

Un lecteur dont les vidéos viennent d’échouer repasse derrière les autres pendant dix minutes, au sein du même écran de lecture. Une lecture réussie annule ce délai. Les choix explicites et le nom du dernier hébergeur utilisé restent sur le téléphone. Les échecs restent en mémoire uniquement.

Si le lecteur a déjà reconnu une piste, une durée ou chargé des données au bout de 15 secondes, il peut attendre jusqu’à 12 secondes de plus pour la première image. Le budget de recherche reste de 45 secondes et une erreur de lecture déclenche directement l’essai suivant.

La recherche est limitée à six adresses distinctes, deux variantes par lecteur et une requête de découverte à la fois. Les adresses de flux restent en mémoire pendant la lecture. Pour la reprise, l’appli conserve le nom du dernier hébergeur qui a affiché une image et la position de lecture. La liste de l’accueil contient le titre, la page d’épisode sans paramètres, la position et la durée. Elle reste sur le téléphone. Si tu épingles une saison, elle mémorise aussi les pages d’épisodes annoncées par le site, sans leurs paramètres. Aucun script tiers ne s’exécute pendant la détection. Le mode **Web** charge le cadre du lecteur choisi et ses scripts, sans interface JavaScript vers Android.

Le lecteur prend en charge les flux HLS et DASH et les fichiers vidéo compatibles avec l’appareil. Une adresse peut expirer ou nécessiter une session sur le site. L’application ne fournit aucun flux, ne débloque pas les contenus protégés et ne garantit pas la disponibilité d’un épisode. Utilise des sources auxquelles tu as accès. Le bouton **Marquer comme vu** reste disponible pour la validation manuelle.

## Autres modes de lecture

**Depuis le navigateur**, partage une page d’épisode vers **Anime-SYNC Atelier**. Vérifie le titre et le numéro, puis touche **Regarder**. Depuis une fiche du catalogue ou une saison de la collection, touche **Regarder l’épisode**. La lecture libre est aussi accessible via **+ → Lire un lien ou une vidéo**.

- **Anime-Sama** · Partage une page de saison et indique le numéro. Touche le bouton de la saison pour afficher le lecteur du site. Tu peux choisir un lecteur, tenter la VF ou la VOSTFR et épingler la page pour les autres épisodes de cette saison. Vérifie la langue et le numéro affichés sur le site.
- **Voiranime** · Partage la page de l’épisode. Si le lien contient un numéro reconnu, Atelier le préremplit. Les lecteurs intégrés que la page expose apparaissent dans la liste. Selon le domaine, la page peut être inaccessible.
- **Plusieurs sources** · Colle jusqu’à 12 liens HTTPS à la fois, un par ligne. Touche **Rechercher les vidéos**, puis **Lire** pour un flux direct ou **Analyser** pour un lecteur intégré. Dans la page interactive, **Extraire** propose les vidéos et lecteurs visibles. **Ajouter cette page** la renvoie vers l’analyse.
- **Lecteur natif** · MP4, WebM, MKV, HLS et DASH selon les codecs de l’appareil. Les commandes du lecteur donnent accès au plein écran, à la vitesse et aux pistes disponibles. **Fichier** ouvre le sélecteur vidéo Android. La position de lecture est conservée localement par saison et épisode lorsque le titre et le numéro sont renseignés. Changer de source reprend à cette position. **Depuis le début** la réinitialise.

Les lecteurs web gèrent eux-mêmes leur position et leurs pistes. Certains sites nécessitent leur propre lecteur, un compte ou une licence.

Les liens collés sont traités à la demande. L’analyse statique lit les balises vidéo, les métadonnées et les listes publiques, sans exécuter les scripts. Les pages interactives d’Anime-Sama et de Voiranime utilisent Android WebView avec JavaScript et peuvent charger les services tiers du site. La position et les pages de saison épinglées restent dans l’application, hors des sauvegardes JSON. Les liens vidéo extraits ne sont pas enregistrés dans la collection.

## Installation et transfert

Android 8 ou plus récent. L’application utilise Internet et l’état de la connexion réseau. Aucun accès général aux fichiers ni service d’accessibilité n’est requis.

**Depuis Atelier 2.1.0 à 3.0.0**, installe la 3.1.1 par-dessus la version existante. Ces versions ont le même identifiant et la même signature.

**Depuis la 2.0.0**, garde l’ancienne application pendant le transfert. La signature ayant changé avec la 2.1.0, les versions Atelier utilisent une installation séparée sous l’identifiant `fr.animesync.atelier`.

1. Dans la 2.0.0, ouvre **Mon espace → Exporter ma collection en JSON**. Enregistre le fichier dans tes documents.
2. Installe l’APK 3.1.1, puis ouvre **Espace → Bilan → Importer une sauvegarde JSON**.
3. Vérifie le nombre de saisons et valide la fusion. Contrôle les favoris, la progression et le carnet avant de retirer une ancienne version.

Le fichier contient tes saisons, ton journal et ton carnet. Il ne contient aucun jeton de connexion. Lors d’une fusion, l’application garde la progression la plus avancée de chaque saison, réunit les favoris et conserve les notes locales en cas de conflit. Elle accepte les exports JSON de version 1 jusqu’à 16 Mo. Le journal conserve les 1 000 derniers épisodes distincts.

## Raccourcis et outils de suivi

| Écran | Fonction | Utilisation |
| --- | --- | --- |
| Accueil | 01 · Reprendre | Valide le prochain épisode directement depuis la rangée des saisons en cours. |
| Accueil | 02 · Saisons | Choisis une saison et une année dans les filtres. |
| Accueil | 03 · Recherche avancée | Combine titre, genre, format, période, diffusion et note minimum. |
| Accueil | 04 · Historique | Relance une des cinq dernières recherches ou efface la liste. |
| Agenda | 05 · Calendrier personnel | Affiche une journée ou les sept prochains jours, avec uniquement tes séries si tu le souhaites. |
| Ma liste | 06 · Dossiers | Classe une saison dans un dossier de ton choix, puis filtre par dossier. |
| Ma liste | 07 · Tri et recherche | Trie par activité, titre, note ou épisodes restants. Cherche aussi par titre alternatif. |
| Ma liste | 08 · Correction | Modifie le compteur sans créer d’entrée dans le journal. |
| Ma liste | 09 · Association | Relie une saison saisie à la main à sa fiche AniList pour récupérer sa couverture et suivre sa diffusion. |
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

Dans **Ma liste**, les onglets **Téléphone** et **MyAnimeList** donnent accès à tes deux collections. Avec un compte déjà connecté, touche **MyAnimeList** pour afficher ta liste, puis **Actualiser** pour recharger ta progression.

1. Ouvre **Ma liste → MyAnimeList → Connecter MyAnimeList · Guide**. Dans [API Config sur MyAnimeList](https://myanimelist.net/apiconfig), connecte-toi puis choisis **Create ID**. Donne un nom à ton application et choisis **Android** comme type.
2. Dans Atelier, touche **Copier l’adresse de retour**. Colle exactement `fr.animesync.atelier://oauth/callback` dans **App Redirect URL** sur MAL. Complète le formulaire et enregistre-le.
3. Copie le **Client ID** public dans Atelier. Touche **Se connecter avec MAL**, puis autorise l’accès sur MyAnimeList. La liste s’ouvre au retour dans Atelier. Si tu as déjà un Client ID configuré avec cette adresse, commence à cette étape.

L’identifiant est celui d’une application API publique. Le mot de passe se saisit sur MyAnimeList. La collection locale fonctionne aussi sans compte. Le journal permet d’envoyer un épisode individuellement.

## Mettre Atelier à jour

La **3.1.0** est la première version qui recherche ses mises à jour. Pour passer de la 3.0.0, ouvre une fois l’APK en haut de cette page et accepte la mise à jour.

Pour les versions suivantes, ouvre **Espace → Réglages → Versions et notifications**. Active les notifications si Android le demande. Atelier consulte les versions stables à l’ouverture et programme une recherche environ toutes les douze heures quand le réseau est disponible. Android peut différer cette recherche. **Vérifier maintenant** permet de la lancer immédiatement.

Touche la notification ou l’annonce dans **Accueil**, lis les correctifs, puis choisis **Télécharger et installer**. Atelier vérifie la taille, l’empreinte SHA-256, l’identifiant, la version et la signature de l’APK. À la première installation depuis Atelier, Android peut demander d’autoriser cette source. Confirme ensuite la mise à jour dans l’installateur. Play Protect peut rester activé.

Pour publier une version compatible, augmente le code de version, signe avec la même clé et publie une GitHub Release stable marquée Latest. Utilise le tag `partage-vX.Y.Z`, le fichier `Anime-SYNC-Partage-X.Y.Z.apk` et une section **Nouveautés** ou **Correctifs** dans les notes.

## Compiler et tester

Utilise le JDK 17 et le SDK Android 35. Depuis la racine du dépôt, lance `./gradlew testDebugUnitTest lintRelease assembleDebug` ou `gradlew.bat testDebugUnitTest lintRelease assembleDebug` sous Windows. Les clés de signature ne sont pas incluses. Une compilation locale utilise sa propre signature.

Les tests de la sélection personnalisée couvrent l’ordre des résultats, les doublons, les titres déjà suivis et la désactivation du tri. Les tests du catalogue vérifient les adresses, la recherche par titre, le choix des saisons et le filtrage des épisodes par langue avec des documents HTML synthétiques. Pour contrôler la lecture sans dépendre de la disponibilité des hébergeurs, utilise une vidéo de test sur une source autorisée. Vérifie la reprise après interruption, puis l’arrêt en fin d’épisode avec **Enchaîner** activé. Pour le suivi automatique, compare une lecture complète à un déplacement direct vers la fin de la vidéo sur une saison de test.

Les éditions **Automatique 0.x** et **Partage 1.x / 2.0** restent disponibles dans les [anciennes versions](https://github.com/nabox31/Anime-SYNC-Android/releases).
