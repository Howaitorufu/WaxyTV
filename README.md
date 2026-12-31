# WaxyTV v0.5.25 · Source de référence

[Windows 10 et 11 x64](windows/README.md) · [Installateur Windows](https://github.com/Howaitorufu/WaxyTV/releases/download/v0.5.18-windows/WaxyTV.v0.5.18.exe)

## Android

- Consultez les sites suggérés dans la gestion des sites de WaxyStreamFree.
- Ouvrez une suggestion ou ajoutez-la à vos sites sans changer votre démarrage.
- Retrouvez la dernière liste valide même hors connexion.

[Administrer les suggestions](SUGGESTIONS.md)

- Mon IPTV affiche des bandes noires opaques autour du film en mode Ajuster.
- WaxyStreamFree réduit les calculs lors des déplacements Haut et Bas en mode TV intelligent (Bêta).

- Naviguez avec les flèches en mode TV intelligent (Bêta) grâce à un index des éléments proches de l’écran.
- Retrouvez Mes sites dans les réglages WaxyStreamFree ou avec la touche Favoris. Le bouton flottant disparaît.
- Le mode Curseur reste le mode par défaut.

- Dans WaxyStreamFree, utilisez Menu pour changer de mode et maintenez Menu pour ouvrir les réglages.
- Le mode Curseur défile aux bords. Le mode TV intelligent (Bêta) sélectionne les éléments avec les flèches et OK.
- Les données WebView du Don disposent de leur propre répertoire à partir d’Android 9. Sur Android 6 à 8, les cookies WebView peuvent être communs.

- Dans Mon IPTV, passez à l’épisode précédent ou suivant depuis le lecteur, même entre deux saisons.
- Retrouvez la progression de chaque épisode et gardez le moteur et le format choisis.

- Direct, Films et Séries ouvrent une catégorie du fournisseur sans charger tout le catalogue.
- Le Direct privilégie FR| FRANCE FHD puis la première catégorie disponible, sans lancer de chaîne.
- Dans Réglages → Mon compte, choisissez une catégorie de lancement par profil ou Automatique.

- Le lecteur plein écran dispose d’un fond noir derrière la vidéo et pendant les transitions.
- Ajuster conserve le cadre entier pour les vidéos à pixels carrés. Remplir reste le choix initial.
- Le diagnostic facultatif permet de comparer la surface et le décodeur avec et sans menu sur Fire TV.

Pour les essais SDR sur Fire TV, comparer Automatique et TextureView dans les options du lecteur. Revenir à Automatique pour le HDR.

[Consignes de développement et de publication](AGENTS.md) · [Versions téléchargeables](https://github.com/Howaitorufu/WaxyTV/releases)

[Procédure officielle de publication](Publication.MD) · [Configuration GitHub Stable](GITHUB_STABLE.md)

Le script local produit uniquement un APK de test dans dist/update. Le guide de stabilisation 0.4.0 est historique. La publication officielle suit [LOCAL FIRST](Publication.MD). Seule l’APK signée, archivée, testée et approuvée localement peut être distribuée.
[Guide de stabilisation et de validation](STABILISATION.md)

La variante officielle est media3Release. Exécuter `rtk proxy .\gradlew.bat :app:testMedia3ReleaseUnitTest :app:assembleMedia3Release -PlocalDesignStore=true`. Le script build-tv.ps1 concerne les anciens tests platform.

La version apparaît en haut de Réglages. Ouvrir Profil → Modifier ou Réglages → Modifier le profil. Le renommage seul fonctionne hors ligne. Une nouvelle source doit fournir un catalogue valide avant enregistrement. Les favoris et la progression restent associés aux identifiants des contenus du profil.

La variante de test Fire TV utilise MediaPlayer et SharedPreferences. Le minimum API 23 conserve le chiffrement AES dans Android Keystore. Fire OS 5 est exclu. Pour conserver la signature en dehors du projet original, fournir le chemin de la clé de débogage via -PdebugKeyFile=chemin ou placer la clé originale dans .gradle/debug.jks. La clé privée est exclue de cette archive.

Commande pour reproduire la variante sur un poste avec accès aux dépendances

    .\gradlew.bat clean testPlatformDebugUnitTest assemblePlatformDebug -PlocalDesignStore=true


## Apparence en 0.3.0

Ouvrir **Réglages → Apparence → Design**. Choisir une miniature pour voir la disposition agrandie et les commandes du style, puis Confirmer. Annuler ou Retour garde le design précédent. Le réglage s’applique à tous les profils de l’appareil. Les miniatures sont dessinées localement, sans requête vers le fournisseur.

| Design | Navigation et contenu |
|---|---|
| Waxy Premium | Menu rétractable sur grand écran, bandeau, carrousels et halo violet |
| Zen Style | Menu ouvert, grande sélection en deux parties, affiches espacées et bordure bleue |
| Minimal TV | Menu texte, listes, grille de titres et sélection contrastée sans zoom |
| Cinema | Navigation haute, fond lié au focus sur Accueil, Films et Séries, grandes affiches avec titre superposé |

Cinema reprend les données locales. Si la source ne fournit pas de décor, il utilise l’affiche. Sans description, il affiche la catégorie ou le type. Minimal TV évite le chargement des visuels de catalogue et conserve les informations de lecture. Les petits écrans utilisent un menu horizontal.

Le fichier presentation/AppDesign.kt centralise couleurs, tailles, typographie, animations, focus, menu et bandeau. Le choix du design ne modifie ni Room, ni les profils, ni le lecteur. La compilation normale utilise Preferences DataStore avec migration de la préférence locale. Dans l’environnement hors ligne de création, la dépendance DataStore est indisponible. L’option Gradle `-PlocalDesignStore=true` sélectionne la persistance de secours par SharedPreferences utilisée dans l’APK fourni. Le reste de l’application est identique. Pour éviter de perdre le réglage, garder la même variante de stockage ou migrer du stockage local vers DataStore.

## Audio français par défaut en 0.2.4

À chaque ouverture, reprise ou changement de chaîne, le lecteur Android recherche une piste française avant de lancer la lecture. Il vérifie de nouveau les pistes lorsque le flux communique ses métadonnées tardivement. À choix comparable, le français de France est prioritaire. Les pistes ordinaires passent avant les commentaires et l’audiodescription lorsque ces indications sont disponibles. Un choix manuel reste valable pour la lecture en cours.

Si la langue est absente, mal indiquée ou si le décodeur refuse le changement, la piste du flux peut rester active. Le lecteur ne traduit pas le son. Cette préférence ne change pas les sous-titres.

## Reprise et historique en 0.2.3

Dans Films et Séries, la première page de Tout affiche jusqu’à 20 titres récemment regardés par profil, dès la première lecture enregistrée. Dans Direct, choisir Récemment regardées pour retrouver les 18 dernières chaînes. Les favoris seuls ne comptent pas comme vues.

Chaque série apparaît une fois avec son dernier épisode lu, sa position et la date locale. Sa fiche affiche les 20 derniers épisodes distincts, du plus récent au plus ancien. Sélectionner une miniature pour reprendre ou revoir un épisode terminé. Le bouton Revoir du début relance un épisode commencé. Quand le dernier épisode est terminé, le bouton Suivant propose le prochain épisode disponible, y compris dans la saison suivante. La progression est sauvegardée toutes les cinq secondes de lecture et à la fermeture normale du lecteur.

Ces repères correspondent à la lecture par l’appareil. L’application ne détecte pas le sommeil. Une nouvelle lecture du même épisode met à jour son dernier point de reprise. Les données restent locales, une désinstallation les efface.

Le test `python tools/check_recent.py` exerce les requêtes SQLite de l’historique sur des données synthétiques.

## Interface 0.2

Le symbole W en haut du menu ramène à l’accueil. La barre latérale se développe au focus et peut être épinglée. Sur téléphone, les destinations défilent horizontalement. L’historique est accessible depuis l’accueil, les favoris et les réglages.

Installer la mise à jour par-dessus la 0.1 signée avec la même clé, sans désinstaller. La migration Room 1 vers 2 ajoute les dates d’ajout, notes, images de fond et durées d’archive. Après installation, ouvrir Réglages puis Synchroniser pour les renseigner. Les titres les mieux notés sont triés sur les notes de la source. Les rangées sans données sont masquées. Les catégories et les badges de qualité reposent sur les indications du fournisseur.

Dans Direct, OK sélectionne la chaîne et affiche son programme. Un second OK lance la vidéo. Le réglage Lecture immédiate permet de passer directement en plein écran. Guide TV affiche deux heures de programmes. Les commandes de temps se trouvent en haut de la grille.

Replay utilise les archives Xtream déclarées par la source et les programmes passés du XMLTV local. Le serveur doit accepter le chemin timeshift et les horaires du fuseau de l’appareil. Les archives ne modifient pas la progression du direct. La lecture en différé dépend du fournisseur. Aucune bande-annonce externe ni prévisualisation vidéo automatique.

Après compilation avec le script Windows, `python tools/check_migration.py` vérifie la migration sur une base SQLite temporaire en mémoire. Ce contrôle complète les tests JVM sans accéder aux profils réels.

Lecteur personnel en français pour Android 6 (API 23) ou plus récent, tablette, Android TV et Google TV. Aucun catalogue fourni, aucun compte central. Utilisez uniquement des sources dont vous détenez les droits d’accès. Le projet est une première version de développement.

## Construction

Ouvrir la racine dans Android Studio avec JDK 17, SDK 36 et Build Tools 34.0.0. Gradle 8.13 est déclaré dans le wrapper. Il faut pouvoir joindre Google Maven et Maven Central au premier téléchargement. Dans Build Variants, choisir platformDebug ou media3Debug. Sous Windows, exécuter depuis PowerShell.

```powershell
.\gradlew.bat testPlatformDebugUnitTest assemblePlatformDebug
.\gradlew.bat testMedia3DebugUnitTest assembleMedia3Debug
```

Sous macOS ou Linux, employer `sh gradlew`. Les APK de débogage se trouvent sous `app/build/outputs/apk/<variante>/debug/`. Aucune bibliothèque native spécifique à un processeur n’est embarquée. La lecture dépend des décodeurs du système.

Installer avec Android Studio ou avec le débogage USB ou réseau activé et autorisé sur le téléphone ou la TV.

```powershell
adb devices
adb install -r app/build/outputs/apk/media3/debug/app-media3-debug.apk
```

Les variantes partagent l’identifiant fr.waxy.iptv. Pour mettre à jour sans perdre les données, conserver la même clé de signature. Ne pas publier la clé de débogage.

## Ajouter une source

- **Xtream** demande le nom, l’URL racine du serveur avec son port éventuel, l’identifiant et le mot de passe. Le lecteur vérifie user_info via player_api.php, lit les catégories et contenus du direct, de la VOD et des séries puis demande les détails à l’ouverture. Il construit les chemins live, movie et series à partir des identifiants. Le direct utilise le suffixe ts. Les trois catalogues doivent être accessibles sous forme de tableaux JSON.
- **M3U** accepte une URL de playlist UTF-8. Les lignes EXTINF fournissent le titre, le groupe, le logo, le numéro et tvg-id. Les liens relatifs distants sont résolus depuis la playlist. Un manifeste HLS distant est traité comme un flux unique. Les fichiers vidéo usuels et chemins movie sont classés en films. Le classement en séries dépend de Xtream.
- **Fichier** ouvre le sélecteur Android. Le document doit rester accessible pour les mises à jour et contenir des URL HTTP(S) complètes. Certaines TV nécessitent un gestionnaire de documents.
- **EPG** accepte une URL XMLTV, compressée en gzip ou non. Sans URL personnalisée, Xtream utilise xmltv.php. Pour M3U, saisir explicitement l’URL du guide. La jointure utilise channel et tvg-id ou epg_channel_id. Les horaires attendus comportent quatorze chiffres et un décalage horaire facultatif, UTC par défaut. Le guide affiche deux heures, avec pas de 30 minutes et retour à Maintenant.

Dans Paramètres, choisir le profil, ajouter une autre source, actualiser ou vider le cache. Une source invalide peut être supprimée puis ajoutée de nouveau. La purge garde les favoris et positions. La suppression du profil efface aussi son historique. Le dernier horodatage indique la synchronisation du catalogue. Le guide est mis à jour séparément.

## Navigation et lecture

Le menu latéral devient horizontal sur les petits écrans tactiles. Utiliser les flèches et OK pour naviguer, Retour pour quitter le lecteur. Dans le direct, haut et bas parcourent les chaînes de la page active. OK réaffiche les commandes masquées. Les films et épisodes enregistrent périodiquement leur position. Les boutons du lecteur donnent accès aux sauts de 15 secondes, à la relance et aux formats d’image. Le lecteur se ferme quand l’activité passe en arrière-plan.

- **platform** utilise MediaPlayer et SurfaceView. HLS, MPEG-TS, formats vidéo et audio dépendent de l’appareil. Le délai règle les requêtes de catalogue et l’attente initiale du lecteur. Le tampon interne dépend du système.
- **media3** propose Media3 → VLC → Android MediaPlayer en automatique. Les choix HW et SW ciblent les codecs disponibles de Media3 et configurent LibVLC. Android gère seul son décodeur.
- Dans Lecture vidéo, SurfaceView reste automatique pour le HDR et la 4K. Tester TextureView en SDR avec accélération matérielle. Resynchroniser les profils Xtream existants pour connaître les formats Live autorisés.
- Sur TV, comparer la même scène fixe avec et sans commandes, menu puis retour, en Live et VOD. Relever surface, décodeur, transfert et plage. Les dégradés des commandes occupent les bords. La composition matérielle et les niveaux de noir doivent être vérifiés sur appareil.

## Organisation

Un module app en Kotlin. Les écrans Compose dans presentation observent Model et les Flow de Room. domain regroupe les modèles. database définit les tables, les index et les requêtes par profil. data coordonne les transactions, le chiffrement et les états de lecture. network, m3u, xtream et epg isolent les protocoles. settings conserve les préférences. L’interface Engine du package player permet d’ajouter un moteur par variante, par exemple libVLC.

Les importations s’exécutent sur Dispatchers.IO. Le catalogue et le guide utilisent des transactions distinctes avec insertions par lots. Une erreur conserve le dernier cache validé de la partie concernée. Les listes sont paginées par 80 et le guide interroge uniquement la fenêtre utile. Les épisodes sont chargés par série. Pendant une longue importation, les écritures concurrentes Room peuvent attendre.

Cette version utilise KAPT pour Room, l’injection manuelle, OkHttp avec Gson et SharedPreferences pour les réglages historiques. Hilt et Retrofit restent à intégrer. Aucun compte de télémétrie. Les logs applicatifs de diagnostic donnent l’étape et le type d’exception sans chaîne d’URL.

## Confidentialité et limites

Les accès et URL de lecture et d’images en base sont chiffrés en AES-GCM. La clé de données est protégée par Android Keystore. Les noms, métadonnées, historiques et favoris restent dans la base privée de l’application. La sauvegarde Android est désactivée. Les requêtes vont aux hôtes indiqués par l’utilisateur ou référencés par sa source, y compris les hébergeurs de visuels. N’utiliser que des listes de confiance. HTTP est autorisé pour les fournisseurs anciens et expose les données en transit. Préférer HTTPS.

Le filtre adulte dépend des indicateurs de la source. Il ne garantit pas le blocage de contenus. Pour un futur PIN, ajouter des règles de verrouillage par profil, catégorie et identifiant, vérifiées avant lecture, reprise et zapping.

Fonctions encore absentes ou partielles :

- PIN, sélection de langue, catégories vides, miniature vidéo, verrouillage des commandes et édition des profils.
- Le moteur est choisi à la compilation. La variante platform ne fournit pas de réglage manuel de qualité, de sous-titres ou de prise en charge DASH dédiée.
- Les filtres de recherche utilisent la casse SQLite. Les reprises du dernier direct hors liste ne reconstituent pas la file de zapping. Les épisodes consultés sont conservés jusqu’à purge et une très grande fiche série est décodée en mémoire.
- Pas de validation sur fournisseur réel, matériel ARM64, télécommande ou très gros guide. Tester le focus après défilement et retour, les changements de chaîne, l’authentification, les pistes, la reprise, la perte réseau et le démarrage hors ligne avant distribution.

## Vérification dans l’environnement de développement

Le réseau et certaines opérations ZipFS de Java sont restreints sur le poste de création. Le script optionnel tools/windows-zipfs.gradle sert uniquement à la vérification locale de platformDebug sous ces contraintes. Il lance le processeur Room depuis les stubs KAPT puis javac via l’API du compilateur, en traitant séparément le refus d’accès à la fermeture des archives. Il écrit dans app/build/verified. La tâche de traitement d’annotations des tests, sans processeur nécessaire, est exclue dans ce mode. Les tests JUnit sont exécutés. Pour un environnement Android Studio ordinaire, utiliser les commandes standard ci-dessus.

Les tests JVM couvrent Xtream, M3U, XMLTV, les favoris, l’historique, la reprise et l’isolation des profils du dépôt de lecture. Ils ne remplacent pas les tests instrumentés Room, Keystore et Android TV.



## WaxyStreamFree

Depuis l’accueil, ouvrez Réglages sous WaxyStreamFree pour tester et enregistrer une adresse HTTPS. Aucun site ou contenu n’est fourni. Utilisez uniquement des contenus autorisés.

Flèches et OK déplacent le curseur et sélectionnent un lien. Retour quitte la vidéo ou revient à l’accueil. Deux retours rapprochés ferment un onglet secondaire. Le bouton Mettre à jour ouvre le canal stable.

Navigation inspirée de [TV Bro](https://github.com/truefedex/tv-bro/tree/56f86b6abe203297656136e5cf6362b20c8d597c). [Licence BSD 3 clauses](app/src/main/assets/BSD-3-Clause.txt).
