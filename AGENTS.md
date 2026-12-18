# Consignes WaxyTV

Travailler à la racine du projet Android. Le dépôt officiel est [Howaitorufu/WaxyTV](https://github.com/Howaitorufu/WaxyTV), branche `main`. Sur le poste Windows de développement, préfixer les commandes par `rtk` ou `rtk proxy`.

## Organisation locale

- Modifier les sources dans `app/src/`. Conserver les scripts dans `tools/`.
- Réserver `archives/` aux anciennes sources, rapports et distributions. Ne jamais compiler depuis ce dossier.
- Avant toute publication officielle, placer systématiquement l’APK de test signé dans `dist/WaxyTV-vX.Y.Z.apk` à la racine du projet local. Vérifier sa version et son empreinte SHA-256. Bloquer la publication si la copie locale manque. `dist/update/` est temporaire. Ne publier aucun APK de débogage.
- Ne jamais indexer les archives, les builds, les journaux, les clés, les jetons, les mots de passe, les profils, les listes IPTV ou les données personnelles. Contrôler le contenu du diff et les exclusions de `.gitignore` avant chaque envoi.

## Quand l’utilisateur dit « Publie la nouvelle version »

1. Vérifier la dernière révision de `main`, les tags et les [Releases](https://github.com/Howaitorufu/WaxyTV/releases). Préserver les modifications locales. Si le dépôt local est vide ou sans historique commun, partir d’un clone à jour ou du connecteur GitHub. Ne jamais forcer le push.
2. Afficher WaxyTV vX.Y.Z et compiler media3Release avec le stockage local. Pour chaque correctif, augmenter le dernier numéro et le code Android dans `app/build.gradle` (0.5.1 → 12, 0.5.2 → 13). Vérifier que le code dépasse celui de la dernière stable et que le tag est libre.
3. Actualiser le README et remplacer le contenu de `RELEASE_NOTES.md` par les changements de cette version en français, avec une puce Markdown par ligne. Tester la compilation, les migrations, la lecture et la mise à jour depuis la stable précédente.
4. Suivre [le guide de publication](GITHUB_STABLE.md). Envoyer le commit vérifié sur `main`, puis créer et pousser le tag `vX.Y.Z` sur ce commit. Surveiller les tâches de signature, de publication et de déploiement Pages.
5. **Chaque version doit avoir sa propre Release publique avec un APK signé téléchargeable.** Conserver toutes les versions antérieures et leurs fichiers. Utiliser toujours le même certificat de production. Une correction après publication reçoit un nouveau numéro.
6. Télécharger depuis `https://github.com/Howaitorufu/WaxyTV/releases/download/vX.Y.Z/WaxyTV-latest.apk` en remplaçant le tag. Vérifier aussi [le lien de la dernière version](https://github.com/Howaitorufu/WaxyTV/releases/latest/download/WaxyTV-latest.apk) et [latest.json](https://howaitorufu.github.io/WaxyTV/latest.json). Comparer version, code, signature, taille et SHA-256. Vérifier que la version précédente reste disponible.
7. Donner le lien permanent de la Release et celui de son APK. Si une étape échoue, préciser ce qui manque. Ne déclarer la publication terminée qu’après vérification du téléchargement et du canal de mise à jour.
