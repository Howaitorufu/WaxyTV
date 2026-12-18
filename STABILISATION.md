# Waxy IPTV 0.4.0 · Guide de validation

## Construction de référence

Le seul dossier à ouvrir est FireTV. Le projet parent IPTV, hors de la zone d’écriture, est une copie historique API 26. Les archives de versions précédentes ne sont pas des sources de compilation courantes.

Depuis le répertoire dist de cette machine, utiliser PowerShell 7 et Python 3.

```powershell
rtk proxy pwsh -File FireTV/build-tv.ps1 -CleanBuild
```

Le script exploite le cache Gradle 8.2, le JDK 17 local, le SDK 34 et les outils de vérification 36.0.0. Il vérifie la clé de débogage historique et crée Waxy-IPTV-0.4.0-universal.apk dans dist après les contrôles. Une clé de production différente ne permettrait pas de mettre à jour directement cette installation de test.

Le build standard connecté depuis FireTV utilise le wrapper du projet.

```powershell
rtk proxy .\gradlew.bat clean testPlatformDebugUnitTest assemblePlatformDebug -PlocalDesignStore=true -PdebugKeyFile=../../.gradle/debug.jks
```

Media3 est expérimental. Sur un poste disposant de Google Maven et Maven Central, la commande de contrôle correspondante est la suivante.

```powershell
rtk proxy .\gradlew.bat :app:checkMedia3DebugAarMetadata :app:testMedia3DebugUnitTest :app:assembleMedia3Debug -PlocalDesignStore=true -PdebugKeyFile=../../.gradle/debug.jks
```

Cette variante inclut le moteur Android commun avec une tentative Media3 en mode automatique. Les dépendances Media3 1.3.1 ne sont pas disponibles sur la machine de création. Le réglage du tampon, DASH, les sous-titres, la sélection de pistes vidéo et le basculement ExoPlayer vers MediaPlayer restent à valider dans cette variante. Le choix de versions par suffixe de titre est indépendant de la sélection de pistes vidéo.

## Fonctionnement et limites

- Le profil Xtream est créé après validation du compte puis synchronisé. Une panne après authentification peut laisser un compte valide sans catalogue jusqu’à la prochaine synchronisation.
- Les données temporaires sont isolées par un préfixe de profil réservé. Chaque lot est écrit après lecture et préparation. Les téléchargements se font hors transaction. La publication remplace le catalogue en une transaction SQL. Elle nécessite de l’espace pour les deux versions et sa durée dépend du volume. Les restes d’une interruption sont nettoyés à la synchronisation suivante de ce profil.
- Le guide a sa propre transaction et sa propre date. En cas d’échec du guide, l’ancien guide est conservé pour la synchronisation ordinaire. Le remplacement de la source invalide le guide précédent.
- L’écran Réglages → À propos → Diagnostic présente la dernière session du processus en mémoire. Les informations de format des pistes dépendent du moteur et peuvent manquer. Une URL est convertie en un nom de format sur liste fermée. Aucun chemin, hôte, paramètre ou titre ne figure dans le diagnostic.
- Le direct et la grille parcourent toute la catégorie par identifiants. Le lecteur ne précharge pas un deuxième décodeur. Les favoris, recherches et historiques gardent leurs propres listes. La sélection des versions regroupe sur la page courante des films et du direct. Elle laisse séparées les fiches de favoris, les traces de lecture et les entrées ambiguës.
- Le contenu adulte reste masqué par défaut selon les données du fournisseur. Aucun PIN. Minimal TV force les économies d’affichage. Les trois autres designs suivent le réglage manuel.

## Parcours à vérifier sur appareil

Ces essais matériels ne sont pas couverts par JUnit. Le script Test-FireTV-040.ps1 dans dist tente une mise à jour sans effacer les données, puis démarre l’activité TV.

1. Mettre à jour depuis la 0.3.2, contrôler le profil actif, les favoris, la progression et les dates du catalogue et du guide.
2. Essayer un mot de passe erroné, un serveur injoignable puis un compte valide. Vérifier la rétention des champs et l’absence de création sur refus.
3. Couper la connexion pendant l’import puis contrôler la disponibilité du catalogue précédent. Répéter pendant le guide.
4. Essayer HLS et TS. Mettre en pause plus de 30 secondes, reprendre puis couper le réseau. Observer les trois tentatives et copier le diagnostic sans identifiants.
5. Parcourir une catégorie de plus de 80 chaînes dans les deux sens. Essayer un programme archivé, un programme futur et une chaîne sans archives.
6. Revenir d’une fiche film et d’une série dans chaque design. Contrôler le focus et le défilement à la télécommande. Vérifier les réglages sur téléphone tactile.
7. Annuler le compte à rebours, le laisser finir puis terminer le dernier épisode. Vérifier les choix de qualité, le mode faible puissance et la persistance des options après redémarrage.
