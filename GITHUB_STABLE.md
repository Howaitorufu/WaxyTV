# Publier WaxyTV sur le canal Stable

Travailler à la racine du dépôt Howaitorufu/WaxyTV sur main. Consulter [les consignes](AGENTS.md) avant chaque publication.

- [Dépôt public prévu](https://github.com/Howaitorufu/WaxyTV)
- [Manifeste Stable](https://howaitorufu.github.io/WaxyTV/latest.json)
- [APK de la dernière Release](https://github.com/Howaitorufu/WaxyTV/releases/latest/download/WaxyTV-latest.apk)
- [Workflow WaxyTV - Stable](.github/workflows/stable.yml)

## 1. Créer le dépôt et protéger la signature

1. Créer le dépôt public **Howaitorufu/WaxyTV** s’il n’existe pas. Pour une première importation Git depuis l’archive, créer un dépôt vide. S’il contient déjà du code, intégrer les fichiers dans une branche de travail et examiner les différences. Ne pas forcer le push.
2. Dans Settings → Actions → General, autoriser GitHub Actions et les actions GitHub utilisées par le workflow. Vérifier que les règles de l’organisation permettent au workflow de demander la permission contents: write pour les Releases et pages: write avec id-token: write pour Pages.
3. Dans Settings → Pages → Build and deployment → Source, choisir **GitHub Actions**. Aucun dossier docs ou branche gh-pages n’est requis. Le job pages déploie uniquement latest.json via un artefact séparé. Ce déploiement remplace le site Pages du dépôt. Ne pas y héberger simultanément un autre site.
4. Dans Settings → Environments, créer **stable-signing**. Limiter les déploiements aux tags de publication, par exemple v*.*.*. Dans l’environnement **github-pages**, autoriser aussi ces tags si des règles de déploiement sont définies. Une approbation manuelle de stable-signing est recommandée si plusieurs personnes modifient le dépôt.
5. Dans Settings → Rules → Rulesets, protéger la création, la modification et la suppression des tags v*. Restreindre la publication aux responsables. Relire le workflow et les scripts avant chaque tag, car ils ont accès à la chaîne de signature. Ne pas exécuter ce workflow sur les contributions externes.

## 2. Créer une fois la clé de production

La 0.4.0 et la 0.5.0 locale de test utilisent un certificat de débogage. Une première version officielle avec une nouvelle clé ne s’installera pas par-dessus ces builds. **Aucune désinstallation automatique n’est réalisée.** La désinstallation manuelle efface les données locales. Préparer la transition sur un appareil d’essai avant de migrer les profils. Après la première Release officielle, garder exactement le même certificat pour chaque version.

Si une clé officielle existe déjà, la réutiliser. Sinon, exécuter les commandes suivantes dans PowerShell avec un JDK 17. Le chemin doit rester hors de tout dépôt Git et hors des dossiers partagés.

```powershell
$vault = Join-Path $HOME 'WaxySigning'
New-Item -ItemType Directory -Force -Path $vault | Out-Null
$key = Join-Path $vault 'waxy-release.p12'
if (Test-Path -LiteralPath $key) { throw 'Clé déjà présente. Ne pas la remplacer.' }
rtk proxy keytool -genkeypair -storetype PKCS12 -keystore $key -alias waxy-release -keyalg RSA -keysize 4096 -validity 12000 -dname "CN=WaxyTV"
rtk proxy keytool -list -v -keystore $key -alias waxy-release
```

Saisir le mot de passe à l’invite. Conserver deux sauvegardes chiffrées séparées de la clé et placer son mot de passe dans un gestionnaire de mots de passe. Relever l’empreinte publique SHA-256 du certificat, différente du SHA-256 de l’APK.

## 3. Secrets et empreinte à configurer

Dans Settings → Environments → stable-signing, créer les quatre **Environment secrets** suivants. On peut aussi utiliser des secrets Actions du dépôt, mais l’environnement protégé est préférable.

| Nom | Valeur |
|---|---|
| WAXY_KEYSTORE_BASE64 | Contenu binaire du fichier .p12 encodé en Base64 sur une ligne |
| WAXY_KEYSTORE_PASSWORD | Mot de passe du keystore |
| WAXY_KEY_ALIAS | waxy-release ou alias exact de la clé existante |
| WAXY_KEY_PASSWORD | Mot de passe de la clé. Avec la commande PKCS12 ci-dessus, utiliser le même que celui du keystore. |

Créer aussi la **variable** WAXY_CERT_SHA256 dans ce même environnement avec les 64 caractères hexadécimaux de l’empreinte du certificat. Les deux-points sont acceptés. Cette variable est publique par nature. Le workflow refuse une signature différente, une empreinte manquante ou la clé de test historique.

Pour transférer le Base64 sans l’imprimer ni le conserver dans un fichier, GitHub CLI authentifié peut lire l’entrée standard. Cette commande remplit uniquement le premier secret. Elle nécessite le fichier du paragraphe précédent et l’accès administrateur à l’environnement.

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes($key)) | rtk proxy gh secret set WAXY_KEYSTORE_BASE64 --env stable-signing --repo Howaitorufu/WaxyTV
```

Le Base64 n’est pas un chiffrement. Ne jamais le coller dans le code ou les journaux. Le workflow reconstruit la clé dans RUNNER_TEMP avec des droits restreints, la supprime par trap et prévoit une seconde suppression avec always(). Les mots de passe sont lus via les variables d’environnement d’apksigner. Le jeton temporaire github.token sert exclusivement à GitHub CLI sur le runner.

## 4. Validation locale avant publication

Lancer WaxyTV - Stable sur main avec la case de publication décochée. Cette exécution signe et vérifie la version puis conserve uniquement l’APK pendant un jour dans les artefacts Actions. Elle ne modifie ni les Releases ni Pages.

Depuis la racine du projet, exécuter `rtk proxy pwsh -File tools/import-test-apk.ps1 -RunId NUMERO -Sha256 EMPREINTE` avec le numéro de l’exécution et le SHA-256 de l’APK indiqué par le workflow. Avec le ZIP déjà téléchargé, remplacer `-RunId NUMERO` par `-Archive chemin.zip`. Vérifier le fichier local dans dist et le tester avant de créer le tag. Une signature de production permet une mise à niveau depuis la stable précédente, mais une version de test de code supérieur peut empêcher un retour direct en arrière.

## Publication officielle

Avant tout push, relire la liste des fichiers indexés et vérifier que .github/workflows/stable.yml est inclus. Exécuter ces commandes dans un clone synchronisé avec origin/main.

```powershell
rtk git add AGENTS.md .github .gitattributes .gitignore app/src app/build.gradle gradle gradlew gradlew.bat gradle.properties settings.gradle tools build-tv.ps1 stable-channel.txt README.md RELEASE_NOTES.md GITHUB_STABLE.md STABILISATION.md
rtk git diff --cached --name-only
rtk git diff --cached --check
```

Après examen et configuration des secrets, publier le commit puis le tag.

```powershell
rtk git commit -m "WaxyTV v0.5.1"
rtk git push -u origin main
rtk git tag -a v0.5.1 -m "WaxyTV v0.5.1"
rtk git push origin v0.5.1
```

Dans Actions, suivre **WaxyTV - Stable**. Le job release exécute les tests JVM release, compile le projet media3Release avec stockage local, valide le minimum API 23, aligne et signe l’APK. Le script tools/prepare_update.py extrait les versions avec aapt, vérifie le certificat avec apksigner, calcule taille et SHA-256 et écrit les deux fichiers publics. Le tag doit correspondre à versionName. La dernière Release sert de garde contre une diminution du versionCode.

La Release contient le fichier fixe **WaxyTV-latest.apk**. GitHub ajoute aussi ses archives automatiques de sources pour le tag. Le job pages ne reçoit que le manifeste. Pour préserver chaque téléchargement, publier un nouveau tag pour modifier l’APK. Pendant la propagation de Pages, un décalage entre les deux fichiers provoquera un rejet par les contrôles d’intégrité. Refaire une vérification une fois les deux ressources disponibles.

## 5. Versions suivantes

1. Dans app/build.gradle, augmenter impérativement versionCode et mettre à jour versionName. Exemple suivant, 13 et 0.5.2. Garder minSdk 23.
2. Remplacer les lignes de RELEASE_NOTES.md. Chaque nouveauté tient sur une ligne commençant par un tiret et une espace. La même source alimente GitHub, le JSON et la fenêtre Android.
3. Tester et pousser le commit. Créer le tag correspondant, par exemple v0.5.2, puis le pousser. Le workflow réutilise le nom d’asset fixe.
4. Vérifier en navigation privée que le manifeste et l’APK sont publics. Comparer le SHA-256 du téléchargement au champ sha256. Contrôler que l’empreinte de signature est toujours WAXY_CERT_SHA256.
5. Tester depuis une version officielle antérieure. La 0.4.0 ne possède pas encore le système de mise à jour. Pour tester intégralement le premier passage automatique, installer la première Release officielle puis publier une version de code supérieur avec la même clé.

## 6. Reproduction locale

Sur le poste de création, le script build-tv.ps1 -CleanBuild vérifie le build **de test** et place les fichiers dans le dossier update du parent dist. Ils portent le même nom que les fichiers publics mais leur signature et leur empreinte APK diffèrent de la production. **Ne jamais publier ces fichiers de test comme première Release officielle.** Le workflow régénère tout à partir de l’APK signé de production.

Pour préparer localement une publication déjà signée, renseigner la variable publique WAXY_CERT_SHA256 et utiliser Python 3 avec les Android Build Tools. Utiliser un dossier de sortie distinct des fichiers de test.

```powershell
rtk proxy python tools/prepare_update.py chemin/vers/release-signee.apk --tools "$env:LOCALAPPDATA/Android/Sdk/build-tools/36.0.0" --tag v0.5.1 --out dist/update
```

## Références officielles

La publication utilise les [workflows personnalisés GitHub Pages](https://docs.github.com/en/pages/getting-started-with-github-pages/using-custom-workflows-with-github-pages), les [secrets GitHub Actions](https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/use-secrets) et les commandes [gh release create](https://cli.github.com/manual/gh_release_create) et [gh release edit](https://cli.github.com/manual/gh_release_edit). Les vérifications Android s’appuient sur [apksigner](https://developer.android.com/tools/apksigner), [PackageManager](https://developer.android.com/reference/android/content/pm/PackageManager), [SigningInfo](https://developer.android.com/reference/android/content/pm/SigningInfo) et [FileProvider](https://developer.android.com/reference/androidx/core/content/FileProvider).
