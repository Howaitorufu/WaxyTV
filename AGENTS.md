# Consignes WaxyTV

Travailler à la racine du projet Android. Le dépôt officiel est [Howaitorufu/WaxyTV](https://github.com/Howaitorufu/WaxyTV), branche `main`.

## Règles générales

- Sources Android : `app/src/`.
- Scripts : `tools/`.
- Ne jamais versionner builds, journaux, clés, secrets, listes IPTV, profils ou données personnelles.
- Ne jamais publier un APK debug.
- Package immuable : `fr.waxy.iptv`.
- Nom installé immuable : `WaxyTV`.
- Conserver le même certificat de production pour toutes les Stable.
- Conserver toutes les anciennes Releases publiques.

## Publication

La référence unique est [Publication.MD](Publication.MD). La configuration GitHub/signature est décrite dans [GITHUB_STABLE.md](GITHUB_STABLE.md).

Quand l’utilisateur demande de publier :

1. synchroniser `main` et vérifier la dernière Release ;
2. augmenter `versionName` et `versionCode` ;
3. mettre à jour `RELEASE_NOTES.md` et le README si nécessaire ;
4. lancer tests, compilation, signature et vérifications ;
5. conserver l’APK signée comme artifact avant toute publication ;
6. publier la Release sans recompiler l’APK ;
7. relire l’asset GitHub et utiliser son vrai `browser_download_url` dans `latest.json` ;
8. déployer GitHub Pages ;
9. télécharger publiquement l’APK depuis l’URL du manifeste et comparer taille + SHA-256 ;
10. tester une vraie mise à jour Stable N → N+1.

Ne jamais coder en dur un numéro de run, une PR, une branche temporaire ou une ancienne version dans le pipeline générique.

Ne déclarer la publication terminée qu’après validation de la Release, de l’APK publique et de `latest.json`.
