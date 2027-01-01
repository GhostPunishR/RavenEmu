# Consoles et compatibilité

L'application utilise les moteurs de [RavenCore](https://github.com/GhostPunishR/RavenCore) : un seul pour la Game Boy Color et la Game Boy, un pour la Game Boy Advance, un pour la Nintendo DS et un pour la Nintendo 64, chargés comme cores Libretro et récupérés à une **révision épinglée** dans la [configuration du frontend](https://github.com/GhostPunishR/RavenEmu/blob/main/frontend/CMakeLists.txt).

Les possibilités d'un moteur dans RavenCore ne sont pas toutes exposées dans l'application. Les anciennes descriptions matérielles de l'ancienne application ne constituent pas une liste de fonctions disponibles dans ce lecteur.

## Consoles dans le lecteur Android

| Console | Import | Image native | Commandes |
|---|---|---|---|
| Game Boy | `.gb`, après validation | 160 × 144 | Croix, A/B, Start/Select |
| Game Boy Color | `.gbc` ou ROM couleur reconnue par en-tête | 160 × 144, couleur | Croix, A/B, Start/Select |
| Game Boy Advance | `.gba`, après validation | 240 × 160 | Les mêmes, plus L/R |
| Nintendo DS | `.nds`, après vérification de l'en-tête | 256 × 384, deux écrans | Croix, A/B/X/Y, L/R, Start/Select, écran tactile |
| Nintendo 64 | `.z64`, `.v64` et `.n64`, après vérification de l'en-tête | Affichée en 4/3 | Stick, croix, A/B, quatre boutons C, Z/L/R, Start |

Bibliothèque, rendu, audio et sauvegardes sont raccordés aux moteurs sur Android. La compatibilité et les performances restent à vérifier **jeu par jeu et appareil par appareil**, en particulier pour GBC, GBA, Nintendo DS et Nintendo 64.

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

Ces options sont prises en compte au lancement du jeu, sauf les couleurs, la disposition des écrans de la Nintendo DS et l'accessoire de la Nintendo 64, qui changent aussitôt. Elles ne concernent pas deux jeux reliés sur un même téléphone.

- **Jeux Game Boy en couleurs** : les jeux Game Boy tournent sur une Game Boy Color, qui les colore. Par défaut, ce sont les couleurs que sa boot ROM choisit pour chaque jeu (Pokémon Rouge en rouge, Bleu en bleu…) ; on peut aussi choisir le gris ou l'une des 12 combinaisons de touches que l'on tenait pendant le logo de la console.
- **Game Boy Color d'une Game Boy Advance** : la GBC intégrée à une Game Boy Advance. Des jeux comme Zelda Oracle ou Shantae débloquent alors leurs bonus.
- **BIOS GBA** : celui de RavenCore (par défaut), ou le vrai BIOS de votre console, avec ou sans son animation de démarrage. Choisissez son fichier (16 Kio exactement) avec **Choisir le fichier du BIOS** : RavenEmu en garde une copie privée. Aucun BIOS n'est fourni. S'il manque, un message le dit au lancement et RavenCore utilise le sien.

- **Nintendo DS**, depuis la version 1.4.0 : la **disposition des écrans** (l'un au-dessus de l'autre, côte à côte, inversés, ou un seul écran) et la **langue de la console**, que suivent les jeux en plusieurs langues. La disposition change aussitôt, même en jeu ; un skin Delta garde la sienne. La langue vaut au lancement du jeu.
- **Nintendo 64** : l'accessoire de la manette. Le **Controller Pak**, par défaut, est la carte mémoire où certains jeux gardent leurs parties ; le **Rumble Pak** fait vibrer le téléphone ou la manette dans les jeux qui s'en servent. La manette n'en tient qu'un à la fois. Ce réglage change aussitôt, même en jeu : évitez d'en changer pendant qu'un jeu sauvegarde.

Un état ne se recharge que sur la console qui l'a pris : même mode (Game Boy, Game Boy Color ou GBC d'une GBA) et même BIOS. Les succès RetroAchievements gardent la console d'origine du jeu, quel que soit le matériel émulé ; ces options restent permises en Hardcore.

## Game Boy Advance

