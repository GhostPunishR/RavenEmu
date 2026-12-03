# Politique de sécurité

## Versions prises en charge

| Version | Prise en charge |
| --- | --- |
| [Dernière version Android publique](https://github.com/GhostPunishR/RavenEmu/releases/latest) (`com.ravenemu`) | Oui, version stable prise en charge |
| Branche `main` (application native) | Oui, version de développement |
| Préversions de la bêta retirée (`android-beta-N`) | Non maintenues |

Les versions Android publiques `vX.Y.Z` sont signées avec la clé de RavenEmu. Pour recevoir les correctifs, utilisez la dernière version publique. L'APK de développement `com.ravenemu.dev`, signé avec une clé de débogage, n'est pas une version stable. Voir [RELEASING.md](RELEASING.md).

## Signaler une vulnérabilité

Ne publiez pas de vulnérabilité dans une issue, une discussion ou une pull request. Utilisez [un avis de sécurité privé GitHub](https://github.com/GhostPunishR/RavenEmu/security/advisories/new) pour un signalement confidentiel.

Indiquez une description, les commits concernés, les conditions d'exploitation, les étapes de reproduction et l'impact. N'incluez aucune ROM commerciale, aucun BIOS protégé, aucune clé privée ni donnée personnelle.

Le mainteneur vérifiera le problème et pourra demander des précisions. Une correction confirmée sera préparée avant une publication coordonnée ; merci de laisser un délai raisonnable avant divulgation publique. Le crédit du chercheur pourra être ajouté avec son accord.

## Périmètre

Application, analyse de fichiers non fiables, sauvegardes et états, dépendances, chaîne de construction, workflows, site et protection des secrets. Les bugs de compatibilité des jeux sans impact de sécurité et les demandes de fonctionnalité relèvent des [issues](https://github.com/GhostPunishR/RavenEmu/issues).
