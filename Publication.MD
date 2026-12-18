# WaxyTV — Procédure officielle de publication

Ce document est la référence pour Codex et pour toute nouvelle Release WaxyTV.

## Identité immuable

- Nom installé : `WaxyTV`
- Package Android : `fr.waxy.iptv`
- `minSdk` : 23
- Release GitHub : `WaxyTV vX.Y.Z`
- Tag : `vX.Y.Z`
- `versionName` : `X.Y.Z`
- `versionCode` : strictement supérieur à la dernière Stable
- Exemple après 0.5.2 / 13 : 0.5.3 / 14

La version ne doit jamais être ajoutée au nom affiché sous l’icône.

## Signature de production

Toujours utiliser le même certificat de production.

Empreinte SHA-256 attendue :

```text
CA:52:44:0A:C5:92:F7:DD:C5:0F:FF:8A:FE:23:8B:92:C0:58:5E:DD:CC:CB:58:C5:B4:D2:AB:84:1F:6B:02:48
```

Sans séparateurs :

```text
ca52440ac592f7ddc50fff8afe238b92c0585eddcccb58c5b4d2ab841f6b0248
```

Environment GitHub : `stable-signing`

Secrets requis :

- `WAXY_KEYSTORE_BASE64`
- `WAXY_KEYSTORE_PASSWORD`
- `WAXY_KEY_ALIAS`
- `WAXY_KEY_PASSWORD`

Variable requise :

- `WAXY_CERT_SHA256`

Ne jamais écrire de mot de passe, de Base64 du keystore ou de clé privée dans Git, les logs ou les Releases.

La signature Stable doit conserver v1 + v2 pour la compatibilité Android/Fire TV ancienne.

## Pipeline obligatoire

La compilation et la publication doivent être séparées.

```text
build / test / sign / verify
            ↓
      artifact signé
            ↓
          publish
```

Le job de build doit produire une seule APK signée de référence et la conserver comme artifact Actions. Une erreur de Release ou de Pages ne doit jamais forcer une recompilation de cette APK.

Ne jamais coder en dur :

- un numéro de run Actions ;
- une branche de préparation d’une ancienne version ;
- une PR particulière ;
- `v0.5.2`, `v0.5.3`, etc. dans la logique générique.

La version doit être lue depuis `app/build.gradle` et/ou le tag.

## APK et asset GitHub

Nom local souhaité :

```text
WaxyTV vX.Y.Z.apk
```

Toujours mettre les chemins contenant des espaces entre guillemets.

Après upload, ne jamais deviner le nom public ni construire `apkUrl` à la main. GitHub a déjà normalisé `WaxyTV v0.5.2.apk` en `WaxyTV.v0.5.2.apk`.

Après publication :

1. relire la Release via l’API GitHub ;
2. identifier l’unique asset APK ;
3. récupérer son vrai `name` ;
4. récupérer son vrai `browser_download_url` ;
5. utiliser exactement cette URL dans `latest.json`.

## latest.json

Le manifeste Stable public est :

```text
https://howaitorufu.github.io/WaxyTV/latest.json
```

Il doit contenir au minimum :

```json
{
  "versionCode": 14,
  "versionName": "0.5.3",
  "minSdk": 23,
  "apkUrl": "URL PUBLIQUE RÉELLE RETOURNÉE PAR GITHUB",
  "sha256": "SHA256 DE L'APK PUBLIQUE",
  "size": 12345678,
  "releaseNotes": [],
  "mandatory": false
}
```

Le SHA-256 et la taille doivent être calculés sur l’APK signée qui sera réellement publiée.

## Contrôles avant publication

Vérifier obligatoirement :

- tests JVM Release ;
- compilation `media3Release` ;
- package `fr.waxy.iptv` ;
- nom installé `WaxyTV` ;
- versionName/tag cohérents ;
- versionCode supérieur ;
- minSdk 23 ;
- APK zipalign valide ;
- signature v1 + v2 ;
- certificat identique à la Stable précédente ;
- certificat identique à `WAXY_CERT_SHA256` ;
- absence de signature debug.

Si une vérification échoue : ne pas publier.

## Publication

1. Construire, signer et vérifier l’APK.
2. Conserver cette APK comme artifact.
3. Créer la Release `WaxyTV vX.Y.Z`.
4. Uploader l’APK signée.
5. Relire la Release et récupérer le vrai `browser_download_url`.
6. Générer/corriger `latest.json` avec cette URL réelle.
7. Déployer uniquement `latest.json` sur GitHub Pages.
8. Télécharger publiquement l’APK via l’URL du manifeste.
9. Recalculer SHA-256 et taille sur ce téléchargement public.
10. Vérifier qu’ils correspondent au manifeste.

Ne déclarer la publication réussie qu’après ces contrôles publics.

## Mise à jour Android

Le contrôle interne de certificat doit comparer un SHA-256 calculé sur `Signature.toByteArray()`.

Ne pas utiliser `Signature.toCharsString()` comme identité cryptographique.

Sur API 28+, utiliser `SigningInfo.apkContentsSigners` avec un fallback réel vers les anciennes signatures. Sur API 23–27, utiliser les signatures historiques.

Refuser :

- mauvais package ;
- certificat réellement différent ;
- aucune signature exploitable ;
- versionCode inférieur ou identique ;
- APK corrompu.

## Test final obligatoire

Chaque nouvelle Stable doit être testée comme une vraie mise à jour :

```text
Stable N → Stable N+1
```

sans désinstaller l’application.

Vérifier :

- détection de la nouvelle version ;
- téléchargement ;
- SHA-256 ;
- taille ;
- certificat ;
- ouverture de l’installateur Android ;
- conservation des données après installation.

## Historique

Conserver les anciennes Releases publiques et leurs APK. Elles servent aux tests de migration et de mise à jour. Ne jamais remplacer silencieusement une ancienne version par une APK différente.
