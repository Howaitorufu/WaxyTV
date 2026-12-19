# Publication de WaxyTV

```text
LOCAL FIRST
BUILD LOCAL
SIGN LOCAL
TEST LOCAL
ARCHIVE LOCAL
PUIS PUBLICATION GITHUB
```

La référence est `F:\IPTV\Source\WaxyTV`, branche `main`. GitHub synchronise le code validé et distribue l’APK exacte après accord explicite du propriétaire. Toute archive incomplète bloque même le push.

## Préparation hors ligne après inventaire de GitHub

1. Vérifier la dernière stable et la disponibilité du tag. Modifier le code local, augmenter versionName et versionCode dans app/build.gradle, actualiser README et RELEASE_NOTES.md en français avec une puce par ligne. Inspecter le diff et créer le commit local à publier. Partir d’un arbre propre.
2. Exécuter `rtk proxy .\gradlew.bat :app:testMedia3ReleaseUnitTest -PlocalDesignStore=true`, vérifier les migrations, puis `rtk proxy .\gradlew.bat :app:assembleMedia3Release -PlocalDesignStore=true`. Utiliser JDK 17 et les Android Build Tools. Aligner avec zipalign avant signature. Signer localement avec apksigner et `F:\IPTV\Signing\waxy-release.p12`, saisie interactive, v1/v2 activées. Ne jamais modifier la clé ni stocker de mot de passe.
3. Vérifier avec `apksigner verify --verbose --print-certs` et `aapt dump badging`. Exiger WaxyTV, fr.waxy.iptv, minSdk 23, versions prévues, certificat de [GITHUB_STABLE.md](GITHUB_STABLE.md), signatures v1 et v2. Calculer SHA-256 et taille.
4. Archiver dans `F:\IPTV\Releases\vX.Y.Z` avant tout envoi. Chaque élément suivant est obligatoire.

| Chemin | Contenu |
|---|---|
| Source/ | git archive du commit local exact après contrôle des exclusions et secrets, sans .git |
| APK/WaxyTV.vX.Y.Z.apk | fichier signé immuable |
| Metadata/apk-info.txt | sorties des vérifications, taille et empreintes |
| Metadata/github-release.json | projet local marqué comme tel avec titre, tag, commit, asset, taille et SHA |
| Metadata/latest.json | projet local avec versionName, versionCode, minSdk, sha256, size, releaseNotes, mandatory et apkUrl en attente |
| RELEASE_NOTES.md | notes du commit |
| SHA256.txt | SHA-256 du fichier signé et nom |
| build-info.txt | version, tag, commit et date, package, versionName, versionCode, minSdk, libellé, titre, tests et validation |

5. Tester cette APK archivée sur appareil, installation propre, lecture et mise à jour depuis la stable précédente avec conservation des données. Consigner appareil, résultats, date et SHA. Obtenir l’accord explicite du propriétaire sur ce SHA et ce commit. Toute modification invalide l’accord.
6. Appliquer [la procédure GitHub](GITHUB_STABLE.md). Sauvegarder les projets JSON avant de les compléter avec les réponses publiques. Ne jamais inventer une URL d’asset.
