# Consoles et compatibilité

L'application utilise les moteurs de [RavenCore](https://github.com/GhostPunishR/RavenCore) : un seul pour la Game Boy Color et la Game Boy, un pour la Game Boy Advance et un pour la Nintendo DS, chargés comme cores Libretro et récupérés à une **révision épinglée** dans la [configuration du frontend](https://github.com/GhostPunishR/RavenEmu/blob/main/frontend/CMakeLists.txt).

Les possibilités d'un moteur dans RavenCore ne sont pas toutes exposées dans l'application. Les anciennes descriptions matérielles de l'ancienne application ne constituent pas une liste de fonctions disponibles dans ce lecteur.

## Consoles dans le lecteur Android

| Console | Import | Image native | Commandes |
|---|---|---|---|
| Game Boy | `.gb`, après validation | 160 × 144 | Croix, A/B, Start/Select |
| Game Boy Color | `.gbc` ou ROM couleur reconnue par en-tête | 160 × 144, couleur | Croix, A/B, Start/Select |
| Game Boy Advance | `.gba`, après validation | 240 × 160 | Les mêmes, plus L/R |
| Nintendo DS | `.nds`, après vérification de l'en-tête | 256 × 384, deux écrans | Croix, A/B/X/Y, L/R, Start/Select, écran tactile |

Bibliothèque, rendu, audio et sauvegardes sont raccordés aux moteurs sur Android. La compatibilité et les performances restent à vérifier **jeu par jeu et appareil par appareil**, en particulier pour GBC, GBA et Nintendo DS.

## Choix GB ou GBC

L'extension seule ne détermine pas le mode d'une cartouche GB/GBC. L'en-tête à l'octet `0x143` est interprété ainsi :

| Valeur | Mode choisi par cette application |
|---|---|
| `0x80` | Game Boy Color, cartouche compatible couleur |
| `0xC0` | Game Boy Color, cartouche exigeant la couleur |
| Autre | Game Boy monochrome |

Un `.gb` peut donc apparaître dans la page GBC. Les profils DMG vert et Pocket gris ne recolorent pas les jeux GBC.

Lors de la reclassification des anciennes importations de cette nouvelle version, la sauvegarde de cartouche reste associée au hash. Un état enregistré sur GB ne se recharge pas automatiquement sur GBC. Voir [Sauvegardes et états](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Sauvegardes-et-etats.md).

## Paramètres → Console

Ces options sont prises en compte au lancement du jeu, sauf les couleurs, qui changent aussitôt. Elles ne concernent pas deux jeux reliés sur un même téléphone.

- **Jeux Game Boy en couleurs** : les jeux Game Boy tournent sur une Game Boy Color, qui les colore. Par défaut, ce sont les couleurs que sa boot ROM choisit pour chaque jeu (Pokémon Rouge en rouge, Bleu en bleu…) ; on peut aussi choisir le gris ou l'une des 12 combinaisons de touches que l'on tenait pendant le logo de la console.
- **Game Boy Color d'une Game Boy Advance** : la GBC intégrée à une Game Boy Advance. Des jeux comme Zelda Oracle ou Shantae débloquent alors leurs bonus.
- **BIOS GBA** : celui de RavenCore (par défaut), ou le vrai BIOS de votre console, avec ou sans son animation de démarrage. Choisissez son fichier (16 Kio exactement) avec **Choisir le fichier du BIOS** : RavenEmu en garde une copie privée. Aucun BIOS n'est fourni. S'il manque, un message le dit au lancement et RavenCore utilise le sien.

Un état ne se recharge que sur la console qui l'a pris : même mode (Game Boy, Game Boy Color ou GBC d'une GBA) et même BIOS. Les succès RetroAchievements gardent la console d'origine du jeu, quel que soit le matériel émulé ; ces options restent permises en Hardcore.

## Game Boy Advance

Le lecteur accepte jusqu'à 32 Mio, adapte les dimensions de l'image et affiche L/R. Le type de sauvegarde et l'horloge de cartouche sont détectés par RavenCore. Aucun fichier BIOS n'est nécessaire : le vrai BIOS reste facultatif (voir ci-dessus).

Une ROM acceptée et un build réussi ne garantissent pas une partie jouable ou une performance suffisante.

## Nintendo DS

La Nintendo DS est **à essayer** : elle n'est pas encore dans une version publiée, seulement dans l'APK de développement. Le lecteur accepte jusqu'à 512 Mio. RavenCore vérifie l'en-tête de la cartouche (somme de contrôle, emplacement des programmes des deux processeurs) ; une ROM dont la zone sécurisée est encore chiffrée est refusée. Aucun BIOS ni firmware n'est nécessaire, ni accepté : RavenCore démarre le jeu directement.

Les deux écrans sont affichés l'un au-dessus de l'autre. L'écran du bas est tactile : touchez-le du doigt, pendant qu'un autre doigt tient la croix si besoin. Le jeu reçoit le français comme langue de la console.

Les skins `.deltaskin` de DS sont acceptés : voir [Skins de contrôleur](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Skins-de-controleur.md). Les succès RetroAchievements des jeux DS aussi : voir [RetroAchievements](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/RetroAchievements.md).

Pas encore pour la Nintendo DS : le choix de la disposition des écrans, le micro, la fermeture de la console, le câble link et le jeu sans fil. Un état instantané pèse environ 8 Mo.

## Fonctions à ne pas confondre

- Le câble link relie deux jeux du même téléphone ([Jouer à deux](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Jouer-a-deux.md)) ; le câble entre deux téléphones n'est pas encore dans l'application native. L'infrarouge et l'adaptateur sans fil ne sont pas raccordés.
- Les skins `.deltaskin`, en portrait et en paysage, sont intégrés et restent à valider sur appareil ; les commandes tactiles se déplacent librement depuis le menu du jeu.
- [RetroAchievements](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/RetroAchievements.md) fonctionne en Softcore dans l'intégration, avec validation réelle des déblocages encore nécessaire. Hardcore est désactivé.

## Résultats par jeu

La [matrice de compatibilité](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Compatibilite-des-jeux.md) rassemble les résultats reproductibles pour une ROM exacte, un commit et un appareil. Aucun résultat ne doit être extrapolé depuis l'ancienne application ou depuis la dernière branche de RavenCore sans tester la révision réellement livrée.
