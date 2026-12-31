# Sites suggérés de WaxyStreamFree

Les clients Android et Windows à partir de la version 0.5.25 lisent [le catalogue public](https://howaitorufu.github.io/WaxyTV/waxystreamfree-sites.json). Le fichier initial est vide. Seules les adresses HTTPS approuvées pour diffusion publique ont leur place ici. Ne publiez aucun secret, identifiant de connexion, jeton, lien privé ou URL personnalisée.

## Modifier depuis GitHub

1. Sur la branche main, ouvrez [waxystreamfree-sites.json](https://github.com/Howaitorufu/WaxyTV/edit/main/waxystreamfree-sites.json). Modifiez uniquement ce fichier et actualisez updatedAt en UTC.
2. Enregistrez sur main ou faites fusionner la modification. Le workflow **Pages · Sites suggérés** se lance au changement du fichier. Pour réessayer, lancez ce workflow depuis Actions sur main.
3. Vérifiez le succès de verify et deploy puis consultez le catalogue public. Dans la gestion des sites, choisissez **Sites suggérés** puis **Actualiser les suggestions**.

GitHub Pages remplace le site entier à chaque déploiement. Le workflow récupère les deux manifestes publics et les recopie sans les réécrire. Un échec de récupération ou de validation arrête le déploiement. Les workflows de version conservent le catalogue de main. Une modification de liste ne nécessite ni compilation, ni tag, ni Release, ni nouveau numéro de version. Évitez les déploiements simultanés.

## Administrer en local avec PowerShell 7.5 ou supérieur

Depuis la racine du dépôt, affectez aux variables le nom et l’adresse HTTPS approuvés. Utilisez un identifiant durable choisi une fois ou omettez -Id lors de l’ajout pour le générer.

~~~powershell
./tools/Suggestions.ps1 List
./tools/Suggestions.ps1 Add -Id $id -Name $nom -Url $adresse -Description $texte -Category $categorie -Order 10
./tools/Suggestions.ps1 Edit -Id $id -Order 20 -Description ''
./tools/Suggestions.ps1 Disable -Id $id
./tools/Suggestions.ps1 Enable -Id $id
./tools/Suggestions.ps1 Remove -Id $id
./tools/Suggestions.ps1 Check
~~~

Ces opérations sont indépendantes. La validation précède le remplacement atomique local. Après relecture, pour une modification dédiée depuis main à jour sans autre commit en attente, publiez uniquement le catalogue.

~~~powershell
git diff -- waxystreamfree-sites.json
git add -- waxystreamfree-sites.json
git commit --only -m "Actualiser les sites suggérés" -- waxystreamfree-sites.json
git push origin main
~~~

## Format

- JSON UTF-8 sans BOM de 256 Kio maximum. Les trois propriétés obligatoires sont schemaVersion (entier 1), updatedAt (UTC au format YYYY-MM-DDTHH:mm:ssZ) et sites (tableau de 0 à 100 objets). Aucune propriété inconnue ou répétée.
- Chaque objet contient id (1 à 64 minuscules ASCII ou chiffres, tirets et caractères de soulignement admis après le premier caractère), name (60 caractères maximum), url (HTTPS, hôte ASCII, 2 048 caractères maximum), order (entier de 0 à 1 000 000) et enabled (booléen). Id et URL sont uniques, y compris pour les entrées désactivées.
- Les champs facultatifs description (300 caractères maximum) et category (60) sont omis lorsqu’ils sont vides. Les textes sont sans caractères de contrôle ni espaces de bord.
- Les lignes actives sont triées par ordre croissant puis identifiant. Conservez id en cas de renommage. Un tableau vide retire toutes les suggestions. Une erreur de lecture conserve le cache précédent.
- L’application lit le cache au lancement et vérifie le serveur si la dernière validation date d’au moins six heures. Elle renouvelle la vérification toutes les six heures et sur demande, avec ETag si disponible. Une suggestion n’est ouverte que sur action explicite. Une copie ajoutée dans Mes sites reste indépendante du catalogue, y compris son choix comme site de démarrage.
