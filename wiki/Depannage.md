# Dépannage

Les vérifications suivantes concernent l'application Android native. Commencez par relever le **numéro de version de RavenEmu** (ou le commit pour un APK de développement), votre appareil et la version Android.

## Le téléchargement Android est introuvable

- Ouvrez la [dernière version officielle](https://github.com/GhostPunishR/RavenEmu/releases/latest) et choisissez `RavenEmu-X.Y.Z.apk` dans « Assets ». Le téléchargement ne nécessite pas de compte GitHub.
- Les préversions `android-beta-N` et les artefacts GitHub Actions sont distincts de la version officielle. Voir [Installation](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Installation.md) pour l'APK de développement.

## L'APK ne s'installe pas

Vérifiez Android 8.0 minimum, un téléphone ARM64, l'espace libre et l'autorisation d'installer depuis la source utilisée. L'APK officiel s'ouvre directement : il n'est pas nécessaire d'extraire un ZIP.

Si Android refuse une mise à jour, vérifiez que vous utilisez l'APK officiel et que sa version n'est pas plus ancienne que celle déjà installée. **Exportez vos sauvegardes avant toute désinstallation.** Si vous passez de la bêta ou de RavenEmu Dev à la version officielle, consultez les [étapes de transfert](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Installation.md#reprendre-ses-sauvegardes).

## Un jeu n'apparaît pas

- Importez le fichier avec **+** ou le dossier avec **⋮ → Importer un dossier**.
- Vérifiez l'extension `.gb`, `.gbc` ou `.gba`, la validité et la taille maximale de 32 Mio.
- Lisez le bilan : doublons, ROM invalides, fichiers illisibles ou limites de parcours.
- Essayez l'import direct d'une ROM ou un sous-dossier plus petit.

La bibliothèque garde une copie privée ; elle n'est pas une surveillance permanente du dossier d'origine. Une nouvelle ROM copiée dans ce dossier doit être importée.

## La console ou la jaquette semble incorrecte

GB/GBC est décidé par l'en-tête. Un fichier `.gb` peut être classé en Game Boy Color.

L'application ne télécharge aucune jaquette : choisissez une image dans la fiche du jeu. Une jaquette importée avant la correction de leur qualité reste floue : choisissez-la à nouveau.

## Écran noir ou jeu lent

- Essayez la [dernière version officielle](https://github.com/GhostPunishR/RavenEmu/releases/latest), pas un ancien APK de test.
- Démarrez sans charger un état ancien ou incompatible.
- Notez la console, la région/révision et le résultat avec un autre jeu autorisé.
- Affichez les performances dans **Paramètres → Général**.
- Testez sans économie d'énergie ni applications lourdes en arrière-plan.

Les mesures correspondent aux frames calculées, pas aux FPS d'écran garantis. La compatibilité et les performances GBC/GBA restent en validation.

## Son absent ou craquements

Vérifiez **Activer le son**, le volume RavenEmu et le volume média Android. Le son est volontairement suspendu en arrière-plan et pendant le panneau de jeu.

Depuis la version 1.4.0, quelques coupures au début d'une partie peuvent s'arrêter d'elles-mêmes : RavenEmu allonge le délai du son quand le téléphone le coupe. Des coupures continues viennent plutôt d'un jeu trop lourd pour le téléphone : le compteur d'images par seconde le montre.

Pour un défaut reproductible, indiquez s'il survient au lancement, après un état ou pendant toute la partie. Le menu du jeu permet d'exporter le diagnostic audio. Voir [Affichage et audio](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Affichage-et-audio.md).

## Une notification gêne le jeu

Activez **Ne pas déranger pendant le jeu** dans **Paramètres → Général → Notifications** : voir [Commandes](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Commandes.md). Si des bannières s'affichent encore, masquez-les dans les réglages « Ne pas déranger » d'Android.

## Progression absente ou état refusé

Une sauvegarde normale du jeu et un état instantané sont distincts. Vérifiez que vous avez réimporté la **même ROM exacte**, pas une autre édition. Un état peut ne plus fonctionner après une évolution du moteur ou un reclassement GB vers GBC.

Les exports ZIP doivent correspondre au SHA-256 du jeu cible. Un `.sav` ou `.srm` brut nécessite une confirmation explicite. Ne désinstallez pas pour résoudre ce problème sans avoir exporté la progression encore accessible. Voir [Sauvegardes et états](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Sauvegardes-et-etats.md).

## RetroAchievements ou skins

La reconnaissance et l'attribution des succès restent à valider : voir [RetroAchievements](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/RetroAchievements.md). L’import des skins `.deltaskin` est accessible dans Paramètres > Interface sur Android. Si un skin ne se charge pas, vérifiez son manifeste, sa représentation portrait et les limites de taille ; le lecteur peut revenir aux commandes natives.

## Signaler un défaut

Dans une [issue](https://github.com/GhostPunishR/RavenEmu/issues/new/choose), indiquez commit/build, appareil, Android, console, région/révision, étapes, résultat attendu et observé, réglages concernés et diagnostics utiles.

Ne joignez aucune ROM, aucun BIOS, aucun jeton ni aucune sauvegarde personnelle. Retirez les chemins et identifiants privés. Pour une vulnérabilité, utilisez un [avis de sécurité privé](https://github.com/GhostPunishR/RavenEmu/security/advisories/new).
