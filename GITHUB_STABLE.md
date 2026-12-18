# Configuration GitHub Stable — WaxyTV

La procédure opérationnelle de publication est centralisée dans [Publication.MD](Publication.MD).

Ce fichier décrit uniquement la configuration permanente du dépôt.

## GitHub Pages

Le canal Stable est publié à :

```text
https://howaitorufu.github.io/WaxyTV/latest.json
```

Dans **Settings → Pages**, utiliser **GitHub Actions** comme source.

Le site Pages de ce dépôt est réservé au manifeste de mise à jour.

## Environment de signature

Environment :

```text
stable-signing
```

Secrets requis :

- `WAXY_KEYSTORE_BASE64`
- `WAXY_KEYSTORE_PASSWORD`
- `WAXY_KEY_ALIAS`
- `WAXY_KEY_PASSWORD`

Variable requise :

- `WAXY_CERT_SHA256`

Empreinte de certificat attendue :

```text
ca52440ac592f7ddc50fff8afe238b92c0585eddcccb58c5b4d2ab841f6b0248
```

Ne jamais stocker le keystore, son Base64 ou ses mots de passe dans le dépôt.

## Permissions Actions

Le job de build/signature a besoin au minimum de la lecture du dépôt et de l’accès à l’environment `stable-signing`.

Le job de publication doit disposer selon ses actions de :

- `contents: write` pour la Release ;
- `actions: read` pour récupérer l’artifact signé ;
- `pages: write` pour Pages ;
- `id-token: write` pour le déploiement Pages.

Ajouter `pull-requests: read` uniquement si le workflow interroge réellement une PR. Le pipeline générique ne doit pas dépendre d’un numéro de PR particulier.

## Architecture durable

Conserver deux étapes indépendantes :

1. `build` : tests, compilation, zipalign, signature, vérification, artifact ;
2. `publish` : téléchargement de l’artifact, Release, manifeste, Pages et vérification publique.

Une panne de publication ne doit pas refaire le build.

Les workflows temporaires créés pour réparer une version particulière doivent être supprimés après résolution.

## Releases

Chaque version possède sa propre Release publique. Ne jamais supprimer les anciennes Releases uniquement pour « nettoyer » le dépôt.

Après upload d’un APK, lire le vrai `browser_download_url` retourné par GitHub et l’utiliser dans `latest.json`.

Voir [Publication.MD](Publication.MD) pour la checklist complète.
