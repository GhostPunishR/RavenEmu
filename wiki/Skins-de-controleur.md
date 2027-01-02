# Skins de contrôleur

RavenEmu intègre un gestionnaire de skins `.deltaskin` sur Android, dans **Paramètres > Interface**. Aucun skin tiers n'est fourni ; importez vos propres fichiers redistribuables ou autorisés.

## Fonctions intégrées

- Import d'une archive via le sélecteur Android, validation du manifeste et des chemins, limites de taille et stockage privé.
- Sélection d'un skin pour chaque console : Game Boy et Game Boy Color partagent la leur, la Game Boy Advance, la Nintendo DS et la Nintendo 64 ont chacune la sienne.
- Rendu des représentations portrait et paysage et des commandes, avec prise en charge des images et des PDF via l'adaptateur Android.
- Désélection et suppression ; repli sur les commandes natives si un skin ne peut plus être chargé.
- Un skin dont l'archive n'a pas l'image paysage s'importe quand même : les commandes natives le remplacent en paysage. L'image portrait reste obligatoire.

## Nintendo DS

Un skin Delta de DS place les deux écrans où il les dessine, l'un au-dessus de l'autre. Le skin entier est ajusté à l'écran du téléphone, calé en bas en portrait. S'il a une version bord à bord (« edge-to-edge »), elle est prise dès que les deux écrans y sont plus grands que dans sa version standard. Comme dans Delta, un skin DS qui a son propre bouton MENU prend tout l'écran, la place de la barre du lecteur comprise : son bouton MENU ouvre le menu du jeu, et le retour d'Android ramène à la bibliothèque. Depuis la version 1.4.1, il prend aussi la place de la barre d'état, des boutons de navigation et de l'encoche du téléphone : glissez le doigt depuis le bord de l'écran pour les revoir un instant. X, Y, L et R sont des boutons de la DS. Sa zone tactile est l'écran du bas : le doigt qui s'y pose fait le stylet jusqu'à ce qu'il se lève, même s'il glisse hors de la zone. Il est relevé quand le jeu se met en pause. Depuis la version 1.4.1, les boutons que le skin dessine à cheval sur l'écran du bas, souvent L et R, s'affichent en entier par-dessus le jeu. Dans la prochaine version, plus rien de la couleur du skin ne reste autour d'eux quand le jeu est sombre.

Un skin qui place les deux écrans côte à côte ou séparés les reçoit tout de même l'un au-dessus de l'autre, dans le cadre qui les entoure.

## Nintendo 64

Depuis RavenEmu 1.3.0. En portrait, le skin est en bas de l'écran et le jeu au-dessus, en 4/3 ; si le skin nomme lui-même la place de l'image, elle y va. La barre du lecteur reste affichée.

- Le stick suit le doigt qui s'y pose jusqu'à ce qu'il se lève, même s'il glisse sur un autre bouton. L'inclinaison est complète au bord de la zone que le skin donne au stick.
- L'image mobile du stick doit être un PDF, comme le reste du skin. Si elle manque, le stick répond quand même, avec une simple marque sous le doigt.
- A, B, Z, L, R, Start, la croix et les quatre boutons C sont reconnus. La console n'a pas de Select.
- Un skin dont l'archive n'a pas l'image paysage laisse la place aux commandes de RavenEmu quand le téléphone est tourné.

Un éditeur de skins n'est pas proposé ; les commandes tactiles natives, elles, se déplacent depuis le menu du jeu. Les archives et le rendu doivent être vérifiés sur appareil ; tous les skins conçus pour d'autres applications ne sont pas garantis compatibles. RavenEmu n'est ni affilié à Delta ni approuvé par ses auteurs.

Voir [Commandes](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Commandes.md) et le [code Android des skins](https://github.com/GhostPunishR/RavenEmu/tree/main/android/src/main/java/com/ravenemu/app/data/skins).