Le lecteur accepte jusqu'à 32 Mio, adapte les dimensions de l'image et affiche L/R. Le type de sauvegarde et l'horloge de cartouche sont détectés par RavenCore. Aucun fichier BIOS n'est nécessaire : le vrai BIOS reste facultatif (voir ci-dessus).

Une ROM acceptée et un build réussi ne garantissent pas une partie jouable ou une performance suffisante.

## Nintendo DS

La Nintendo DS est **à essayer**, depuis RavenEmu 1.2.0. Le lecteur accepte jusqu'à 512 Mio. RavenCore vérifie l'en-tête de la cartouche (somme de contrôle, emplacement des programmes des deux processeurs) ; une ROM dont la zone sécurisée est encore chiffrée est refusée. Aucun BIOS ni firmware n'est nécessaire, ni accepté : RavenCore démarre le jeu directement.

Par défaut, les deux écrans sont affichés l'un au-dessus de l'autre. L'écran du bas est tactile : touchez-le du doigt, pendant qu'un autre doigt tient la croix si besoin. Le jeu reçoit le français comme langue de la console. Depuis la version 1.4.0, la disposition et la langue se choisissent dans **Paramètres → Console → Nintendo DS** ; côte à côte, les écrans sont plus grands en paysage, et l'écran tactile suit l'écran du bas où qu'il soit.

Les skins `.deltaskin` de DS sont acceptés : voir [Skins de contrôleur](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Skins-de-controleur.md). Les succès RetroAchievements des jeux DS aussi : voir [RetroAchievements](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/RetroAchievements.md).

Pas encore pour la Nintendo DS : le micro, la fermeture de la console, le câble link et le jeu sans fil. Un état instantané pèse environ 8 Mo.

## Nintendo 64

La Nintendo 64 est **à essayer**, depuis RavenEmu 1.3.0. **Sa vitesse n'a pas encore été mesurée sur téléphone.** Des ralentissements restent possibles, surtout quand un jeu dessine beaucoup.

- Le lecteur accepte les cartouches jusqu'à 64 Mio, dans les trois ordres d'octets en circulation (`.z64`, `.v64`, `.n64`). L'ordre est reconnu d'après le contenu du fichier, pas d'après son extension.
- Aucun BIOS n'est nécessaire, ni accepté : RavenCore démarre le jeu directement. L'Expansion Pak est présent.
- L'image remplit un cadre 4/3, comme sur un téléviseur.
- Une sauvegarde réunit la puce de la cartouche et les Controller Paks. Elle fait toujours 264 224 octets : un fichier d'un autre émulateur, organisé autrement, n'est pas relu correctement.
- Un état instantané pèse environ 12 Mo. Les images préventives (réglage de latence) sont donc coupées pour cette console, et un message le dit.
- Les codes GameShark, les succès RetroAchievements et les [skins](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Skins-de-controleur.md) `.deltaskin` de Nintendo 64 sont acceptés.

Pas encore pour la Nintendo 64 : les disques du 64DD, le Transfer Pak (Pokémon Stadium), le micro (Hey You, Pikachu!), le choix de la puce de sauvegarde quand le moteur se trompe, et plusieurs manettes.

## Fonctions à ne pas confondre

- Le câble link relie deux jeux du même téléphone ([Jouer à deux](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Jouer-a-deux.md)) ; le câble entre deux téléphones n'est pas encore dans l'application native. L'infrarouge et l'adaptateur sans fil ne sont pas raccordés.
- Les skins `.deltaskin`, en portrait et en paysage, sont intégrés et restent à valider sur appareil ; les commandes tactiles se déplacent librement depuis le menu du jeu.
- [RetroAchievements](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/RetroAchievements.md) fonctionne en Softcore dans l'intégration, avec validation réelle des déblocages encore nécessaire. Hardcore est désactivé.

## Résultats par jeu

La [matrice de compatibilité](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Compatibilite-des-jeux.md) rassemble les résultats reproductibles pour une ROM exacte, un commit et un appareil. Aucun résultat ne doit être extrapolé depuis l'ancienne application ou depuis la dernière branche de RavenCore sans tester la révision réellement livrée.
