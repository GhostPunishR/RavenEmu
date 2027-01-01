# RavenEmu

Bienvenue dans la documentation de **RavenEmu**, émulateur Game Boy, Game Boy Color et Game Boy Advance, avec la Nintendo DS et la Nintendo 64 à l'essai. L'application Android est native : une interface Java, un frontend C et les cores Libretro des moteurs C++20 du dépôt [RavenCore](https://github.com/GhostPunishR/RavenCore). Le projet se construit depuis la [racine du dépôt](https://github.com/GhostPunishR/RavenEmu).

Depuis le 6 novembre 2026, cette application remplace la bêta Kotlin/Compose, retirée du dépôt avec l'application iOS.

## Disponibilité

| Plateforme | État actuel |
|---|---|
| Android 8.0 et plus, ARM64 | Disponible : [télécharger l'APK officiel](https://github.com/GhostPunishR/RavenEmu/releases/latest) |
| PC (Windows, Linux, macOS) | Préversion, dans le dépôt [RavenEmuDSK](https://github.com/GhostPunishR/RavenEmuDSK) |

Pas encore dans l'application native : le câble link sans fil entre deux téléphones et le retour arrière. L'avance rapide et la capture d'écran arrivent dans la version qui suivra la 1.3.0. La compatibilité GBC/GBA, Nintendo DS et Nintendo 64, les performances sur téléphone et les déblocages RetroAchievements nécessitent encore des validations. Un build réussi n'atteste pas du fonctionnement de chaque jeu.

## Commencer

1. [Installer RavenEmu sur Android](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Installation.md)
2. [Importer un jeu et lancer une partie](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Premiers-pas.md)
3. [Sauvegarder et transférer sa progression](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Sauvegardes-et-etats.md)
4. [Régler l'image, le son et les commandes](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Affichage-et-audio.md)

## Explorer

- [Bibliothèque et ROM](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Bibliotheque-et-ROM.md)
- [Consoles et compatibilité](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Consoles-et-compatibilite.md)
- [Matrice des tests de jeux](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Compatibilite-des-jeux.md)
- [Jouer à deux (câble link) sur un téléphone](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Jouer-a-deux.md)
- [RetroAchievements](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/RetroAchievements.md)
- [Dépannage](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Depannage.md)
- [Compilation](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Compilation.md), [Architecture](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Architecture.md) et [Contribution](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Contribution.md)
- [Feuille de route](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Feuille-de-route.md)

## Version et données

La [dernière version publique](https://github.com/GhostPunishR/RavenEmu/releases/latest) s'installe sous l'identifiant `com.ravenemu`, à côté de la version de développement (`com.ravenemu.dev`) et de l'ancienne bêta (`com.ravenemu.preview`). Leurs données restent séparées : pour retrouver votre progression, exportez vos sauvegardes de cartouche depuis l'ancienne application, puis importez-les dans RavenEmu. Voir [Installation](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Installation.md) et le [changelog](https://github.com/GhostPunishR/RavenEmu/blob/main/CHANGELOG.md).

## Liens officiels

- [Compilations Android (workflow RavenEmu / Applications)](https://github.com/GhostPunishR/RavenEmu/actions/workflows/ci-applications.yml?query=branch%3Amain+is%3Asuccess)
- [Site officiel](https://ghostpunishr.github.io/RavenEmu/)
- [Présentation du projet](https://github.com/GhostPunishR/RavenEmu/blob/main/README.md)
- [Issues](https://github.com/GhostPunishR/RavenEmu/issues)

Aucun jeu n'est fourni. Exportez les sauvegardes importantes avant de désinstaller ou d'effacer les données de RavenEmu.
