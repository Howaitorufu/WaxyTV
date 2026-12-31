# WaxyTV Windows x64

## Version locale 0.5.25

Dans WaxyStreamFree, ouvrez la gestion des sites puis Sites suggérés. Sélectionnez une ligne pour voir son adresse et sa description. L’ajout laisse le démarrage inchangé.

[Administrer les suggestions](../SUGGESTIONS.md)

## Version 0.5.23 Windows x64

[Télécharger WaxyTV 0.5.23 pour Windows](https://github.com/Howaitorufu/WaxyTV/releases/download/v0.5.23-windows/WaxyTV.v0.5.23.exe)

Grilles virtualisées, affiches à la demande et cache du catalogue protégé par DPAPI. Actualisation manuelle ou après six heures. Direct par catégorie, épisodes précédent et suivant (Page précédente et Page suivante), avatars, espace Don séparé et préférences de navigation. Test autonome des médias avec Test.py <dossier> --media.

## Version locale 0.5.21

Les cartes Mon IPTV et WaxyStreamFree sont cliquables sur toute leur surface. Dans Mon IPTV, Accueil réunit les rubriques disponibles pour le profil. La barre de progression utilise les durées mesurées pendant les lectures. Le lecteur et le navigateur emploient des sélecteurs sombres. F6 permet de consulter et copier l’adresse du site.

Pour reconstruire avec les dépendances locales après une restauration NuGet, passer -Cache à Build.ps1 avec un répertoire contenant WebView2.exe signé par Microsoft et LGPL.txt. Choisir un répertoire de travail neuf. Le test se lance avec tools/Test.py depuis la racine du dépôt en indiquant le chemin windows/tools/Test.py.

F11 change de mode et Alt+F4 ferme la fenêtre. En mode fenêtre, faites glisser une zone libre ou le bord. La géométrie est conservée au retour en plein écran et à la fermeture.

Dans Mon IPTV, créez un profil Xtream, M3U distant ou fichier M3U local (liens HTTP et HTTPS). Conservez le fichier à son emplacement. Le menu Profils permet de modifier le compte et son avatar. Les réglages permettent de changer le format vidéo, le verrou parental et les animations.

Dans WaxyStreamFree, ajoutez chaque origine HTTPS dans Mes sites. F6 ou le bord inférieur révèle les commandes. Ctrl+W ferme un onglet secondaire, Précédent parcourt son historique. Les demandes de fenêtres sans geste utilisateur sont bloquées. Les redirections vers une autre origine nécessitent son ajout. Ne configurez que des sites fiables.

## Ancienne version

[Télécharger 0.5.19](https://github.com/Howaitorufu/WaxyTV/releases/download/v0.5.19-windows/WaxyTV.v0.5.19.exe) · [Manifeste](https://howaitorufu.github.io/WaxyTV/latest-windows.json)

Windows 10 et 11 x64. Lancer l’EXE puis utiliser le menu Démarrer. Le programme s’installe pour le compte courant. .NET et LibVLC sont inclus. Le programme d’installation Microsoft télécharge WebView2 si nécessaire. L’EXE ne possède pas de certificat Authenticode. Respecter les avertissements Windows. Contrôler le SHA-256 avec Get-FileHash et le comparer au champ sha256 du manifeste avant la première installation.

Dans Mon IPTV, saisir le serveur et les identifiants Xtream ou une URL M3U sans identifiant séparé. Privilégier HTTPS. XMLTV en texte clair non compressé, replay Xtream selon disponibilité et heure UTC. Utiliser uniquement des sources autorisées. Le profil actif stocke préférences, favoris, historique et reprise sous LocalAppData/WaxyTV/Data avec DPAPI. WebView2 conserve son propre profil. Le code parental est un verrou global au lancement, avec nouvelle saisie pour les paramètres, profils et navigateur. Il ne classe pas les programmes par âge.

Tabulation et Entrée permettent de naviguer. Dans le lecteur, F11 bascule le plein écran, Échap retourne au catalogue, Espace met en pause, les flèches horizontales déplacent la lecture, les verticales règlent le volume et M coupe le son. Pour les pistes et formats, déplacez la souris afin de faire apparaître la barre. Les sauts de 15 secondes nécessitent un flux repositionnable.

## Architecture et publication locale

WinForms .NET 10 x64, LibVLCSharp et WebView2. Compose Desktop a été écarté pour cette édition car les vues Android, le stockage et les accès vidéo demandent une adaptation spécifique. Les deux clients partagent les conventions de version et la distribution Pages. Le code Kotlin reste indépendant. Les règles de catalogue et de reprise pourront être vérifiées sur des jeux de données communs.

1. Depuis la racine, utiliser PowerShell 7, .NET SDK 10, Python avec imageio-ffmpeg, RTK et GitHub CLI. Ajuster les versions, les tests, les notes et les URL pour chaque édition. Exécuter `rtk proxy pwsh -File windows/tools/Build.ps1 -Work F:/IPTV/.tmp/windows-version` dans un dossier neuf. La clé privée CNG WaxyTV.Windows.Release.1 reste sous le compte de publication, non exportable. Ne pas la remplacer. Une perte nécessite une migration de confiance manuelle. Seule la clé publique est versionnée.
2. Exécuter `rtk proxy python windows/tools/Test.py F:/IPTV/.tmp/windows-version`. Les deux installations isolées créent des raccourcis de test, lancent le client et utilisent un profil temporaire. Vérifier également l’affichage. Garder le projet de manifeste dans le répertoire de travail jusqu’à validation. Contrôler les exclusions et créer le commit local.
3. Archiver par git archive le commit, les rapports, l’EXE, les notes, le manifeste et les empreintes dans Releases/Windows/vX.Y.Z. Vérifier selon Publication.MD. Après autorisation, pousser main, puis le tag dédié. Créer la Release avec --latest=false. Retélécharger l’EXE et comparer tous les octets avant Pages.
4. Déclencher windows-pages.yml sur main avec android_sha256 égal au SHA-256 des octets publics de latest.json. Vérifier le manifeste public et l’EXE depuis installerUrl. Vérifier que latest.json et la dernière Release Android sont inchangés.
