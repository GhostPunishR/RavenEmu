# Affichage et audio

Cette page décrit les réglages de l'application Android native. L'image passe par le pilote GLES2 et le son par AAudio, deux pilotes natifs en C. Les options des services absents ne sont pas affichées.

## Vidéo

Dans **Paramètres → Vidéo** :

| Réglage | Effet |
|---|---|
| Original | Préserve les couleurs produites par le moteur |
| DMG vert | Profil monochrome vert, uniquement pour Game Boy |
| Pocket gris | Profil monochrome gris, uniquement pour Game Boy |
| Correction des couleurs LCD : Game Boy Color | Atténue les couleurs très vives pour retrouver l'aspect plus mat de l'écran d'origine |
| Correction des couleurs LCD : Game Boy Advance | Même correction, réglée à part pour la Game Boy Advance |
| Luminosité | Ajustement de -50 à +50 |
| Contraste | Ajustement de 50 à 150 % |
| Mélange d'images : mélange de deux images | Chaque image est mélangée à la précédente : un objet qui clignote d'une image à l'autre paraît transparent, comme sur l'écran d'origine (F-Zero, Castlevania) |
| Mélange d'images : rémanence | Garde 3/8 de l'image affichée avant : une traîne plus marquée |
| Pixels entiers | L'image prend un multiple entier de sa taille : tous les pixels sont identiques, avec des bords noirs autour |
| Compteur d'images par seconde (après la version 1.3.0) | Affiche sur l'image les images de la console jouées chaque seconde et la vitesse du jeu : 100 % est celle de la vraie console, moins veut dire que le téléphone ne suit pas |
| Rétablir l'affichage d'origine | Original, corrections LCD et mélange coupés, pixels entiers et compteur coupés, luminosité 0 et contraste 100 % |

Les jeux GBC et GBA restent en couleur : les profils DMG vert et Pocket gris ne les concernent pas. La correction LCD, désactivée par défaut, ne touche jamais un jeu Game Boy. Luminosité et contraste s'appliquent aux trois consoles.

### Shaders RetroArch (.glslp)

**Paramètres → Vidéo → Shaders** dessine l'image avec un preset GLSL de RetroArch : écrans CRT (crt-geom, crt-easymode…), grilles LCD, agrandissement xBR ou ScaleFX. **Aucun shader n'est fourni** : importez le vôtre.

1. Téléchargez un pack, par exemple l'archive `.zip` du dépôt [libretro/glsl-shaders](https://github.com/libretro/glsl-shaders) (bouton *Code → Download ZIP*).
2. Touchez **Importer un .zip** (ou **Importer un dossier**) : seuls les presets `.glslp`, leurs shaders `.glsl`, leurs images et les fichiers de licence sont copiés dans l'espace privé de l'application.
3. **Choisir un preset…** propose les dossiers du pack, puis leurs presets. **Paramètres du shader** règle les valeurs que le preset propose (`#pragma parameter`) ; **Valeurs du preset** les remet. **Aucun shader : effets intégrés** revient aux réglages ci-dessus.

Le preset s'applique au retour dans le jeu. S'il ne se charge pas ou ne compile pas, un message le dit et l'image reste dessinée sans lui. Avec un shader, la luminosité, le contraste et l'effet d'écran intégré attendent ; les pixels entiers et le cadrage restent. **Rétablir l'affichage d'origine** retire aussi le shader.

Limites : les presets `.slangp` (format Vulkan) ne sont pas pris en charge ; un shader qui demande une image en virgule flottante ou sRGB est dessiné en 8 bits ; les modes de répétition d'une texture dépendent de l'extension `GL_OES_texture_npot` du téléphone ; les shaders les plus lourds (crt-royale) peuvent ralentir le jeu.

