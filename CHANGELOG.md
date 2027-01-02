# Journal des modifications de RavenEmu

## Non publié

- **Retirer un jeu de la bibliothèque** : un bouton **Retirer de la bibliothèque** dans la fiche du jeu, sous les boutons pour jouer, après confirmation. La copie de la ROM gardée par RavenEmu et la jaquette sont supprimées, ce qui libère leur place. Le fichier d'origine n'est pas touché. Les sauvegardes, les états et les codes de triche restent : ils reviennent si vous ajoutez de nouveau la même ROM.
- **Paramètres plus courts** : un réglage qui a beaucoup de choix tient sur une ligne, avec le choix fait ; touchez-la pour ouvrir les autres. C'est le cas des couleurs des jeux Game Boy, de la langue et de la disposition des écrans de la Nintendo DS, de la position des popups RetroAchievements et des images préventives.
- **Boutons L et R des skins Nintendo DS** : plus de filet gris ni de coins clairs autour d'eux. Ils se voyaient dès que le jeu affichait du noir.

## 1.4.1 - 2027-01-02

Correctif : les skins Nintendo DS retrouvent leurs boutons L et R et prennent tout l'écran (règles de numérotation d'[AGENTS.md](AGENTS.md#numéros-de-version)).

- **Skins Nintendo DS bord à bord** : un skin DS qui a son propre bouton MENU prend maintenant tout l'écran du téléphone, la place de la barre d'état, des boutons de navigation et de l'encoche comprise. RavenEmu gardait ces barres, ce qui rétrécissait le skin entre deux bandes noires. Un glissement depuis le bord de l'écran les fait revenir un instant par-dessus le jeu. Elles reviennent pour de bon avec les commandes classiques, en paysage si le skin n'a pas cette orientation, et hors du jeu.
- **Boutons L et R des skins Nintendo DS** : quand un skin les dessine à cheval sur l'écran du bas, ils s'affichent maintenant en entier, par-dessus le jeu, comme leur auteur les a prévus. L'écran du bas les cachait à moitié, et le doigt posé dessus faisait le stylet.
- **Skins et geste de retour** : glisser le doigt sur la croix, le stick ou l'écran tactile d'un skin, près du bord de l'écran, ne déclenche plus le retour d'Android (à partir d'Android 10).
- **RavenCore** reste à la révision `eb3506b` : les sauvegardes et les états instantanés de la 1.4.0 restent valables.

## 1.4.0 - 2027-01-02

Mise à jour majeure : elle ajoute l'avance rapide, la capture d'écran et des réglages pour la Nintendo DS (règles de numérotation d'[AGENTS.md](AGENTS.md#numéros-de-version)).

- **Avance rapide** : le jeu va jusqu'à quatre fois plus vite, dans la limite de ce que le téléphone peut calculer. Bouton **»** dans la barre du lecteur, interrupteur **Avance rapide** du menu du jeu, ou clic du stick droit d'une manette (sauf en Nintendo 64, où les jeux s'en servent). La vitesse atteinte s'affiche sur l'image et le son garde sa hauteur. Elle s'arrête à chaque nouveau jeu et n'existe pas à deux joueurs.
- **Capture d'écran** dans le menu du jeu : l'image du jeu en PNG, agrandie sans flou, dans **Images/RavenEmu**. Aucune autorisation n'est demandée. Sur Android 8 et 9, elle va dans le dossier Images de RavenEmu.
- **Compteur d'images par seconde**, désactivé par défaut, dans **Paramètres → Vidéo → Taille et réglages** : il affiche sur l'image les images jouées chaque seconde et la vitesse du jeu, 100 % étant celle de la console. De quoi voir si le téléphone suit, surtout en Nintendo 64.
- **Son adapté au téléphone** : le délai du son reste au plus court, comme avant. Si le téléphone coupe le son, RavenEmu allonge un peu ce délai, jusqu'au jeu suivant, pour que les coupures s'arrêtent. Cela sert à toutes les consoles. L'effet n'est mesuré que sur ordinateur, avec un appareil simulé. Android reçoit aussi le son comme celui d'un jeu (à partir d'Android 9).
- **Nintendo DS : disposition des écrans et langue** dans **Paramètres → Console → Nintendo DS**. Les deux écrans se placent l'un au-dessus de l'autre, côte à côte, inversés, ou un seul s'affiche ; le choix change aussitôt, même en jeu, et l'écran tactile suit. Un skin Delta garde sa propre disposition. La langue de la console (français, anglais, allemand, italien, espagnol ou japonais) vaut au lancement du jeu, pour les jeux en plusieurs langues.
- **Notifications du téléphone** : dans **Paramètres → Général → Notifications**, **Ne pas déranger pendant le jeu** met le téléphone en mode « Ne pas déranger » tant que le jeu est à l'écran, puis le remet comme avant. Le réglage est désactivé par défaut et Android demande d'abord votre accord, dans sa propre page. Vos exceptions (alarmes, appels autorisés) passent toujours. Android reconnaît aussi RavenEmu comme un jeu.
- **Moins de ralentissements quand le téléphone est occupé**, par une notification par exemple. Le jeu passe avant le travail des autres applications en arrière-plan. Et quand le téléphone manque quand même de temps, l'image reste plus fluide, avec environ deux fois plus d'images affichées dans les simulations : RavenEmu rattrapait son retard en calculant jusqu'à trois images d'un coup, ce qui le remettait en retard. Mesuré sur ordinateur seulement, à vérifier sur téléphone.
- **Nouvelle permission** : l'accès « Ne pas déranger », qui ne sert qu'au réglage ci-dessus et n'a d'effet que si vous l'autorisez. RavenEmu ne lit pas vos notifications. La [politique de confidentialité](PRIVACY.md) le décrit.
- **RavenCore** reste à la révision `eb3506b` : les sauvegardes et les états instantanés de la 1.3.0 restent valables.

## 1.3.0 - 2026-12-27

Mise à jour majeure : elle ajoute la Nintendo 64, à essayer (règles de numérotation d'[AGENTS.md](AGENTS.md#numéros-de-version)).

- **Nintendo 64, à essayer** : RavenN64, le cœur Nintendo 64 de RavenCore, entre dans l'application. Il est écrit pour RavenCore d'après la documentation matérielle publique, sans BIOS à fournir. **Sa vitesse sur téléphone n'est pas encore mesurée.** Sur ordinateur, une trame prend en moyenne un tiers du temps disponible ; sur téléphone, des ralentissements restent possibles, surtout quand un jeu dessine beaucoup.
  - **Bibliothèque** : une page « Nintendo 64 » et son pictogramme, pour les fichiers `.z64`, `.v64` et `.n64` jusqu'à 64 Mio.
  - **Commandes** : un stick analogique, les quatre boutons C, Z, L, R, A, B, Start et la croix, dans une disposition que vous déplacez sans toucher à celle des autres consoles. À la manette, les deux sticks sont analogiques.
  - **Paramètres → Console → Nintendo 64** : Controller Pak (la carte mémoire de certains jeux), Rumble Pak (la vibration) ou aucun accessoire, à changer même en jeu.
  - **Skins Delta** : les skins `.deltaskin` de Nintendo 64, avec leur stick qui suit le doigt. Un skin sans image paysage laisse la place aux commandes de RavenEmu quand le téléphone est tourné.
  - Image en 4/3, sauvegardes, quatre états par jeu, codes GameShark et RetroAchievements.
  - Son : 80 ms d'avance sont gardées pour cette console, dont les trames durent des temps très inégaux. Quand un passage lourd met quand même le jeu en retard, le son est un peu allongé, sans changer de hauteur, au lieu d'être coupé. Les autres consoles gardent leur délai plus court et leur son inchangé.
  - Pas encore : les disques du 64DD, le Transfer Pak, le micro et les sauvegardes venues d'autres émulateurs. La liste est tenue dans [MIGRATION_NATIVE.md](MIGRATION_NATIVE.md#nintendo-64-lot-n64-1--ravenn64-dans-lapplication).
- **Skins Delta : ombres et bords justes.** Une ombre dessinée en « produit » dans le PDF d'un skin sortait en carré blanc (le stick du skin « Falling Leaves », sur une capture du propriétaire), et les bords à demi transparents étaient trop clairs, en escalier. Toutes les consoles à skins en profitent.
- **Codes de triche** : l'aide cite aussi les formats de la Nintendo DS et de la Nintendo 64.
- **RavenCore** passe à la révision `eb3506b`. Les cœurs Game Boy, Game Boy Color, Game Boy Advance et Nintendo DS ne changent pas. Les états instantanés pris avant cette version, toutes consoles comprises, ne se rechargent pas : enregistrez votre partie dans le jeu avant la mise à jour. Les sauvegardes ne changent pas.

## 1.2.5 - 2026-12-24

Correctif pour la Nintendo DS (règles de numérotation d'[AGENTS.md](AGENTS.md#numéros-de-version)).

- **3D de la Nintendo DS** ([RavenCore #102](https://github.com/GhostPunishR/RavenCore/pull/102)) : un jeu peut demander si un objet est à l'écran avant de le dessiner. Le cœur répondait toujours oui ; il répond maintenant juste, et les objets hors champ ne sont plus calculés. Dans Pokémon Argent SoulSilver, cela concerne 40 à 70 % des demandes au village, sur la route et au laboratoire.
- **Nintendo DS plus légère** : avec une boucle des processeurs plus directe, le fil principal du cœur prend environ 8 % de temps en moins sur cinq scènes de ce jeu, mesurées sur ordinateur. Le gain n'est pas mesuré sur téléphone.
- **RavenCore** passe à la révision `bdcc89d`. Les cœurs Game Boy, Game Boy Color et Game Boy Advance ne changent pas. Les états instantanés pris avant cette version, toutes consoles comprises, ne se rechargent pas : enregistrez votre partie dans le jeu avant la mise à jour. Les sauvegardes ne changent pas.

## 1.2.4 - 2026-12-24

Correctif pour la Nintendo DS (règles de numérotation d'[AGENTS.md](AGENTS.md#numéros-de-version)).

- **3D de la Nintendo DS** ([RavenCore #101](https://github.com/GhostPunishR/RavenCore/pull/101)) : les bords des décors, des personnages et des objets suivent ceux relevés sur une console. Des colonnes d'un point dépassaient à droite des objets, et des contours étaient troués. Sur 70 captures de console, 69 sont identiques, contre 18 avant. Une image demande 2 à 5 % de calcul en plus au cœur dans les scènes mesurées sur ordinateur.
- **RavenCore** passe à la révision `c5c8705`. Les cœurs Game Boy, Game Boy Color et Game Boy Advance ne changent pas. Les états instantanés pris avant cette version, toutes consoles comprises, ne se rechargent pas : enregistrez votre partie dans le jeu avant la mise à jour. Les sauvegardes ne changent pas.

## 1.2.3 - 2026-12-24

Correctif pour la Nintendo DS (règles de numérotation d'[AGENTS.md](AGENTS.md#numéros-de-version)).

- **Image de la Nintendo DS** ([RavenCore #100](https://github.com/GhostPunishR/RavenCore/pull/100)) : dans Pokémon SoulSilver, le halo de la montée de niveau n'est plus un disque bleu opaque. Les étincelles des attaques et les herbes d'entrée en combat s'estompent aussi.
- **Son de la Nintendo DS** : les notes de niveau moyen sortaient jusqu'à quatre fois trop fort, ce qui déformait la musique et la faisait saturer plus souvent. Leur volume est maintenant juste.
- **RavenCore** passe à la révision `3a32c34`. Les cœurs Game Boy, Game Boy Color et Game Boy Advance ne changent pas. Les états instantanés pris avant cette version, toutes consoles comprises, ne se rechargent pas : enregistrez votre partie dans le jeu avant la mise à jour. Les sauvegardes ne changent pas.

## 1.2.2 - 2026-12-24

Correctif pour la Nintendo DS (règles de numérotation d'[AGENTS.md](AGENTS.md#numéros-de-version)).

- **Nintendo DS bien plus légère** ([RavenCore #99](https://github.com/GhostPunishR/RavenCore/pull/99)) : pour un jeu DS, le fil principal du cœur exécute environ trois fois moins d'instructions par image, avec la même image et le même son (mesuré sur ordinateur avec Pokémon Argent SoulSilver). La 3D et la 2D se dessinent aussi sur d'autres cœurs du téléphone. Le gain n'a pas encore été mesuré sur téléphone : un modèle d'entrée de gamme peut encore ralentir dans les scènes les plus lourdes.
- **3D de la Nintendo DS** : les lignes et les fils de fer suivent le tracé relevé sur une console, au lieu de sortir trop épais ou en pointillés.
- **RavenCore** passe à la révision `a6fa6db`. Les cœurs Game Boy, Game Boy Color et Game Boy Advance ne changent pas. Les états instantanés pris avant cette version, toutes consoles comprises, ne se rechargent pas, comme à chaque nouvelle révision de RavenCore : enregistrez votre partie dans le jeu avant la mise à jour. Les fichiers des états sont conservés, et les sauvegardes ne changent pas.

## 1.2.1 - 2026-12-22

Correctif pour la Nintendo DS (règles de numérotation d'[AGENTS.md](AGENTS.md#numéros-de-version)).

- **Skins Delta DS : des écrans bien plus grands** (capture du propriétaire du 18 décembre 2026, où ils n'occupaient que 68 % de la largeur, entre deux bandes noires). Comme dans Delta, un skin DS qui a son propre bouton MENU prend tout l'écran, la place de la barre du lecteur comprise : son bouton MENU ouvre le menu du jeu, et le retour d'Android ramène à la bibliothèque. Il prend aussi sa version « edge-to-edge », faite pour les écrans hauts, dès que ses deux écrans y sortent plus grands que dans sa version standard. Avec le skin Mythic Mew DS 2, les écrans passent à 92 % de la largeur du téléphone. Les skins GB/GBC et GBA ne changent pas.
- **3D de la Nintendo DS corrigée** ([RavenCore #98](https://github.com/GhostPunishR/RavenCore/pull/98)), d'après des essais de Pokémon Argent SoulSilver sur ordinateur :
  - les bords des décors, des personnages et des objets en 3D sont adoucis quand le jeu le demande (anticrénelage) ; la documentation de la console n'en donne pas le détail, le calcul est celui de RavenCore et reste à comparer à une vraie DS ;
  - deux surfaces translucides d'un même ensemble, comme l'eau, ne se mêlent plus deux fois là où elles se recouvrent.
- **RavenCore** passe à la révision `30906a5` : la version 0.18.0 et ces corrections. Les cœurs Game Boy, Game Boy Color et Game Boy Advance ne changent pas. Les états instantanés pris avant cette version, toutes consoles comprises, ne se rechargent pas, comme à chaque nouvelle révision de RavenCore : enregistrez votre partie dans le jeu avant la mise à jour. Les fichiers des états sont conservés, et les sauvegardes ne changent pas.

## 1.2.0 - 2026-12-18

Mise à jour majeure : elle ajoute la Nintendo DS, à essayer (règles de numérotation d'[AGENTS.md](AGENTS.md#numéros-de-version)).

- **Nintendo DS, à essayer** : RavenNDS, le cœur Nintendo DS de RavenCore, est dans l'application. Les fichiers `.nds` ont leur page **Nintendo DS** dans la bibliothèque, avec le pictogramme de la console (ouverte sur ses deux écrans). Un jeu DS, jusqu'à 512 Mio, est copié sans être chargé entier en mémoire, et son en-tête est vérifié comme le cœur le vérifie. En jeu : les deux écrans l'un au-dessus de l'autre, A, B, X et Y en losange, L et R, et l'écran du bas qui se touche du doigt comme au stylet, même en tenant la croix. Les manettes envoient X et Y. Pas encore de réglage de disposition des écrans ni de câble link pour la DS ; les jeux dont la zone sécurisée est chiffrée sont refusés ([MIGRATION_NATIVE.md](MIGRATION_NATIVE.md#nintendo-ds-lot-ds-1--ravennds-dans-lapplication)).
- **RavenCore** passe à la version 0.18.0, révision `756a686` ([RavenCore #97](https://github.com/GhostPunishR/RavenCore/pull/97) : cœur Nintendo DS, codes Action Replay DS, cartouches à infrarouge). Les états instantanés pris avant cette version ne se rechargent pas, comme à chaque nouvelle révision de RavenCore ; les sauvegardes ne changent pas.
- Les boutons déplacés gardent leur place : la disposition enregistrée compte désormais X et Y, l'ancienne se lit telle quelle.
- **Skins Delta pour la Nintendo DS** : un `.deltaskin` DS se choisit pour la DS. Ses deux écrans vont où le skin les dessine, X, Y, L et R sont ses boutons, et son écran tactile répond au doigt comme le stylet.
- Un skin dont l'image paysage manque dans l'archive n'est plus refusé : il s'importe pour le portrait, et les commandes classiques le remplacent en paysage.
- **RetroAchievements pour la Nintendo DS** : un jeu DS est reconnu comme dans RetroArch, depuis son fichier et sans être chargé en mémoire, et ses succès lisent la mémoire de RavenNDS. À valider avec un compte sur téléphone.

## 1.1.2 - 2026-12-17

Correctif de sauvegarde.

- **Sauvegardes** : l’import redemande confirmation si la sauvegarde a changé depuis l’aperçu. Si certains jeux sont illisibles, l’export ZIP peut conserver les autres après confirmation explicite.
- **WebDAV** : les téléchargements reportés s’affichent comme « en attente ». La synchronisation ne garde plus en mémoire les sauvegardes déjà envoyées.
- **Google Drive** reste désactivé tant que l’écriture du manifeste partagé n’est pas protégée contre les mises à jour concurrentes.

## 1.1.1 - 2026-11-23

Correctif (règles de numérotation d'[AGENTS.md](AGENTS.md#numéros-de-version)).

- **Politique de confidentialité et conditions d'utilisation à jour** (**Paramètres → À propos**), datées du 23 novembre 2026 :
  - elles décrivent l'application telle qu'elle est : synchronisation par WebDAV, Google Drive pas encore proposé, pas de jaquettes en ligne ni de câble sans fil, que seule la bêta retirée avait ;
  - les deux permissions Android (Internet, Vibration) sont détaillées, avec la permission interne d'AndroidX ;
  - la mention erronée de « mesures de performance » est retirée ;
  - les versions officielles sont indiquées : Releases GitHub, signées, avec leurs sources ;
  - les conditions rappellent d'exporter ses sauvegardes avant une désinstallation.
- **Licences et crédits lisibles** (**Paramètres → À propos → Licences et crédits**) : les crédits et les licences (GPLv3, AGPLv3, MIT, Apache 2) sont désormais écrits en Markdown et affichés mis en forme. On y trouve des titres, de vrais paragraphes au lieu de lignes coupées tous les 70 caractères, des listes, du code en police fixe et des liens qui s'ouvrent. Le texte des licences est inchangé, mot pour mot, et reste sélectionnable.
- **Site et documentation** : le site (`docs/`) suit les versions publiées. On y télécharge la dernière version depuis les Releases GitHub, sans compte, au lieu des artefacts de compilation. L'application Android y est marquée « Disponible ». Les notes de l'installation ne se coupent plus en colonnes sur téléphone. `docs/` ne contient plus que le site : `MIGRATION_NATIVE.md` et `GOOGLE_DRIVE.md` passent à la racine, et tous les liens sont mis à jour.
- **Google Drive masqué en attendant le projet Google de RavenEmu** : sans ce projet, Google refuse toute connexion. **Paramètres → Sauvegardes cloud** ne propose donc plus que le dossier WebDAV, comme en 1.0.0. Le code reste en place : le réglage `ravenemuGoogleDrive` de `gradle.properties` réaffiche l'option une fois le projet créé ([GOOGLE_DRIVE.md](GOOGLE_DRIVE.md)).
- **« Connexion à Google annulée » sans l'être** : quand Google refuse RavenEmu, par exemple parce que son projet Google ne déclare pas encore l'application, l'écran de Google se ferme comme si on l'avait annulé. RavenEmu lit désormais la réponse de Google dans tous les cas et dit pourquoi : identifiant OAuth à déclarer (codes 10 et 12500), ou le code de Google pour un autre refus. « Connexion à Google annulée » ne s'affiche plus que si l'écran a vraiment été fermé.

## 1.1.0 - 2026-11-23

Mise à jour majeure : elle ajoute une fonction (règles de numérotation d'[AGENTS.md](AGENTS.md#numéros-de-version)).

- **Sauvegardes cloud dans Google Drive** (**Paramètres → Sauvegardes cloud → Se connecter avec Google**) : choisissez votre compte et autorisez RavenEmu sur les écrans de Google. RavenEmu crée le dossier « RavenEmu » à la racine de votre Drive et n'accède qu'aux fichiers qu'il y a créés. La synchronisation est la même qu'en WebDAV : sauvegardes de cartouche seulement, conflits à régler, versions précédentes gardées. Il faut les services Google Play : sur un téléphone qui ne les a pas, le dossier WebDAV reste possible. Le projet Google de RavenEmu doit déclarer l'application ([GOOGLE_DRIVE.md](GOOGLE_DRIVE.md)). La [politique de confidentialité](PRIVACY.md) et les [conditions](TERMS.md) sont mises à jour ; la bibliothèque de Google est créditée dans **Licences et crédits** ([provenance et licence](legal/attributions/google-play-services.md)).
- **« Le serveur WebDAV a répondu 429 » corrigé** (Koofr) : Koofr bloque un moment les connexions d'un compte après plusieurs mots de passe refusés, et RavenEmu pouvait prolonger ce blocage.
  - **Message clair** : « Le cloud bloque les connexions pour un moment, souvent après plusieurs mots de passe refusés », avec le délai donné par le serveur quand il le donne (« réessayez dans 2 minutes »).
  - **Plus de nouvel essai automatique** après un refus (mot de passe refusé, accès retiré, blocage) : les synchronisations automatiques s'arrêtent jusqu'à **Synchroniser maintenant** ou une nouvelle connexion, et l'écran le dit.
  - Le mot de passe refusé dit maintenant d'utiliser un **mot de passe d'application** (Koofr, kDrive, Nextcloud).
  - Un mot de passe collé perd le retour à la ligne qui l'accompagne souvent ; ses espaces, qui peuvent en faire partie, sont gardés.
  - Le champ du mot de passe n'affiche plus son indication en police à chasse fixe.

## 1.0.0 - 2026-11-22

### Application native à la place de la bêta

- **Version 1.0.0 et publication par tag.** L'APK Release s'appelle **RavenEmu**, identifiant **`com.ravenemu`**, version **1.0.0**. La version vient d'un seul endroit, `ravenemuVersion` dans `gradle.properties`. L'APK de développement reste **RavenEmu Dev**, `com.ravenemu.dev`, à la version `1.0.0-dev`. La CI signe sur `main` un APK `RavenEmu-1.0.0.apk`, avec ses sources et ses empreintes. Le propriétaire publie par un tag `v1.0.0`, ou par **Actions → RavenEmu / Release → Run workflow** depuis `main`. Le workflow relance alors toute la CI, puis crée la release GitHub ; c'est la seule voie de publication ([RELEASING.md](RELEASING.md#publier-une-version)). `com.ravenemu` est une nouvelle application : les sauvegardes de `com.ravenemu.dev` s'y reprennent par export ou par le cloud.
- **APK Release : « dlopen failed » au lancement d'un jeu, corrigé.** Android n'installe d'un APK non débogable, comme le Release signé, que les bibliothèques nommées `lib*.so` ; les cores `ravenemu_gbc_libretro.so` et `ravenemu_gba_libretro.so` restaient dans l'APK, et aucun jeu ne s'ouvrait. L'APK de développement, débogable, les recevait tous, ce qui masquait le défaut. Dans l'APK, les cores s'appellent désormais `libravenemu_gbc_libretro.so` et `libravenemu_gba_libretro.so`, et la CI refuse toute bibliothèque sans ce préfixe, dans l'APK de développement comme dans le Release.
- **Shaders RetroArch (.glslp) importés** (**Paramètres → Vidéo → Shaders**) : importez un pack, par exemple l'archive `.zip` de libretro/glsl-shaders, ou un dossier ; aucun shader n'est fourni. Le lecteur dessine l'image par le preset choisi : passes multiples et leurs échelles, alias, textures LUT, images précédentes et paramètres réglables (**Paramètres du shader**). Un preset qui ne se charge pas est signalé, et l'image reste dessinée sans lui. Écrit pour RavenEmu d'après le format documenté. Les `.slangp` ne sont pas pris en charge. Détails dans [MIGRATION_NATIVE.md](MIGRATION_NATIVE.md#vidéo-lot-sh-1--shaders-retroarch-glslp-importés).
- **Synchronisation des sauvegardes dans le cloud, par WebDAV comme RetroArch** (**Paramètres → Sauvegardes cloud**) : Nextcloud, ownCloud, kDrive, Koofr, pCloud ou un NAS. Seules les sauvegardes de cartouche des jeux de la bibliothèque sont envoyées, jamais les ROMs, le BIOS ni les états. Au lancement et à la fermeture d'un jeu, ou à la demande ; une sauvegarde changée des deux côtés devient un conflit que vous réglez, sans rien effacer : le téléphone garde les cinq dernières versions remplacées, le dossier les deux versions précédentes. Le mot de passe est chiffré par Android Keystore. Détails dans [MIGRATION_NATIVE.md](MIGRATION_NATIVE.md#sauvegardes-lot-s-4--synchronisation-webdav) ; la [politique de confidentialité](PRIVACY.md) et les [conditions](TERMS.md) sont mises à jour.

- **Lecteur découpé par composant** : `PlayerActivity` (1 601 lignes) garde le cycle de vie, le rendu GL et l'état partagé (696 lignes) ; l'habillage et les commandes déplacées (`PlayerSkins`), l'ouverture des jeux (`PlayerRomLoader`), le menu du jeu (`PlayerGameMenu`), les emplacements d'état (`PlayerStateSlots`), la session RetroAchievements (`PlayerAchievementSession`), l'écran (`PlayerDisplay`) et les entrées (`PlayerInput`) ont leur fichier. Aucun changement visible ni de performance : mêmes vues en portrait, en paysage, menu ouvert et boutons déplacés, bytecode de l'image identique.
- **Réglages découpés par page** : `PlaybackSettingsActivity` (1 297 lignes) ne garde que la navigation ; chaque groupe de pages a son fichier (`AudioSettingsPages`, `SkinSettingsPage`…) et les lignes communes sont dans `SettingsWidgets`, selon la règle d'AGENTS.md. Aucun changement visible : les 21 pages donnent le même arbre de vues avant et après.
- La migration native est fusionnée dans `main` (6 novembre 2026). L'application Android est désormais écrite en Java, avec un frontend C qui charge les cores Libretro de RavenCore et des pilotes natifs pour l'image (GLES2), le son (AAudio) et les commandes. Voir [ARCHITECTURE.md](ARCHITECTURE.md).
- Son APK de développement a l'identifiant `com.ravenemu.dev`, et sa version publiée `com.ravenemu` : tous deux s'installent à côté de la bêta `com.ravenemu.preview` sans lire ses données. Ce n'est pas une mise à jour de la bêta ([RELEASING.md](RELEASING.md)).
- **Retirés**, sur décision du propriétaire : la bêta Android Kotlin/Compose (`androidApp/`, `shared/`), l'application iOS (`iosApp/`) et les ponts natifs de la bêta (`native/`). Leur code reste dans l'historique git, au commit `de1c9cc`.
- **README** : promu depuis la maquette `README_RELEASE.md`, puis la maquette est supprimée et iOS retiré du README, sur demande du propriétaire.
- La CI tient en deux workflows. **RavenEmu / Applications** contrôle les règles du dépôt, le frontend C et ses pilotes, l'APK ARM64 et les tests Java, et signe l'APK Release sur `main`. **RavenEmu / Release** publie une version sur le tag du propriétaire. Il n'y a plus de préversion `android-beta-N`.
- Test de régression **image et son, et leur synchronisation** (`raven_native_av_sync`) : les vrais cores, le calage sur l'écran, le pipeline audio et le pilote AAudio jusqu'à un faux appareil, en temps virtuel. Aucune image répétée ni sautée à 60 Hz, aucune coupure ni perte de son, La juste à 0,5 % près, délai image-son stable (44 ms établi, sans dérive en dix minutes). Résultats dans [MIGRATION_NATIVE.md](MIGRATION_NATIVE.md#régression-image-et-son-et-leur-synchronisation-lot-av-1).
- **RetroAchievements façon RetroArch** : popups du lancement d'un jeu, des déblocages et des fins de jeu au style de RetroArch (badge carré, texte gris puis blanc sur fond noir à 75 %, badge qui glisse puis texte qui se déplie, 330 ms par étape) ; au lancement, « Vous avez débloqué X succès sur Y ». La progression d'un succès, les défis et les suivis de classement passent **en bas à droite**, comme dans RetroArch. **Progression réparée** : la durée réglée n'est plus coupée à deux secondes par la minuterie du SDK, l'étoile ne clignote plus quand le badge arrive ou que deux succès progressent ensemble, et la carte ne saute plus quand un succès s'ouvre. Seules des valeurs de RetroArch sont reprises, le code est écrit pour RavenEmu. Détails dans [MIGRATION_NATIVE.md](MIGRATION_NATIVE.md#retroachievements-façon-retroarch-lot-ra-4--popups-coin-en-bas-à-droite-progression-réparée).
- **Six positions pour les popups RetroAchievements**, comme dans RetroArch (**Paramètres → RetroAchievements → Position des popups**) : en haut ou en bas, à gauche, au centre ou à droite. En haut au centre reste la position par défaut ; les choix « en haut » et « en bas » déjà enregistrés deviennent les positions centrées.
- **Popups et progression RetroAchievements calés sur l'image du jeu** : la progression, les défis et les classements s'affichent au coin bas droit de l'image elle-même, et non plus plus bas, dans l'espace libre sous l'image (que le pilote vidéo colle en haut de sa zone) ou au bas d'un skin. Les popups suivent la même image.
- **Cri du corbeau pour les succès** : le carillon de déblocage est remplacé par le cri du corbeau de CorvusRetro (`achievement_unlock.mp3`, 3,03 s, l'enregistrement du propriétaire, intégré sans modification). Il suit **Son des succès**, le son et le volume du jeu, et s'arrête avec la pause ou la fermeture du jeu.
- **Nettoyage du dépôt** : retrait du code que rien n'appelle plus (une fonction Java d'affichage de la console, la déconnexion RetroAchievements du frontend C, jamais utilisée puisque l'application oublie simplement le jeton, et les trois raccourcis de SRAM sans joueur, remplacés par les fonctions par joueur), des imports Java inutilisés, du déclencheur CI de la branche `migration/native-libretro` supprimée et des entrées Gradle sans usage. Les documents techniques pointent de nouveau vers les fichiers actuels. Aucun comportement de l'application ne change.
- **Passe qualité Android** (revue indépendante de la bibliothèque, des sauvegardes, du lecteur, du pont natif et des réglages ; chaque défaut corrigé a son test, qui échoue sans le correctif) :
  - **Bibliothèque protégée des imports simultanés.** Tourner le téléphone pendant l'import d'un dossier, puis relancer un import, faisait écrire l'index par deux fils à la fois : des jeux disparaissaient de la bibliothèque, ou tout le catalogue devenait illisible. Chaque lecture et réécriture de l'index passe désormais par un même verrou, et la création du dossier n'échoue plus quand deux imports la tentent ensemble.
  - **Le cœur n'est plus touché après la mise en pause.** `GLSurfaceView` exécute encore sa file d'événements en pause : une relecture du compte RetroAchievements, un rafraîchissement des succès, un classement ou une déconnexion terminés juste après l'appui sur Accueil couraient sur le cœur en même temps que l'enregistrement de la SRAM, au risque d'un plantage natif à la fermeture. Ils attendent désormais le retour au jeu ; les codes de triche ajoutés ou changés à ce moment-là y sont appliqués.
  - **Pas de code de triche en Hardcore**, même ajouté à l'instant où le Hardcore verrouille les codes.
  - **Manette éteinte ou déconnectée** : son stick ou sa croix ne restent plus appuyés.
  - **Échec d'écriture de la SRAM à la sortie** : il est maintenant signalé, même une fois le lecteur fermé.
  - **Pont natif** : une ROM trop grosse pour la mémoire libre donne un message d'erreur au lieu de faire avorter l'APK de développement (exception Java en attente pendant un appel JNI).
  - **Sélecteur de documents absent** (certains appareils Android Go ou TV) : un message au lieu d'un plantage pour importer un jeu, une jaquette, un dossier ou une sauvegarde.
  - **Déconnexion RetroAchievements** : « Réessayer » ne peut plus réenregistrer le compte juste après « Déconnexion ».
- **Suite de la passe qualité** :
  - **Journal des succès hors ligne** : une entrée abîmée est ignorée au lieu de bloquer tout le journal ; un journal qui ne s'ouvre plus (autre clé, octets abîmés) est mis de côté, jamais effacé, dès qu'un nouveau peut être chiffré, et les succès suivants sont de nouveau gardés. Un trousseau Android seulement indisponible sur le moment ne déplace rien. La déconnexion efface aussi le journal mis de côté, qui contient le jeton.
  - **Confirmation avant la déconnexion RetroAchievements**, dans les paramètres comme dans le menu du jeu, avec le nombre de succès hors ligne pas encore envoyés qui seraient perdus.
  - **Compte illisible** : un compte enregistré qui ne peut pas être lu est signalé dans les paramètres, au lieu d'apparaître déconnecté. Le fichier reste en place ; se reconnecter le remplace.
  - **Skin remplacé interrompu** : si l'application est tuée au milieu du remplacement d'un skin, l'ancien est remis en place à la lecture suivante au lieu de disparaître ; la copie de secours d'un remplacement terminé est effacée. Installations, suppressions et récupération passent par un même verrou.
- **Commandes Game Boy et Game Boy Color placées comme en Game Boy Advance** : en portrait, le bouton **Menu** est seul au centre d'une rangée du haut, la croix et A/B en dessous, aux mêmes places qu'en GBA (L et R en moins), au lieu d'être glissé entre la croix et A.
- **Le bandeau du lecteur donne le nom du jeu** : sans l'extension du fichier ni les mentions No-Intro ou GoodTools de région, de langues, de révision ou de dump (« Dragon Warrior III (USA).gbc » devient « Dragon Warrior III »). Un nom écrit par le joueur garde ses parenthèses.
- **Plus de ⋮ dans le bandeau quand un bouton Menu est à l'écran** : commandes classiques, en portrait comme en paysage, ou skin qui a son propre bouton menu. Avec un skin sans bouton menu, le ⋮ reste le chemin tactile vers le menu.
- **Commandes en paysage d'après les overlays tactiles de RetroArch** (`neo-retropad`, l'overlay par défaut sur mobile, et les overlays Game Boy de libretro/common-overlays) : bouton **Menu** dans le coin en bas à droite, croix plus grande (120 dp au lieu de 80) et A/B de 60 dp au lieu de 48, un peu sous le milieu des colonnes à côté de l'image, B plus bas et à gauche de A, L et R dans les coins du haut, Select et Start sous l'image. L'image s'arrête aux colonnes, qui suivent la taille des commandes réglée. Seules des proportions et des places sont reprises ; voir [l'attribution](legal/attributions/retroarch.md).
- Pas encore dans l'application native : le câble link sans fil et l'import des états de la bêta. La liste des écarts est tenue dans [MIGRATION_NATIVE.md](MIGRATION_NATIVE.md).
- **Un seul core pour la Game Boy Color et la Game Boy** (RavenCore 0.16.0) : l'APK n'embarque plus que deux cores Libretro, `ravenemu_gbc_libretro` et `ravenemu_gba_libretro`. Comme la console, le core Game Boy Color lit aussi les jeux Game Boy ; il reçoit la console à émuler (`ravenemu_gbc_hardware`) : la Game Boy pour un jeu Game Boy, la Game Boy Color pour un jeu GBC ou un jeu Game Boy en couleurs (**Paramètres → Console**), la GBC d'une Game Boy Advance si elle est choisie. Ce que l'on voit et entend ne change pas, ni les sauvegardes. Les états instantanés pris avant cette version ne se rechargent pas, comme à chaque nouvelle révision de RavenCore ; un état pris avec un jeu Game Boy en couleurs est désormais distingué (`|gbc`) de celui pris en noir et blanc.
- **Frontend C compilé en C23** : le GCC 15 de la CI compile en C23 par défaut ; la fonction `unreachable` de `achievements.c` (homonyme d'une macro de `<stddef.h>`) devient `server_unreachable`, et l'entrée tactile n'utilise plus `ATOMIC_VAR_INIT`, retiré de C23. Le comportement ne change pas.
- **Son et image Game Boy et Game Boy Color plus proches de la console** (RavenCore 0.17.0 et 0.17.1) : les notes des canaux carrés et du canal de bruit partent au bon moment, gardent leur cycle après un arrêt et ne changent de rapport cyclique qu'à l'échantillon suivant ; un changement de palette en plein tracé de ligne apparaît trois pixels plus tôt ; le HBlank DMA de la GBC lancé en H-Blank ou écran éteint copie aussitôt un bloc. Sans boot ROM, un jeu Game Boy qui allume l'écran sans effacer la mémoire vidéo y trouve le logo, comme sur la console. Les états instantanés pris avant cette version ne se rechargent pas, comme à chaque nouvelle révision de RavenCore ; les sauvegardes ne changent pas.
- **Image et minutage de la Game Boy et de la Game Boy Color plus proches de la console** (RavenCore 0.17.2 à 0.17.4) : le fetcher du fond lit ses registres et la mémoire vidéo au bon point du mode 3, et un changement de SCY ou de la carte de la window en cours de ligne s'y voit au bon pixel (Mealybug Tearoom et AGE du mode 3 : 37 % de pixels faux en moins) ; sur Game Boy, plus de fausse interruption à l'écriture de STAT en mode 2, l'interruption H-Blank de la ligne d'allumage arrive à la fin de son mode 3, et sans boot ROM le PPU démarre où la boot ROM le laisse, OBP0 et OBP1 à $FF (GBMicrotest : 355 tests sur 513, contre 304). Les états instantanés pris avant cette version ne se rechargent pas, comme à chaque nouvelle révision de RavenCore ; les sauvegardes ne changent pas.
- RavenCore épinglé à la version 0.17.4, commit `25982804f3502f2c3397829cfe720c139c635f38` ([#51](https://github.com/GhostPunishR/RavenCore/pull/51)) : palettes d'objets du DMG au démarrage. La 0.17.3 ([#50](https://github.com/GhostPunishR/RavenCore/pull/50)) corrigeait la fausse interruption STAT, l'H-Blank de la ligne d'allumage et la position du PPU au démarrage ; la 0.17.2 ([#48](https://github.com/GhostPunishR/RavenCore/pull/48)) l'avance du fetcher du fond, SCY en cours de tuile et la carte de la window, et découpait le cœur GB/GBC par composant, au bit près. La 0.17.1, commit `8a76484399e3de5664ca6c33653cdf700a5d7259` ([#47](https://github.com/GhostPunishR/RavenCore/pull/47)) : le canal de bruit part au bon moment et le canal 3 ne rejoue plus un ancien échantillon après une coupure de son DAC (SameSuite, 51 tests sur 76). La 0.17.0 ([#46](https://github.com/GhostPunishR/RavenCore/pull/46)) apportait la **précision du Game Boy et de la Game Boy Color** d'après les suites SameSuite (47 tests sur 76, contre 22) et Mealybug Tearoom ; le format des états GB y passe à 12. La 0.16.0 ([#45](https://github.com/GhostPunishR/RavenCore/pull/45)) réunissait **la Game Boy Color et la Game Boy en un seul core**, RavenGBC, qui émule la console choisie pour chaque jeu ; le moteur était déjà commun. La 0.15.4 ([#44](https://github.com/GhostPunishR/RavenCore/pull/44)) apportait les **corrections de la relecture des cœurs**. Un état modifié ne peut plus faire écrire le Game Boy hors de l'image ni figer le GBA derrière un DMA ; la décompression Huffman du BIOS GBA est bornée et ObjAffineSet ne déborde plus ; la durée reçue du câble distant est bornée ; Libretro ne laisse plus passer d'erreur par son ABI C. Images, son et format des états ne changent pas. La 0.15.3 ([#43](https://github.com/GhostPunishR/RavenCore/pull/43)) supprimait les **parasites du son des jeux Game Boy Color** : le condensateur de sortie du mode GBC retirait les graves et changeait chaque note en train de claquements ; il prend désormais celui du Game Boy. La 0.15.2 ([#42](https://github.com/GhostPunishR/RavenCore/pull/42)) rendait le cœur Game Boy Advance plus rapide, de 1,2 à 1,5 fois moins de calcul par image avec le compilateur d'Android, aux images, au son et aux états identiques au bit près ([#41](https://github.com/GhostPunishR/RavenCore/pull/41)). La 0.15.1 ([#40](https://github.com/GhostPunishR/RavenCore/pull/40)) rendait le cœur Game Boy et Game Boy Color environ 1,7 fois plus rapide, de même au bit près ([#39](https://github.com/GhostPunishR/RavenCore/pull/39)). La 0.15.0 ([#38](https://github.com/GhostPunishR/RavenCore/pull/38)) apportait les codes de triche lus comme l'appareil et comme dans RetroArch, et des corrections du câble distant, de fonctions du BIOS GBA, de l'EEPROM des ROM de 32 Mio et du joypad Game Boy. Le format des états ne change pas.

> Les sections suivantes décrivent des changements de la **bêta retirée**, jamais publiés. Ils ne sont pas tous dans l'application native.

### Ajouté

- **Avance rapide**, d'après RetroArch, avec un code écrit pour RavenEmu : jusqu'à 4 fois la vitesse de la console. Bouton **»** en haut du lecteur, interrupteur dans le menu **⋮**, ou clic du stick droit d'une manette. **» ×4** s'affiche sur l'image ; le son garde sa hauteur et passe par morceaux. Permise en Hardcore, sans effet pendant le câble sans fil. Voir [Commandes](wiki/Commandes.md#avance-rapide).
- **Retour arrière**, d'après RetroArch, avec un code écrit pour RavenEmu : maintenez **◀◀** en haut du lecteur, ou le clic du stick gauche d'une manette. Les états des dernières images sont gardés en différences dans la mémoire native (environ 4,5 Ko par image GBA, 32 Mo au plus). Réglage **Paramètres → Interface → Retour arrière**, activé par défaut. Indisponible en Hardcore et pendant le câble sans fil. Voir [Commandes](wiki/Commandes.md#retour-arrière).
- **Mélange d'images** (**Paramètres → Vidéo**) : mélange de deux images ou rémanence, pour les jeux qui comptent sur la lenteur de l'écran d'origine. Même calcul que sur RavenEmu PC.
- **Pixels entiers** (**Paramètres → Vidéo**) : l'image prend un multiple entier de sa taille.
- **Paramètres → Console**, pour les options de RavenCore 0.14.0 :
  - **jeux Game Boy en couleurs** sur une Game Boy Color, avec les couleurs de sa boot ROM ou l'une des 13 autres ;
  - **Game Boy Color d'une Game Boy Advance**, pour les bonus de Zelda Oracle ou Shantae ;
  - **vrai BIOS GBA**, choisi par le joueur (16 Kio, gardé en copie privée), avec ou sans animation. Aucun BIOS n'est fourni ; s'il manque, RavenCore utilise le sien et un message le dit.
  Pris en compte au lancement du jeu, sauf les couleurs, qui changent aussitôt. Un état ne se recharge que sur la console qui l'a pris. Voir [Consoles et compatibilité](wiki/Consoles-et-compatibilite.md#paramètres--console).
- **Codes de triche** dans le menu **⋮** : une liste par jeu (Game Genie et GameShark en GB/GBC ; Codebreaker, GameShark et Action Replay en GBA), vérifiée par RavenCore, au format des listes de RavenEmu PC. Aucun code en Hardcore. Voir [Sauvegardes et états](wiki/Sauvegardes-et-etats.md#codes-de-triche).
- **Capture d'écran** dans le menu **⋮** : l'image du jeu en PNG, agrandie quatre fois sans lissage, dans **Images/RavenEmu** (Android 10 et plus, sans autorisation) ou dans le dossier Images de l'application (Android 8 et 9).
- **Annuler le chargement** dans le menu **⋮** : la partie revient telle qu'elle était juste avant le dernier chargement d'état. Gardée en mémoire seulement ; mêmes règles que le chargement (ni Hardcore, ni câble sans fil).
- **Câble link sans fil entre deux téléphones.** Deux téléphones Android sur le même réseau Wi-Fi se relient comme par un câble link, sans rien lancer.
  - Quand le jeu se sert de son port link, RavenEmu cherche un autre téléphone dont le jeu en fait autant. S'il n'y en a qu'un, le câble se branche seul ; s'il y en a plusieurs, RavenEmu demande lequel relier.
  - Consoles : Game Boy et Game Boy Color entre elles, Game Boy Advance entre elles, à deux joueurs.
  - Le lecteur affiche **Câble relié à** ou **Câble débranché**. Le menu du jeu met aussi l'autre jeu en pause (**Partenaire en pause**) tant que le câble sert, et propose **Débrancher**.
  - Charger un état instantané est impossible tant que le câble est branché.
  - Le câble se débranche quand l'autre téléphone quitte son jeu, passe en arrière-plan ou perd le réseau, et se rebranche seul ensuite.
  - Réglage **Paramètres → Général → Câble link sans fil**, activé par défaut. Le téléphone ne s'annonce sur le réseau local que pendant que le jeu se sert du câble, sans jamais indiquer le jeu. Aucun serveur n'intervient ; voir la [politique de confidentialité](PRIVACY.md).
  - Voir [Jouer à deux](wiki/Jouer-a-deux.md).

### RavenCore

- RavenCore épinglé à la version 0.14.0, commit `15675cc3af4f9b07f2e10cc5a7ca6234ea1c77cc` ([#36](https://github.com/GhostPunishR/RavenCore/pull/36)). Elle prend en charge le MBC30 de *Pocket Monsters Crystal Version* (0.13.0). Les états GBA passent au format 17 : les anciens se rechargent, mais un état GBA pris avec cette version ne se recharge plus dans une version antérieure de RavenEmu. L'API C gagne les codes de triche, la GBC d'une Game Boy Advance, les couleurs des jeux Game Boy sur GBC et un vrai BIOS GBA facultatif, que l'application sert désormais (voir **Paramètres → Console** et **Codes de triche** ci-dessus). Avant elle, la 0.11.0 ([#33](https://github.com/GhostPunishR/RavenCore/pull/33)) : câble distant (`ravenemu_remote_link_*`, apporté par la 0.9.0, [#31](https://github.com/GhostPunishR/RavenCore/pull/31)) et `ravenemu_link_wanted`. La 0.10.0 a corrigé les échanges Pokémon par le câble sans fil, qui finissaient en « Erreur de communication » : le téléphone qui ne cadence pas attend que son jeu ait traité le transfert précédent ([#32](https://github.com/GhostPunishR/RavenCore/pull/32)). Le protocole du câble passe en version 2 : les deux téléphones doivent avoir au moins cette version. La 0.11.0 corrige la même erreur sur un Wi-Fi plus lent : en Game Boy Advance, le téléphone qui ne cadence pas garde le pas de l'autre au lieu de prendre des images d'avance. API C toujours en version 0, avec des ajouts seulement.
  - Les couleurs des jeux Game Boy sur GBC que RavenCore compile viennent des tables de The Cutting Room Floor, sous licence CC BY 3.0 : **Réglages → À propos → Licences et crédits** les attribue.

### Modifié

- **Image plus fluide**, d'après le calage sur l'écran de RetroArch, avec un code écrit pour RavenEmu. Avant, un minuteur à la cadence de la console (59,73 Hz) ne tombait jamais juste sur l'écran : une image restait affichée deux fois toutes les 3,7 s à 60 Hz, et l'image hésitait sans cesse à 90 Hz.
  - Sur un écran à 60 Hz ou 120 Hz, le lecteur émule une image toutes les une ou deux synchronisations, calées sur l'écran (Choreographer). Le jeu tourne 0,46 % plus vite que la console, et le son suit cette vitesse.
  - Pendant une partie, RavenEmu demande une fréquence d'écran adaptée : il garde celle de l'écran si elle convient, sinon il prend la plus haute qui convient (120 Hz plutôt que 90 Hz). Depuis Android 12, seulement une fréquence vers laquelle l'écran passe sans couper l'image.
  - L'écran ne se met plus en veille tant que le jeu tourne, même joué à la manette.
  - Les deux jeux reliés sur un même téléphone en profitent aussi. Voir [Affichage et audio](wiki/Affichage-et-audio.md#fluidité).
- RetroAchievements : les notifications prennent le style du PC. Le badge descend du haut de l'écran (ou monte du bas), puis un bandeau s'ouvre de part et d'autre avec un en-tête et le titre en grand. Il reste affiché, puis se replie dans le badge, qui repart. Un succès débloqué ou un jeu terminé a un cadre et un en-tête dorés.
- RetroAchievements : au lancement d'un jeu reconnu, le bandeau montre l'icône du jeu, son titre et le nombre de succès disponibles. Si l'image n'arrive pas dans les 2 secondes, une étoile la remplace.
- Commandes : les boutons touchés et la manette atteignent le jeu juste avant l'image suivante, sans attendre la fin de l'image en cours. Le résultat en jeu est le même ; c'est ce qui permet à une image d'attendre l'autre téléphone sans bloquer l'interface.
- Commandes : un appui plus bref qu'une image compte désormais pour le jeu pendant une image. Avant, relâché avant le début de l'image suivante, il pouvait passer inaperçu.
- Sources rangées par rôle, tests en miroir : Android (`engine`, `player`, `audio`, `library`, `saves`, `retro`, `link`, `wireless`, `settings`, `deltaskin`) et interface partagée (`theme`, `library`, `player`, `audio`, `saves`, `retro`, `link`, `wireless`, `settings`, `about`) ; voir [ARCHITECTURE.md](ARCHITECTURE.md). Aucun changement de comportement : même identité d'application, mêmes données. Une règle de CI vérifie que chaque fonction native Kotlin a son symbole JNI.
- Câble link sans fil : sur Android 14 et plus, la découverte suit chaque téléphone par `registerServiceInfoCallback`, à la place de `resolveService`, déclaré obsolète. Réglage coupé, plus aucune vérification ne tourne pendant la partie. Prêt pour Android 17 : en ciblant son SDK, l'accès au réseau local sera demandé une fois par jeu ; d'ici là, rien n'est déclaré ni demandé, comme le veut Google.
- Sauvegarde batterie : en plus de la mise en pause de l'application, elle est faite à son passage en arrière-plan.
- RetroAchievements : le son des succès devient un court carillon, le même que sur PC. Quatre notes montantes sont créées par RavenEmu, sans fichier son. Le carillon est mélangé au son du jeu : il suit son volume, se coupe avec lui et s'arrête avec la pause. Il remplace le bip du canal des notifications, que le mode silencieux coupait. Il est activé par défaut ; **Son des succès** le coupe.

## v0.2.0 - bêta - 2026-10-21

Deuxième bêta. Elle épingle RavenCore 0.8.0 et prépare le mode Hardcore de RetroAchievements, qui reste verrouillé en attendant la validation du service.

### RavenCore

- RavenCore épinglé à la version 0.8.0, commit `9fd041c6bc0b2a49357c93dd5fae707395c44d63`. La carte mémoire RetroAchievements de la Game Boy et de la Game Boy Color est complète : la banque de ROM paginée (0x4000-0x7FFF) et les registres d'E/S (0xFF00-0xFF7F) sont lus comme par le CPU, et un succès qui les lit n'est plus signalé non pris en charge. API C (version 0) et formats d'états (GB/GBC 11, GBA 16) inchangés.

### Ajouté

- Première session iOS raccordée à l'interface partagée : import Fichiers de ROM GB/GBC/GBA, bibliothèque persistante par SHA-256, commandes tactiles, images natives et audio AVAudioEngine. Réglages audio, affichage et commandes persistés ; les services absents sont masqués.
- iOS : sauvegarde batterie atomique périodique et avant pause/suspension, quatre emplacements d'état, import `.sav` avec confirmation et export au nom de la ROM. Pause/menu et interruptions relâchent les commandes.
- CI iOS : construction de l'application Xcode complète, XCTest sur simulateur avec programmes synthétiques et artefact `ravenemu-ios-simulator`. Aucune IPA signée pour iPhone ; audio, performances et parcours sur appareil restent à valider.

- RetroAchievements : états de synchronisation par succès (local, en attente, confirmé), compteur des demandes en attente, recherche, tris par progression/date, dates de déblocage et activité en jeu (Rich Presence).
- RetroAchievements : consultation des classements (20 meilleurs scores ou autour du compte), chargement/réessai et dernier résultat avec score, record personnel et rang. Les soumissions nécessitent le Hardcore, qui reste verrouillé en attente de validation externe.
- Bibliothèque, menu **⋮** : **Actualiser la bibliothèque de jeux** relit la bibliothèque et ses jaquettes, et relance la recherche des jaquettes manquantes si la recherche en ligne est activée. **À propos** quitte ce menu ; il reste dans **Paramètres**.
- Sauvegardes : **Exporter toutes les sauvegardes (.zip)** passe de la fiche d'un jeu au menu **⋮** de la bibliothèque. L'archive réunit tous les jeux qui ont une sauvegarde, un dossier par jeu. Dans la fiche d'un jeu, **Importer** retrouve le dossier de ce jeu dans cette archive.
- Sauvegardes : l'export d'un jeu propose `.sav` ou `.srm` (RetroArch), avec le même contenu. L'import accepte aussi les `.srm`.
- Menu en jeu : l'entrée RetroAchievements devient un encart du compte. Il affiche l'avatar, le nom, les points Softcore puis Hardcore, la progression du jeu en cours et le mode actif. Hors connexion, il invite à se connecter ou affiche la raison du refus. Le toucher ouvre le tableau de bord.
- RetroAchievements : réglages persistants des popups (activation des succès et des progressions séparée, haut/bas, durées, son facultatif), bilan de jeu terminé avec image et distinction Softcore/Hardcore.

- **Jouer à deux sur un téléphone (câble link).** Depuis la fiche d'un jeu, **Jouer à deux** lance un second jeu en même temps que le premier, relié par un câble link virtuel : deux jeux Game Boy ou Game Boy Color, ou deux jeux Game Boy Advance, différents. Un seul jeu est affiché, en grand ; le bouton **⇄ Joueur 2** de la barre passe à l'autre, qui continue de tourner. Le jeu affiché reçoit les commandes tactiles et la manette, et seul son son est joué. Chaque jeu garde sa propre sauvegarde. Les états instantanés ne sont pas proposés à deux. Le câble vient de RavenCore 0.5.0 (`ravenemu_link_*`) ; voir la page [Jouer à deux](wiki/Jouer-a-deux.md).
- Capteurs de cartouche sur Android : le gyroscope du téléphone pour WarioWare: Twisted!, son accéléromètre pour Yoshi Topsy-Turvy, Koro Koro Puzzle et les cartouches Game Boy MBC7 (Kirby Tilt 'n' Tumble), son capteur de lumière pour Boktai 1 à 3. Les axes suivent l'orientation de l'écran. Les capteurs ne sont écoutés que pendant la partie, et seulement ceux de la cartouche chargée.
- Réglages, page Interface : **Capteurs du téléphone** (activé par défaut), **Soleil automatique (Boktai)** et un niveau de soleil manuel, de 0 à 100 %. Le niveau manuel s'applique quand le soleil automatique est coupé ou que le téléphone n'a pas de capteur de lumière. En automatique, il faut la lumière du jour : de 1 000 lx (une pièce bien éclairée, aucun soleil) à 100 000 lx (plein soleil), sur une échelle logarithmique.

- Hardcore, en préparation (toujours verrouillé en attente de la validation de RetroAchievements) : le jeu attend la connexion du compte et l'identification de la ROM avant d'avancer, puis redémarre depuis l'allumage. Sans réponse du serveur, il attend et l'application réessaie ; une ROM inconnue ou un refus du serveur laissent jouer sans succès, avec la raison. Si le redémarrage échoue ou si le SDK ne peut pas évaluer une image, le Hardcore est quitté et le réglage repasse en Softcore. Le chargement d'un état est refusé dès que le Hardcore est demandé, au plus près de la restauration native.

### Corrigé

- RetroAchievements : un jeu non reconnu, un serveur injoignable et un refus du serveur ne donnent plus le même message (« Succès indisponibles pour cette ROM, ou connexion impossible ») : chacun a le sien, et un refus donne la raison du serveur.
- RetroAchievements : l'identifiant du client (User-Agent) suit le build — version numérique de l'application, Android et architecture, versions de RavenCore et de rcheevos — au lieu d'une valeur figée (`RavenEmu/0.1.0-beta (Android) rcheevos/12.5.0`, et `RavenEmu/Preview` pour les images). Les images ne sont plus acceptées que de `media.retroachievements.org`, seul hôte d'images annoncé dans la politique de confidentialité.
- RetroAchievements : la session d'un jeu s'ouvre au lancement et se ferme en quittant le lecteur. La bibliothèque n'affiche plus les succès du dernier jeu, et **Réessayer** hors partie reconnecte le compte sans rouvrir de session pour ce jeu. Importer une ROM n'ouvre plus de session. Le tri et le nombre de succès affichés repartent de zéro pour chaque jeu.
- RetroAchievements : un refus de connexion affiche la raison donnée par le serveur (mot de passe incorrect, compte bloqué…) au lieu d'un message générique. Sans réponse du serveur, le message indique de vérifier le réseau.
- Hardcore : quand le redémarrage du jeu échoue et que l'application repasse en Softcore, le réglage **Hardcore** est aussi désactivé. Le lancement suivant ne redemande plus le Hardcore.
- RetroAchievements : l'application ne plante plus quand le client RetroAchievements se ferme (changement de jeu, déconnexion, retour à la bibliothèque) alors que le dernier succès d'un jeu vient d'être confirmé pendant une pause. Le défaut est dans le SDK rcheevos épinglé ; le même correctif local que RavenEmu PC est appliqué à la compilation (`native/cmake/rcheevos_safety.cmake`).
- RetroAchievements : le journal des succès hors ligne ne garde plus une entrée par tentative d'envoi. Une seule entrée par succès est conservée, la plus récente. La réponse « User already has… » confirme le succès, comme dans rcheevos, et une confirmation retire toutes les tentatives du même succès, y compris celles déjà enregistrées par les versions précédentes. Le compteur « en attente » se vide donc après la synchronisation, et le journal ne se remplit plus de tentatives périmées.
- RetroAchievements : le pont lit le véritable objet de résultat des classements, copie les données avant leur libération et conserve le rang reçu. Les notifications d'un compte ou d'un jeu précédent sont retirées sans casser la file d'affichage.
- Hardcore préparé : identifiant HTTP à version numérique, restauration d'état sérialisée avec les changements de mode et retour en Softcore si le redémarrage requis échoue. Le verrou d'approbation reste fermé.

- RetroAchievements : le popup garde la valeur de progression lisible même avec un titre de succès long. Les indicateurs sont effacés à la déconnexion ou au remplacement de la session, même sans événement de disparition du SDK.
- RetroAchievements : les hausses mesurées des différents succès passent à tour de rôle dans le popup, avec deux secondes par tour. Un succès fréquemment mis à jour ne masque plus les autres et les valeurs déjà atteintes dans la session ne relancent plus continuellement la notification.
- RetroAchievements : une reconnexion crée un nouveau journal de session après la révocation de la déconnexion ; les anciens callbacks ne peuvent pas réécrire le journal.
- Fiche d'un jeu : elle s'ouvre directement à sa hauteur, avec **Jouer** et **Jouer à deux** juste sous la jaquette. Elle ne remonte plus jusqu'en haut de l'écran quand on la tire, et le premier appui sur un bouton compte, même pendant que la fiche se replace. Elle se ferme toujours en la faisant glisser vers le bas.
- Export `.sav` : le nom proposé reprend le nom complet de la ROM en remplaçant son extension par `.sav`, en conservant les espaces, accents, parenthèses et noms longs.
- Sauvegardes : lancements, imports et exports sont exclus mutuellement jusqu'à la fin de leur mise à jour d'interface, y compris pendant le sélecteur de fichiers. Une paire link encore en mémoire est libérée avant un transfert.
- Miniatures des états : contrôle des dimensions PNG avant décodage et réduction de résolution ; une miniature importée invalide est ignorée sans perdre son état associé.
- Manettes : plusieurs touches ou axes commandant le même bouton restent actifs jusqu'au relâchement de leur dernière source. Les touches sont interceptées par l'API publique Window.Callback.
- Vérifications : les tests communs sont activés sur JVM et exécutés en CI avec Android Lint.

- GBA : The Legend of Zelda (Classic NES Series) affichait « GAME PAK ERROR » au démarrage. Il démarre avec RavenCore 0.3.0, qui laisse vide la zone SRAM des cartouches à EEPROM. Les autres jeux de la série font le même test.
- GBA : dans Pokémon Émeraude, le brouillard d'une arène masquait entièrement le décor. RavenCore 0.3.1 mélange les objets semi-transparents au décor même dans une fenêtre qui coupe les effets spéciaux, comme la console.
- GBA : GTA Advance restait sur un écran noir après le choix du nom d'une nouvelle partie. RavenCore 0.4.1 ne relance plus un DMA déjà actif quand le jeu réécrit son contrôle.
- GBA : l'heure réglée par un jeu sur l'horloge de la cartouche revenait à celle du téléphone au lancement suivant et après une réinitialisation. RavenCore 0.4.1 la garde dans la sauvegarde `.sav`, qui gagne pour cela 16 octets sur les jeux à horloge (Pokémon Rubis, Saphir et Émeraude, Boktai), au format de mGBA. Les anciennes sauvegardes se chargent comme avant.
- Sauvegarde perdue après une réinitialisation : sauvegarder dans le jeu, réinitialiser avant l'enregistrement automatique puis quitter perdait la sauvegarde, sur GB, GBC et GBA. Avec RavenCore 0.4.1, une écriture en attente reste à enregistrer après la réinitialisation.

### Modifié

- RavenCore épinglé au commit `241f56c3564ca1389813753d5c13dd931771fe40` (base 0.7.1, [correctif RTC Pokémon/CFRU #28](https://github.com/GhostPunishR/RavenCore/pull/28), sans nouveau tag). Détection de certains pilotes d'horloge sans marqueur Seiko, corrections du protocole RTC, des modes 12/24 heures et des écritures de calendrier. API C et formats d'états inchangés ; les anciennes sauvegardes Flash sont conservées, avec ajout des 16 octets RTC pour les cartouches nouvellement détectées. Un ancien état créé sans RTC peut nécessiter de reprendre depuis la sauvegarde normale du jeu. L'intégration est vérifiée sur cartouches synthétiques ; Unbound reste à essayer sur appareil avec la ROM exacte.

- Barre de diagnostic du lecteur, seul ou à deux : les mesures sont écrites en blanc, et les FPS n'indiquent plus que la cadence obtenue (« FPS 59.7 »), sans la cadence visée.
- RavenCore épinglé à la version 0.7.1, commit `8f682a121b0ce2dc1d5c4777fc602e8f449110b5`. Le cœur GBA relit ses registres d'E/S et son port série comme la console, lève le drapeau de H-Blank à son instant, sort du Halt du BIOS 27 cycles après l'IRQ, comme la console, et remet à zéro les registres du son quand le jeu le coupe. La lecture de la mémoire suivie par RetroAchievements copie par blocs : environ 16 fois plus rapide sur GBA, aux mêmes octets. Les états GBA passent au format 16 et relisent les formats 15 à 11 ; un état GBA enregistré par cette version ne se recharge plus dans une version antérieure. L'API C ne change pas.
- Avec RavenCore 0.6.0, le câble link relie Pokémon Émeraude et Rubis ou Saphir : le BIOS GBA laisse passer les IRQ pendant IntrWait et ses longues copies, comme sur console, si bien que Rubis ne perd plus le compte de ses transferts. Les IRQ et les timers GBA prennent effet au cycle de la console. Les états GBA passent au format 15 et relisent les formats 14 à 11 ; un état GBA enregistré par cette version ne se recharge plus dans une version antérieure. L'API C ne change pas.
- Avec RavenCore 0.5.2, les fonctions ArcTan, ArcTan2 et Div du BIOS GBA rendent les valeurs de la console : les jeux qui calculent un angle avec ArcTan2 obtiennent exactement celui de la GBA.
- Avec RavenCore 0.5.1, les multiplications GBA (MULS, UMULLS, SMLALS…) laissent dans le drapeau C la valeur que produit le multiplieur de la console.
- Avec RavenCore 0.5.0, le cœur GBA émule le tampon de préchargement de la cartouche et compte le temps du processeur au cycle près : les jeux tournent à la cadence de la console, au prix d'environ 5 % de calcul en plus sur Pokémon Émeraude. Il émule aussi le câble link GBA (modes multijoueur et normal). L'API C reste en version 0 et gagne les fonctions `ravenemu_link_*`. Les états GBA passent au format 14 et relisent les formats 13, 12 et 11 ; un état GBA enregistré par cette version ne se recharge plus dans une version antérieure.
- Avec RavenCore 0.4.1, le cœur GBA était devenu environ 12 % plus rapide ; l'API C gagnait depuis la 0.2.0 les fonctions des capteurs de cartouche. Les états GB/GBC restent au format 11.
- Pont natif : RavenCore est déclaré à FetchContent sous le nom `ravencore`, et non plus `ravenemu_cores`, l'ancien nom de RavenCore. Ses fichiers de compilation passent donc de `_deps/ravenemu_cores-*` à `_deps/ravencore-*`, et le projet iOS cherche ses bibliothèques dans `_deps/ravencore-build`. L'option `RAVENEMU_BUILD_TESTS`, retirée de RavenCore 0.4.0, n'est plus réglée.
- Pont natif : `native/cmake/NeutralBridge.cmake` est retiré. RavenCore expose désormais directement les noms `ravenemu_*` : JNI et Swift utilisent son header tel quel, et le dossier `include/` lu par Xcode et la CI ne change pas.
- Code : `MainActivity.kt` et `RavenEmuApp.kt` sont découpés en fichiers par responsabilité (lecteur, emplacements d'état, transferts de sauvegardes, jaquettes, RetroAchievements, composants de la bibliothèque), sans changement de comportement, de textes ni de formats.

## v0.1.0 - bêta - 2026-10-15

Première base du dépôt autonome RavenEmu. Cette version rassemble l'application multiplateforme et ses outils ; les fonctionnalités ci-dessous décrivent le contenu livré, sans affirmer une validation sur tous les jeux ou appareils.

### Application et plateformes

- Interface Compose Multiplatform partagée entre Android et iOS : thème sombre, bibliothèque, navigation par console, recherche, grille/liste, fiche de jeu, paramètres et pages légales.
- Android 8.0 minimum, application nommée RavenEmu, identifiant `com.ravenemu.preview`, paquets `com.ravenemu.android` et `com.ravenemu.shared`.
- Hôte iOS SwiftUI et projet XcodeGen, framework `RavenShared`, adaptateur Swift et compilation native pour simulateur/appareil Apple. Le lecteur iOS complet, les imports et la persistance restent à connecter.

### Bibliothèque et import

- Import Android d'un fichier ou d'un dossier de ROM Game Boy, Game Boy Color et Game Boy Advance via le sélecteur système, avec parcours borné et récapitulatif.
- Validation de la console et du contenu, rejet des fichiers invalides ou trop volumineux, gestion des doublons, copie privée persistante et index JSON atomique.
- Identité des jeux par SHA-256 du contenu ; l'extension seule ne décide pas de la console GB/GBC.
- Jaquettes manuelles et téléchargement facultatif depuis le catalogue Libretro, désactivé par défaut ; cache et contrôles de provenance.

### Lecteur, audio et commandes

- Moteurs maison GB/GBC/GBA fournis par RavenCore, vidéo ARGB8888 et audio PCM16 via la même API C.
- Cadence à la nanoseconde sur un thread dédié, réutilisation des tampons d'image, rattrapage borné et suspension à la fermeture ou en arrière-plan.
- Rééchantillonnage audio à bande limitée, préremplissage, régulation de dérive et fondu de démarrage ; diagnostic exportable des performances audio/vidéo.
- Commandes tactiles avec croix, diagonales, A/B, Start/Select et L/R pour GBA ; manettes Android et réinitialisation des entrées au changement de cycle de vie.
- Réglages audio, palettes monochromes, luminosité/contraste, correction des couleurs GBC/GBA, diagnostics, taille/écartement/style des commandes et vibration.
- Import, validation, stockage, sélection et rendu portrait des skins `.deltaskin`, avec repli vers les commandes natives ; aucun skin fourni.

### Sauvegardes

- Sauvegardes batterie atomiques par ROM, sauvegarde automatique et restauration au chargement.
- Quatre emplacements d'état avec miniatures ; erreurs et incompatibilités signalées sans écraser silencieusement les données.
- Export/import `.sav` et ZIP `RavenEmu-GB-Saves`, sans ROM, avec vérification d'identité, de tailles et d'empreintes, aperçu des conflits et restauration en cas d'échec d'écriture.
- Import conservé pour les archives historiques. Formats d'états inchangés : GB/GBC 11 et GBA 12, ce dernier relisant le format 11.

### RetroAchievements

- Intégration Android du SDK officiel rcheevos 12.5.0, épinglé au commit `1433173220a7eaede6a9ed7a18e94117be1821e0`.
- Authentification facultative, jeton chiffré avec Android Keystore, tableau de bord, profil, points, badges, filtres, notifications et journal chiffré des demandes de déblocage à reprendre.
- Transport HTTPS borné vers les hôtes autorisés ; aucune ROM ni sauvegarde envoyée au service, aucun mot de passe conservé.
- Mode Softcore disponible ; Hardcore reste conditionné à l'approbation prévue dans le code et désactivé dans cette bêta. Les déblocages synchronisés restent à valider avec un compte et une ROM reconnue sur téléphone.

### Dépôt autonome et construction

- Modules `androidApp/`, `shared/`, `iosApp/`, `native/` et `policy/` déplacés à la racine, sans importer les anciens modules Android.
- Gradle Wrapper complet avec JAR et empreinte de distribution, configuration Gradle et documents légaux nécessaires à la génération des textes intégrés.
- Chemins des builds Android/iOS, des scripts Swift/XcodeGen, des sources légales, de la CI et des artefacts adaptés à la nouvelle racine.
- RavenCore épinglé au commit `bad9ade53076c3c44768cfe2599eeb55c996c434` : moteurs 0.1.2 et API C neutre `ravenemu_*`, après le nettoyage des marqueurs de génération.
- Workflows Android, framework/SDK natif iOS, vérification Swift, tests de liaison native et règles du dépôt ; actions et sources natives épinglées par SHA.
- Kit contributeur, modèles d'issues et de PR, code de conduite, politique de sécurité, guides d'architecture/construction/distribution, licence AGPL-3.0, confidentialité et conditions d'utilisation.
- Sources du site statique et du wiki conservées avec leurs assets ; synchronisation du Wiki GitHub lorsqu'il est accessible et initialisé.

### Compatibilité et limites

- Le déplacement ne change ni l'identifiant Android, ni les préférences et clés de stockage, ni les formats des sauvegardes. Le certificat d'une bêta Debug dépend du build : exporter les sauvegardes avant toute désinstallation.
- Aucun jeu, ROM, BIOS commercial, skin tiers ou secret n'est fourni. Les tests emploient des données synthétiques et des dépendances de test adaptées.
- Android reste en bêta ; les performances et la compatibilité GBC/GBA ainsi que RetroAchievements nécessitent une validation sur appareil. iOS n'est pas encore un lecteur complet et aucun binaire iOS signé n'est distribué.
