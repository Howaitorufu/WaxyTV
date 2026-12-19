# Synchronisation et canal stable

```text
LOCAL FIRST
BUILD LOCAL
SIGN LOCAL
TEST LOCAL
ARCHIVE LOCAL
PUIS PUBLICATION GITHUB
```

La référence est `F:\IPTV\Source\WaxyTV`, branche `main`. GitHub synchronise le code validé et distribue l’APK exacte après accord explicite du propriétaire. Toute archive incomplète bloque même le push.

Certificat SHA-256 permanent de WaxyTV (fr.waxy.iptv, minSdk 23)
`ca52440ac592f7ddc50fff8afe238b92c0585eddcccb58c5b4d2ab841f6b0248`

1. Exiger tous les contrôles de [Publication.MD](Publication.MD), un versionCode supérieur et la validation enregistrée. Vérifier le diff, les exclusions et la concordance du commit, du snapshot et du SHA approuvé. Envoyer main sur Howaitorufu/WaxyTV. Lors de la transition, vérifier que le nouveau stable.yml manuel est bien sur main avant de pousser le tag libre vX.Y.Z sur ce commit.
2. Créer une nouvelle Release publique **WaxyTV vX.Y.Z** avec les notes archivées. Juste avant upload, recalculer SHA-256 et taille de APK/WaxyTV.vX.Y.Z.apk et comparer à la validation. Envoyer ce fichier tel quel. Conserver toutes les Releases, tags et assets antérieurs.
3. Relire la Release par API et archiver la réponse dans Metadata/github-release.json. Retélécharger sans authentification depuis le vrai `browser_download_url`. Comparer les octets, SHA-256 local, digest GitHub si fourni, SHA téléchargé et les trois tailles. Vérifier signature et versions. Tout écart signifie **publication échouée** et bloque Pages.
4. Finaliser Metadata/latest.json avec cette URL exacte et les valeurs vérifiées. Dans Actions, lancer le workflow Pages sur main et fournir le JSON compact complet dans manifest. Actions ne compile ni ne signe l’APK officielle. Les tests vidéo peuvent utiliser une build debug.
5. Relire https://howaitorufu.github.io/WaxyTV/latest.json puis télécharger publiquement son apkUrl et refaire les contrôles. Vérifier la disponibilité de la version précédente. Fournir les liens permanents de la Release et de l’APK. En cas d’incident de distribution, réutiliser le fichier validé sans recompilation. Toute correction applicative publiée reçoit une nouvelle version.
