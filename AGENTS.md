# Consignes WaxyTV

```text
LOCAL FIRST
BUILD LOCAL
SIGN LOCAL
TEST LOCAL
ARCHIVE LOCAL
PUIS PUBLICATION GITHUB
```

La référence est `F:\IPTV\Source\WaxyTV`, branche `main`. GitHub synchronise le code validé et distribue l’APK exacte après accord explicite du propriétaire. Toute archive incomplète bloque même le push.

- Travailler dans ce clone. Sous Windows, préfixer les commandes par `rtk` ou `rtk proxy`. Sources dans `app/src/`, scripts dans `tools/`.
- Préserver les modifications locales. Comparer les références distantes, les tags et les Releases avant toute synchronisation. Aucun push forcé.
- Suivre [Publication.MD](Publication.MD) puis [GITHUB_STABLE.md](GITHUB_STABLE.md). Une demande de préparation ne vaut jamais validation de l’APK.
- WaxyTV, `fr.waxy.iptv`, minSdk 23, certificat permanent. Incrémenter le correctif et le versionCode au-dessus de la dernière stable. Garder les anciennes Releases, leurs fichiers et leurs tags.
- Examiner diff, index et exclusions. Interdire APK debug, builds, archives, logs, clés, secrets, profils, listes IPTV et données personnelles dans Git. Aucun secret de signature dans Actions.
- Aucune recompilation pour réparer GitHub ou Pages. Tester la migration N → N+1 avec le fichier archivé avant validation.
