# Commandes

Cette page décrit le lecteur de l'application Android native.

## Boutons disponibles

| Console | Commandes tactiles |
|---|---|
| Game Boy et Game Boy Color | Croix directionnelle, A, B, Start et Select |
| Game Boy Advance | Les mêmes commandes, avec L et R |
| Nintendo DS | Croix, A, B, X et Y en losange, L, R, Start, Select et l'écran du bas tactile |
| Nintendo 64 | Stick analogique, croix, A, B, les quatre boutons C, Z, L, R et Start |

La croix prend en charge le glissement et les diagonales. Les boutons sont relâchés quand le lecteur est fermé ou que l'application passe en arrière-plan.

En Nintendo DS, l'écran du bas de l'image répond au doigt comme le stylet : un doigt le touche pendant qu'un autre tient la croix ou un bouton. Le toucher est relâché quand le jeu est en pause ou que les commandes sont déplacées. Une manette Android envoie aussi X et Y. Un skin `.deltaskin` de DS, choisi dans **Paramètres → Interface**, remplace ces commandes : son écran tactile répond au doigt de la même façon.

En Nintendo 64, le stick suit le doigt : plus il s'éloigne du centre, plus le stick s'incline, et l'inclinaison est complète un peu avant le bord de l'anneau. Un doigt posé dessus peut en sortir sans le lâcher ; il revient au centre quand on le lève. En glissant d'un bouton C à son voisin, on appuie un instant sur les deux. Les commandes de cette console ont leur propre disposition : les déplacer ne change rien aux autres consoles.

En portrait, le bouton **Menu** est au centre d'une rangée au-dessus des autres commandes : seul en Game Boy, entre L et R sur les autres consoles.

En paysage, la disposition suit les overlays tactiles de RetroArch : la croix et A/B, plus grands, sont un peu sous le milieu des colonnes à gauche et à droite de l'image, là où reposent les pouces, B plus bas et à gauche de A ; L et R dans les coins du haut ; Select et Start sous l'image ; le bouton **Menu** dans le coin en bas à droite. Le centre reste à l'image, qui s'arrête aux colonnes. La taille réglée dans **Paramètres → Interface** élargit ou resserre les colonnes.

En Nintendo 64, chaque colonne porte deux commandes : la croix au-dessus du stick à gauche, les boutons C au-dessus de A/B à droite. En portrait, le stick et A/B sont en haut, la croix et les boutons C en dessous. Z et L sont dans le coin en haut à gauche, R en haut à droite. Un skin `.deltaskin` de Nintendo 64, choisi dans **Paramètres → Interface**, remplace ces commandes.

Avec ces commandes, le bandeau n'a pas de **⋮** : il ne revient qu'avec un skin qui n'a pas son propre bouton menu. Le bandeau donne le nom du jeu, sans l'extension du fichier ni les mentions de région ou de version (« Dragon Warrior III (USA).gbc » devient « Dragon Warrior III »).

## Réglages actuels

Ouvrez **Paramètres → Interface** :

- **Retour haptique** : vibration à la pression ;
- **Vibration de la cartouche** : le téléphone vibre avec les jeux équipés d'un moteur ;
- **Taille des commandes** : de 80 à 115 % ;
- **Espacement vertical** : de 20 à 80 dp ;
- **Style des boutons** : Classique ou Contraste élevé ;
- **Réinitialiser les commandes** : retour aux réglages par défaut.

Les réglages sont conservés sur Android.

## Capteurs de la cartouche

Certaines cartouches contiennent un capteur. Le téléphone le remplace par le sien pendant la partie :

| Jeux | Capteur de la cartouche | Capteur du téléphone |
|---|---|---|
| WarioWare: Twisted! | Gyroscope | Gyroscope : tournez le téléphone dans le plan de l'écran |
| Yoshi Topsy-Turvy, Koro Koro Puzzle, cartouches Game Boy MBC7 (Kirby Tilt 'n' Tumble) | Inclinaison | Accéléromètre : penchez le téléphone ; les axes suivent l'orientation de l'écran |
| Boktai 1 à 3 | Capteur solaire | Capteur de lumière, ou niveau de soleil manuel |

