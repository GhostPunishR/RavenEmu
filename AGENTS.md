# Consignes de RavenEmu : application native

> Instructions de référence pour les agents et contributeurs travaillant sur
> RavenEmu. **Lire d'abord [ARCHITECTURE.md](ARCHITECTURE.md), contrat
> et source de vérité obligatoire**, puis [MIGRATION_NATIVE.md](MIGRATION_NATIVE.md)
> et [android/README.md](android/README.md).
>
> Le 6 novembre 2026, le propriétaire a fait fusionner la migration native dans
> `main` et retirer la bêta (`androidApp/`, `shared/`, `iosApp/`, `native/`),
> iOS compris. Son code reste consultable dans l'historique git, au commit
> `de1c9cc`. **Ne pas confondre l'architecture native et une refonte de
> RavenEmu** : l'application conserve **l'identité, l'interface, les jeux et
> les données de RavenEmu**.

## Protection du README officiel et du logo — règle permanente

**Interdiction pour les agents (y compris CorvusSoftware, Codex et les agents CI) de modifier, régénérer, reformater, déplacer ou remplacer ces fichiers sans demande explicite du propriétaire ciblant précisément cette action :**

- `README.md` : présentation officielle publiée du dépôt, promue le 6 novembre 2026 depuis la maquette `README_RELEASE.md` (supprimée le 7 novembre 2026, comme les mentions d'iOS, sur demande du propriétaire) ; **intouchable** sans nouvelle demande, et **jamais actualisé automatiquement**, même lors des changements de version, badge, workflow ou fonctionnalités.
- `assets/brand/ravenemu-logo.webp` : visuel officiel de référence ; ne pas recadrer, retoucher, convertir ou substituer sans validation explicite.

**Une CI verte ou une fusion ne constitue PAS une autorisation de publication.** Les agents ne doivent jamais réécrire `README.md`, activer des affirmations de parité, créer une release ou modifier le logo de leur propre initiative. La décision finale et toute mise à jour du README appartiennent exclusivement à GhostPunishR.

Lorsqu'une tâche nécessite un changement de documentation, modifier les documents techniques concernés (`MIGRATION_NATIVE.md`, `CHANGELOG.md`, `BUILDING.md`, le wiki, etc.) **sans toucher au README protégé** ; signaler au propriétaire les ajustements de README éventuellement nécessaires. Le fichier `.github/CODEOWNERS` réclame une revue du propriétaire ; son effet bloquant dépend de l'activation des règles de protection de branche GitHub.

**`docs/` ne contient que le site GitHub Pages** (`index.html`, `assets/`, son `README.md`), sur demande du propriétaire (23 novembre 2026) : aucun autre document n'y entre. Les documents techniques vont à la racine, la documentation utilisateur dans `wiki/`. Le site suit l'état réel de l'application : le mettre à jour quand une version, l'installation ou une fonction visible change.

## Règle obligatoire : architecture finale

**Tous les agents doivent respecter [ARCHITECTURE.md](ARCHITECTURE.md).** Ce document définit la cible définitive,
les frontières des modules, le cycle de vie des sessions Libretro, les
responsabilités Java / C / C++20, la conformité visuelle, les formats de
sauvegarde et les critères de publication. Il s'applique à toute nouvelle
fonctionnalité et à tout correctif.

Ordre de référence, en cas de contradiction :

1. **Demandes explicites du propriétaire et protection des données** ;
2. **`ARCHITECTURE.md`** : règles et architecture finale ;
3. **`AGENTS.md`** : consignes de travail et contraintes des agents ;
4. **`MIGRATION_NATIVE.md`** : historique de la migration et écarts de parité ;
5. **Code de la bêta retirée** (historique git, commit `de1c9cc`) : utile comme
   référence de compatibilité et de design, sans imposer Compose/Kotlin.

Ne jamais faire évoluer le code **contre** `ARCHITECTURE.md` pour gagner du
temps. Si une exception ou un changement de structure paraît nécessaire,
exposer le besoin au propriétaire, attendre son accord, et mettre à jour
`ARCHITECTURE.md`, la documentation et les tests dans le même changement.

Les sections **1 à 8** d'`ARCHITECTURE.md` sont le contrat normatif ; la
partie « Références techniques » le complète (épinglages, protocole du câble
sans fil à reprendre, contrats de données).

## Objectif produit

- RavenEmu suit une architecture inspirée de **RetroArch Plus** :
  frontend natif, cores séparés par l'ABI publique **Libretro**, pilotes natifs
  pour l'image, le son et les entrées.
- Le frontend C reste propre à RavenEmu. Le portage ciblé autorisé des pilotes
  AAudio et GLES2 reprend désormais des portions de RetroArch : voir
  [leur provenance et leurs licences](legal/attributions/retroarch.md).
  Ne pas présenter ces portions comme le frontend complet de RetroArch.
  Tout nouvel emprunt exige une vérification de licence, la conservation
  des copyrights et des attributions, ainsi que les sources correspondantes.
- **Garder RavenCore** comme moteur d'émulation en **C++20**, en commençant par
  Game Boy, Game Boy Color et Game Boy Advance. Ne pas remplacer RavenCore par
  un autre émulateur par commodité.
- Préserver les fonctions attendues de RavenEmu : bibliothèque et jaquettes,
  sauvegardes, paramètres, affichage du jeu, menus, contrôles, skins, câble
  link et RetroAchievements. Les fonctionnalités manquantes (par exemple le
  câble sans fil) sont des travaux de parité, pas une permission de les
  supprimer. iOS a été retiré sur décision du propriétaire.

## Contrat de langages et de responsabilités

| Couche | Technologie voulue | Responsabilité |
| --- | --- | --- |
| Frontend émulation | **C** | Hôte Libretro, sessions, callbacks et orchestration native |
| Cores RavenCore | **C++20** | Exécution GB/GBC/GBA via l'ABI Libretro |
| Android | **Java + JNI + NDK** | Interface, stockage, activités, cycle de vie et accès plateforme |
| Vidéo / audio / commandes | **C natif** et pilotes Android | GLES, AAudio, contrôleurs et autres pilotes natifs |
| iOS | Retiré le 6 novembre 2026 | Ne pas annoncer de version iOS ; un futur hôte se brancherait sur l'API C du frontend |

**Aucun code applicatif Kotlin ni Compose dans `android/`.**
Ne pas introduire de fichiers `.kt`, de plugin Compose ni de module Kotlin
partagé pour reproduire l'interface. Les fichiers `.gradle.kts` sont des
**scripts de configuration Gradle**, et non une autorisation à écrire
l'application en Kotlin. Les tests JVM de `policy/` sont la seule exception
Kotlin, hors application. Les sources Kotlin de la **bêta retirée** peuvent
être **consultées comme références visuelles** dans l'historique git.

## Fidélité à l'interface RavenEmu

- L'application native **n'est pas une refonte graphique**. Reproduire en Java
  l'interface déjà validée par le propriétaire : palette sombre/violette,
  barre « Tous les jeux », recherche, boutons paramètres/ajout/options,
  grille/liste de jaquettes, navigation GB/GBC/GBA, fiche de jeu et bouton
  « Jouer », lecteur, menu de pause, réglages et commandes.
- Références visuelles, à lire avec `git show de1c9cc:<chemin>` :
  `shared/src/commonMain/kotlin/com/ravenemu/shared/RavenEmuApp.kt`,
  `shared/src/commonMain/kotlin/com/ravenemu/shared/library/LibraryComponents.kt`,
  `shared/src/commonMain/kotlin/com/ravenemu/shared/library/LibraryDialogs.kt`,
  `shared/src/commonMain/kotlin/com/ravenemu/shared/player/GbVideoScreen.kt`
  et `shared/src/commonMain/kotlin/com/ravenemu/shared/theme/RavenColors.kt`.
  **Les lire pour reproduire le design, pas pour porter Compose dans l'application.**
- Couleurs de référence : fond `#0B0C12`, surface `#191B28`,
  accent `#A78BFA`, texte `#F5F2FF`, texte atténué `#AAA2BC`.
- **Respecter les barres du téléphone** : heure, icônes d'état, encoches,
  boutons de navigation Android ou gestes, clavier et changement d'orientation.
  Utiliser les insets Android réels plutôt que des offsets fixes ; garder
  le titre en dessous de la barre d'état et le pied de page/les contrôles
  au-dessus de la navigation du système.
- Une ressemblance approximative ne suffit pas : signaler clairement
  les écarts de parité restants au lieu de déclarer l'interface identique.

## Sécurité des données et des branches

- Développer sur une branche dédiée et passer par une **pull request vers
  `main`**. Ne pas pousser directement sur `main`, fusionner ou lancer une
  publication sans demande explicite du propriétaire.
- L'application est le module **`android/`** : **`com.ravenemu`** pour
  l'APK Release publié (« RavenEmu ») et **`com.ravenemu.dev`** pour l'APK
  de développement (« RavenEmu Dev »), indépendants de la bêta
  `com.ravenemu.preview` qui peut rester installée sur les téléphones.
  Ne jamais pousser de tag `vX.Y.Z` ni lancer **RavenEmu / Release** sans demande
  explicite du propriétaire : l'un et l'autre publient une release ([RELEASING.md](RELEASING.md)).
- Ne pas lire, migrer, effacer ou écraser automatiquement les ROMs,
  sauvegardes, paramètres ou autres données de la bêta. Toute migration
  de données doit être explicite, réversible et testée.
- Les ROMs et jaquettes sont choisies par l'utilisateur. Vérifier les tailles,
  intégrités et chemins, utiliser le stockage privé et les écritures atomiques.
  Ne jamais intégrer de ROM commerciale, BIOS ou jaquette protégée.

## Numéros de version

La version de RavenEmu s'écrit **`X.Y.Z`** (par exemple `1.0.0`), en un
seul endroit : `ravenemuVersion` dans `gradle.properties`. Chaque chiffre a
un sens fixé par le propriétaire :

| Chiffre | Sens | Exemple |
| --- | --- | --- |
| **X**, premier | **Version stable** : une nouvelle génération de l'application | `1.4.2` → `2.0.0` |
| **Y**, deuxième | **Mise à jour majeure** : nouvelles fonctions ou changements visibles | `1.4.2` → `1.5.0` |
| **Z**, troisième | **Correctif** : bugs corrigés, sans nouvelle fonction | `1.4.2` → `1.4.3` |

- Augmenter un chiffre remet à zéro ceux qui le suivent.
- Y et Z restent sous 100 : le code de version Android, `X·10000 + Y·100 + Z`, doit croître d'une version à la suivante.
- Une version qui mêle nouvelles fonctions et correctifs est une mise à jour majeure (Y).
- Seul le propriétaire décide de passer à une nouvelle version stable (X).
- Un agent peut proposer le prochain numéro dans une pull request, selon ces règles. Il ne pousse jamais le tag `vX.Y.Z` et ne lance la publication que sur demande explicite du propriétaire ([RELEASING.md](RELEASING.md#publier-une-version)).

## Qualité technique et validation obligatoire

1. Conserver l'ABI Libretro correcte et isoler les accès aux cores sur
   le fil d'émulation : éviter les appels concurrents à `retro_run`,
   `retro_unload_game` ou à la même session.
2. Pour chaque tranche, fournir **du code effectif**, des tests ciblés,
   une documentation cohérente et vérifier les workflows GitHub Actions.
   Ne pas annoncer un résultat CI avant qu'il soit réellement terminé.
3. Vérifier en CI le frontend C, les cores RavenCore, l'APK Android ARM64,
   les tests Java/JVM et les règles de dépôt (workflow
   `.github/workflows/ci-applications.yml`).
4. Vérifier sur **appareil physique** l'interface, la navigation Android
   (trois boutons **et** gestes), portrait/paysage, clavier/encoches, son,
   vidéo, commandes, chargement et sauvegardes avant toute publication.
   **La CI verte ne prouve pas à elle seule qu'une application est jouable.**
5. Corriger d'abord les régressions et les retours de captures d'écran,
   puis ajouter de nouvelles fonctions. Ne pas élargir le périmètre si
   la parité avec RavenEmu est encore incomplète.
6. **Refactoriser quand le code devient trop long.** Avant d'ajouter du
   code à un fichier source de plus de **800 lignes**, à un fichier qui
   regroupe plusieurs composants ou à une fonction de plus de **80 lignes**,
   le découper : **un fichier par composant**, nommé d'après lui
   (`PlayerMenuSheet.java`, `GameControlsView.java`, `achievements.c`…).
   Un fichier de test de plus de 1 000 lignes se découpe de même, par
   composant testé, quand on y ajoute des tests. Le refactor reste un
   changement à part : commit dédié, sans changement de comportement, jamais
   mêlé à un correctif. Le prouver par les tests existants, par des sorties
   identiques avant et après (images, son, états, captures d'interface) et
   par une mesure de performance. Exceptions : en-têtes tiers
   (`libretro.h`), fichiers générés et tables de données.

## Organisation des sources, nommage et simplicité

- Avant toute création, inspecter l'arborescence, les AGENTS.md locaux et les
  implémentations existantes. Réutiliser les composants et chemins réels ;
  ne pas créer un doublon pour éviter de modifier l'existant. Tout nouveau
  fichier doit avoir une responsabilité identifiable et être intégré aux
  imports, packages, cibles CMake, ressources ou tests concernés.
- Conserver les frontières d'ARCHITECTURE.md et les conventions existantes :
  classes Java en PascalCase, packages par domaine fonctionnel sous
  `com.ravenemu.app`, fichiers C et en-têtes en snake_case, identifiants
  techniques explicites en anglais. Respecter les noms imposés par Android,
  JNI, Libretro, Gradle et CMake.
- Éviter les noms vagues (`utils`, `helpers`, `misc`, `manager` sans domaine)
  et les suffixes artificiels (`_new`, `_backup`, `_temp`, `v2`) ;
  ne pas renommer un contrat existant pour le seul style. Ne créer ni
  dossiers vides, ni couches anticipées, ni dépendances circulaires.
- Écrire le plus petit code correct, lisible, sûr et maintenable. Réutiliser
  les API et primitives existantes avant d'ajouter une abstraction. Éviter
  wrappers sans valeur, duplication, branches hypothétiques, commentaires
  redondants et fonctions factices. Préférer un flux direct lorsque possible.
- Appliquer les seuils et le découpage de la section Qualité technique et
  validation obligatoire. Mesurer les lignes réelles ; aucun contournement
  par minification, compression de lignes ou fragmentation artificielle.
  Traiter aussi les responsabilités mélangées et la complexité en dessous
  des seuils. Limiter le refactor aux composants concernés, dans un commit
  distinct conformément à cette section. Ne jamais sacrifier les contrats,
  les validations, les erreurs, les tests ou les performances pour réduire
  la taille du code.
- Vérifier les signatures, options, symboles JNI, contrats Libretro et API
  Android à partir des sources, en-têtes et documentations de référence
  correspondant aux versions réellement utilisées. Ne jamais inventer
  une API, une commande, un chemin, une dépendance ou un résultat.
- Pour toute chaîne visible, suivre le mécanisme de localisation existant,
  privilégier les ressources Android adaptées et préserver les traductions
  déjà disponibles ; éviter de dupliquer la logique selon la langue.

## Sécurité, robustesse et performance

- Traiter les ROMs, archives, états, skins, jaquettes et données réseau
  comme des entrées non fiables. Valider tailles, chemins, formats,
  limites et compatibilité avant utilisation, y compris au passage JNI.
  Tester les entrées invalides, tronquées ou corrompues lorsque pertinent.
- Préserver les données lors des échecs et interruptions : écritures
  atomiques, validation avant remplacement, migrations explicites et
  réversibles. Ne jamais supprimer une protection pour faire passer un test.
- Appliquer le moindre privilège ; ne jamais versionner ni journaliser de
  secrets, jetons, clés de signature ou données personnelles inutiles.
  Ne pas lancer d'opération destructive sans demande explicite.
- Respecter les contraintes temps réel et le fil d'émulation définis dans
  ARCHITECTURE.md. Éviter allocations, E/S bloquantes, verrous inutiles et
  boucles coûteuses dans les chemins critiques audio/vidéo ; mesurer avant
  et après toute optimisation significative. Libérer les ressources,
  callbacks et tâches selon leur cycle de vie, y compris en cas d'erreur.
- Préserver les licences, copyrights, attributions et sources
  correspondantes ; respecter les épinglages par SHA et l'intégrité de la
  construction décrits dans CONTRIBUTING.md et ARCHITECTURE.md. Ne pas
  introduire un composant tiers sans nécessité ni vérification de licence.

## Workflow des agents et Quality Gate

<!-- CorvusSoftware:START -->
Si les skills CorvusSoftware sont disponibles, utiliser `aicode-develop`
comme orchestrateur avec un budget proportionné au risque, un contexte
ciblé, un plan, `aicode-test-intelligence`, `aicode-review` et
`aicode-quality-gate`. Sinon appliquer les mêmes règles manuellement.
Ne jamais supposer qu'un outil, un accès ou une skill existe.

1. Lire les instructions et les contrats, inspecter Git et l'arborescence,
   préserver les modifications utilisateur, identifier les dépendances
   et les tests existants. Pour une tâche complexe, cartographier les
   frontières, les invariants et les risques.
2. Définir les critères d'acceptation et un plan proportionné, avec les
   chemins des nouveaux fichiers lorsqu'ils sont connus. Implémenter
   le plus petit incrément réel ; aucun TODO bloquant, faux résultat de
   production, exception silencieuse ou fonctionnalité seulement affichée.
3. Sélectionner des validations adaptées au périmètre : règles du dépôt,
   tests Java/JVM, lint et compilation Android, tests C/Libretro et
   RavenCore, tests de régression, scénarios invalides et appareil
   physique selon les risques. Utiliser uniquement des commandes vérifiées
   dans le dépôt, notamment CONTRIBUTING.md et les workflows.
4. Relire le diff : responsabilités, contrats, imports, JNI, CMake,
   concurrence, sécurité, données, performances et licences selon le
   changement. Corriger les findings critiques ou hauts à haute confiance ;
   demander une review indépendante si disponible pour les changements
   risqués. Distinguer les échecs préexistants des régressions introduites.
5. Quality Gate : `PASS` seulement si les critères et les preuves
   nécessaires sont satisfaits ; `PARTIAL` si une preuve indispensable
   reste indisponible ; `BLOCKED` si une vérification obligatoire échoue,
   un critère manque ou un risque critique/haut crédible reste ouvert.
   Ne pas déclarer une fonctionnalité validée, paritaire ou jouable sans
   preuve adaptée. Le rapport précise les changements, décisions,
   commandes réellement exécutées, résultats et limites. Un PASS
   n'autorise ni fusion ni publication.
6. Si utile, maintenir une mémoire `.aicode/` compacte avec des faits
   durables vérifiés, sans secrets, copies de code, fichiers vides ni
   hypothèses présentées comme faits.
<!-- CorvusSoftware:END -->

## Git, documentation et intégration continue

- Commits atomiques, messages explicites de type Conventional Commits ;
  préserver l'historique et les modifications utilisateur. Aucun force
  push ni rebase destructif sans accord. Respecter la branche dédiée et
  la pull request vers `main` ; ne jamais fusionner avec un Quality Gate
  BLOCKED.
- Documenter les contrats, décisions significatives, configurations et
  migrations dans le même changement que leur mise en oeuvre, selon les
  emplacements RavenEmu définis plus haut. Ne jamais modifier le README
  officiel ou le logo sans autorisation explicite, ni présenter une
  fonctionnalité prévue comme disponible.
- Conserver une CI reproductible : versions et révisions épinglées,
  permissions minimales, contrôles et tests existants. Une règle écrite
  ne constitue pas un contrôle automatique ; distinguer les règles
  documentées de celles effectivement imposées par la CI.
- Respecter le contrôle des tirets cadratins dans le wiki prévu par
  CONTRIBUTING.md ; préférer le tiret ASCII dans les nouveaux textes et
  messages de commit sans reformater les fichiers protégés ou tiers.

## État et périmètre actuel

Le frontend C est dans `frontend/`. L'application native est dans
`android/` : écrans Java, JNI, rendu GLES2, AAudio, bibliothèque
GB/GBC/GBA, Nintendo DS et Nintendo 64, sauvegardes, jaquettes locales, skins Delta,
câble link local, codes de triche et RetroAchievements. Le câble sans fil,
l'import des états de la bêta et la validation complète sur téléphones
restent à faire ; la liste des écarts est tenue dans `MIGRATION_NATIVE.md`.

**Priorité des décisions : intention du propriétaire > fidélité à la bêta
> intégrité des données > architecture Java/C/C++20 > nouveautés.**
