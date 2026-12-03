# Installation

## Installer la version officielle

RavenEmu fonctionne sur un téléphone ARM64 (`arm64-v8a`) sous Android 8.0 ou plus récent.

1. Ouvrez la [dernière version officielle](https://github.com/GhostPunishR/RavenEmu/releases/latest), sans compte GitHub.
2. Dans « Assets », téléchargez `RavenEmu-X.Y.Z.apk`, signé avec la clé de RavenEmu. Les sources correspondantes et le fichier de sommes de contrôle `SHA256SUMS.txt` sont disponibles au même endroit.
3. Ouvrez l'APK et, si Android le demande, autorisez l'installation depuis la source utilisée. Lancez RavenEmu et [importez vos propres ROM](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Premiers-pas.md).

## Reprendre ses sauvegardes

La version officielle (`com.ravenemu`) s'installe à côté de l'ancienne bêta (`com.ravenemu.preview`) et de la version de développement (`com.ravenemu.dev`). Elle ne récupère pas leurs données automatiquement.

1. Dans l'ancienne application, exportez les **sauvegardes de cartouche** des jeux à conserver (fichiers `.sav` ou `.srm`). Gardez une copie en dehors du stockage privé de cette application.
2. Dans la version officielle, importez la même ROM, puis importez la sauvegarde depuis la fiche du jeu. Les états instantanés de la bêta ne sont pas compatibles.
3. Vérifiez que vous retrouvez votre progression avant de désinstaller l'ancienne application.

Voir [Sauvegardes et états](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Sauvegardes-et-etats.md) pour les options d'export et d'import.

## APK de développement

Pour tester un changement non publié, connectez-vous à GitHub et ouvrez la [dernière compilation réussie de `main`](https://github.com/GhostPunishR/RavenEmu/actions/workflows/ci-applications.yml?query=branch%3Amain+is%3Asuccess). Dans « Artifacts », téléchargez `ravenemu-android-dev-arm64` et extrayez `android-debug.apk` du ZIP. L'artefact est conservé 7 jours. Cet APK utilise une clé de débogage, pas la clé de la version officielle.

Voir [RELEASING.md](https://github.com/GhostPunishR/RavenEmu/blob/main/RELEASING.md) pour le processus de distribution.