Le lecteur respecte les dimensions fournies par le moteur et affiche l'image sans lissage : **160 × 144** pour GB/GBC, **240 × 160** pour GBA. Le mélange d'images s'applique après les couleurs et la correction LCD, aussi aux deux jeux reliés sur un même téléphone ; les pixels entiers ne changent rien avec un skin Delta, qui place lui-même l'image.

### Capture d'écran

Dans la version qui suivra la 1.3.0, le menu du jeu propose **Capture d'écran**. L'image du jeu est enregistrée en PNG, agrandie sans flou, sans les commandes ni les menus. Elle garde les couleurs du jeu, mais pas le shader, la luminosité ni le contraste.

- Android 10 et plus : dans la galerie, dossier **Images/RavenEmu**.
- Android 8 et 9 : dans le dossier Images de RavenEmu, qui disparaît avec l'application si vous la désinstallez.

Le fichier porte le nom du jeu, la date et l'heure. RavenEmu ne demande aucune autorisation.

## Fluidité

La console affiche 59,73 images par seconde, et l'écran du téléphone bat le plus souvent à 60, 90 ou 120 Hz. Pour qu'un défilement reste net, chaque image du jeu doit rester à l'écran le même temps.

- **Image calée sur l'écran.** Sur un écran à 60 Hz, le lecteur émule une image par rafraîchissement, et une image tous les deux rafraîchissements à 120 Hz. L'image est prête au milieu de l'intervalle entre deux rafraîchissements, le plus loin possible de chacun. Le jeu tourne alors 0,46 % plus vite que la console. Le son suit la même vitesse : l'écart de hauteur ne s'entend pas.
- **Fréquence de l'écran.** Pendant une partie, RavenEmu demande une fréquence que la cadence du jeu divise juste. Il garde celle de l'écran si elle convient, sinon il prend la plus haute qui convient : 120 Hz plutôt que 90 Hz. Depuis Android 12, il ne choisit qu'une fréquence vers laquelle l'écran passe sans couper l'image. Hors du lecteur, le système reprend la main.
- **Écran allumé.** Tant que le jeu tourne, l'écran ne se met pas en veille, même joué à la manette. Le menu du jeu ouvert, la veille reprend.

Un écran qu'aucune fréquence ne cale (écart de plus de 5 %) garde l'ancienne cadence : le minuteur de la console, avec rattrapage des images en retard.

## Audio

Dans **Paramètres → Audio**, activez ou coupez le son et réglez son volume de 0 à 100 %. Couper le son ne désactive pas l'horloge d'émulation.

Le moteur fournit de l'audio stéréo PCM16. Android le joue via AAudio, avec rééchantillonnage à bande limitée, préremplissage et régulation de dérive. Le jeu et le son sont suspendus quand l'application passe en arrière-plan ou que le panneau de jeu est ouvert.

Après la version 1.3.0, le délai du son s'adapte au téléphone. Il reste au plus court tant que tout va bien ; si le téléphone coupe le son, il s'allonge un peu, jusqu'au jeu suivant. Il n'y a rien à régler.

Les corrections audio doivent être évaluées à l'écoute sur appareil. Une compilation réussie ne prouve pas la qualité du son.

## Diagnostics

Après la version 1.3.0, **Paramètres → Vidéo → Taille et réglages → Compteur d'images par seconde** affiche la vitesse du jeu sur l'image. Il compte les images calculées par la console, **pas celles que l'écran affiche** : 60 FPS et 100 % veulent dire que le téléphone suit.

Pour les craquements, décalages ou lenteurs, consultez [Dépannage](https://github.com/GhostPunishR/RavenEmu/blob/main/wiki/Depannage.md).

Sources : [réglages](https://github.com/GhostPunishR/RavenEmu/blob/main/android/src/main/java/com/ravenemu/app/ui/settings/PlaybackSettingsActivity.java) et [pilote audio](https://github.com/GhostPunishR/RavenEmu/blob/main/android/src/main/cpp/hardware/audio/aaudio/aaudio_driver.c).
