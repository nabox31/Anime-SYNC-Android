# Afficher sa lecture sur Discord

Cette bêta envoie le titre et le numéro de l’épisode au client Discord de ton ordinateur pendant la lecture native. Une pause, la fermeture du lecteur ou le mode de lecture privée retire l’activité au prochain contrôle. Le lecteur web intégré ne publie aucune activité.

1. Connecte-toi à Discord sur l’ordinateur. Crée une application nommée Anime-SYNC dans <https://discord.com/developers/applications> et copie son Application ID public.
2. Installe Python 3, les Android Platform Tools et la dépendance avec `python -m pip install pypresence==4.3.0`.
3. Sur ton téléphone, active le débogage USB, branche-le à ton propre ordinateur et autorise cet ordinateur. Dans Anime-SYNC, active **Espace → Réglages → Partager la lecture avec Discord sur PC**.
4. Dans ce dossier, lance `python discord_presence.py TON_APPLICATION_ID`. Laisse le compagnon et Discord ouverts. Le titre se met à jour toutes les cinq secondes. Discord doit autoriser l’affichage de l’activité.

Pour arrêter, presse Ctrl+C. Tu peux aussi désactiver le débogage USB après utilisation.