Dans **Paramètres → Interface → Capteurs de la cartouche** :

- **Capteurs du téléphone** : active ou coupe les trois capteurs ;
- **Soleil automatique (Boktai)** : le capteur de lumière règle le soleil. Comme sur la vraie cartouche, il faut la lumière du jour : l'éclairage d'une pièce ne donne rien ;
- **Soleil (Boktai)** : niveau manuel de 0 à 100 %, utilisé quand le soleil automatique est coupé ou que le téléphone n'a pas de capteur de lumière.

Comme sur la console, l'inclinaison a pour repère la gravité : posé à plat, le téléphone est au repos. Il n'y a pas encore de recentrage sur la position de jeu. Les profils avancés ne sont pas proposés. Le menu du jeu donne accès aux états, à l'avance rapide, à la capture d'écran, aux codes de triche, à RetroAchievements, au déplacement des boutons et aux paramètres.

## Manettes et skins

Le lecteur accepte les touches et axes des manettes Android avec un mappage par défaut. L'utilisation d'une manette masque les commandes tactiles ; toucher l'écran les réaffiche. Aucun éditeur complet de mappage n'est annoncé.

En Nintendo 64, les boutons de la manette suivent leur place, et ses deux sticks restent analogiques :

| Nintendo 64 | Manette Android |
|---|---|
| Stick | Stick gauche |
| Croix | Croix |
| A et B | Bouton du bas (A) et bouton de gauche (X) |
| Z, L et R | Gâchette gauche, L1 et R1 |
| Boutons C | Stick droit ; ou Select (haut), bouton de droite B (bas), bouton du haut Y (gauche), gâchette droite (droite) |
| Start | Start |

L'import, la sélection et le rendu portrait des skins `.deltaskin` sont intégrés. Voir [Skins de contrôleur](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Skins-de-controleur.md).

## Avance rapide

Dans la version qui suivra la 1.3.0, le jeu peut aller jusqu'à quatre fois plus vite. Pour lancer ou arrêter l'avance rapide :

- touchez **»** dans la barre du lecteur ;
- ou ouvrez le menu du jeu et touchez l'interrupteur **Avance rapide** ;
- ou cliquez le stick droit d'une manette, sauf en Nintendo 64, où les jeux se servent de ce clic.

La vitesse atteinte s'affiche sur l'image, par exemple **» ×3,5**. Elle dépend du téléphone et du jeu : si une image demande trop de calcul, le jeu garde sa vitesse normale. Le son garde sa hauteur, mais il en manque des morceaux.

L'avance rapide s'arrête quand vous ouvrez un autre jeu. Elle n'existe pas pour deux jeux reliés par câble link.

Le retour arrière de la bêta n'est pas repris dans l'application native, au choix du propriétaire.

## Pause

La pause automatique est fixe : le jeu et le son sont suspendus en arrière-plan et pendant l'ouverture du panneau de jeu. Elle n'est pas désactivable dans les paramètres. Abaisser le volet des notifications met aussi le jeu en pause.

## Notifications du téléphone

**Paramètres → Général → Notifications** propose **Ne pas déranger pendant le jeu** (après la version 1.3.0), désactivé par défaut. Tant que le jeu est à l'écran, le téléphone passe en mode « Ne pas déranger », puis redevient comme avant.

1. Activez le réglage : la page d'Android s'ouvre.
2. Autorisez-y RavenEmu, puis revenez dans l'application.

Les exceptions de ce mode (alarmes, appels autorisés) et l'affichage des bannières se choisissent dans les réglages d'Android. Si votre mode coupe aussi les sons multimédias, RavenEmu ne l'active pas, car le jeu serait muet.

Source : [réglages](https://github.com/GhostPunishR/RavenEmu/blob/main/android/src/main/java/com/ravenemu/app/ui/settings/PlaybackSettingsActivity.java).
